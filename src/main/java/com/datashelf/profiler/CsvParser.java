package com.datashelf.profiler;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import com.datashelf.exception.UnsupportedMediaTypeException;
import com.datashelf.exception.ValidationException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/**
 * Reads and validates a CSV file.
 *
 * <p>Validation happens in this order, so a malformed upload is rejected before any database
 * write:</p>
 * <ol>
 *   <li>the bytes must be text (no NUL byte, valid UTF-8) - otherwise 415;</li>
 *   <li>a header row and at least one data row must exist - otherwise 400;</li>
 *   <li>every data row must have exactly as many columns as the header - otherwise 400;</li>
 *   <li>header names must be non-blank and unique - otherwise 400.</li>
 * </ol>
 */
public final class CsvParser {

    /** Hard safety limit on rows kept in memory (a 10 MB CSV is far below this). */
    public static final int MAX_ROWS = 250_000;

    private CsvParser() {
    }

    public static CsvTable parse(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        return parse(bytes);
    }

    public static CsvTable parse(byte[] bytes) throws IOException {
        requireText(bytes);
        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.parse(reader)) {

            Iterator<CSVRecord> iterator = parser.iterator();
            if (!iterator.hasNext()) {
                throw new ValidationException("The CSV file is empty: no header row was found.");
            }

            List<String> headers = cleanHeaders(iterator.next());
            if (headers.isEmpty()) {
                throw new ValidationException("The CSV header row is empty.");
            }

            Set<String> seen = new HashSet<>();
            List<String> uniqueHeaders = new ArrayList<>();
            for (String header : headers) {
                if (header.isEmpty()) {
                    throw new ValidationException("The CSV header contains an empty column name.");
                }
                if (!seen.add(header.toLowerCase())) {
                    throw new ValidationException("Duplicate column name in the CSV header: '" + header + "'.");
                }
                uniqueHeaders.add(header);
            }

            List<List<String>> rows = new ArrayList<>();
            int lineNumber = 1;
            while (iterator.hasNext()) {
                CSVRecord record = iterator.next();
                lineNumber++;

                // A trailing blank line is common in real exports; skip it instead of failing.
                if (record.size() == 1 && record.get(0).isBlank()) {
                    continue;
                }
                if (record.size() != uniqueHeaders.size()) {
                    throw new ValidationException("Row " + lineNumber + " has " + record.size()
                            + " columns but the header has " + uniqueHeaders.size()
                            + ". Every row must have the same number of columns.");
                }
                if (rows.size() >= MAX_ROWS) {
                    throw new ValidationException("The CSV file has too many rows (limit " + MAX_ROWS + ").");
                }
                List<String> values = new ArrayList<>(record.size());
                for (int i = 0; i < record.size(); i++) {
                    values.add(record.get(i).trim());
                }
                rows.add(values);
            }

            if (rows.isEmpty()) {
                throw new ValidationException("The CSV file has a header but no data rows.");
            }
            return new CsvTable(List.copyOf(uniqueHeaders), List.copyOf(rows));
        } catch (CharacterCodingException e) {
            throw new UnsupportedMediaTypeException("The uploaded file is not valid UTF-8 text.");
        }
    }

    private static List<String> cleanHeaders(CSVRecord header) {
        List<String> headers = new ArrayList<>(header.size());
        for (int i = 0; i < header.size(); i++) {
            String value = header.get(i);
            // Strip a UTF-8 BOM that Excel likes to put in front of the first header.
            if (i == 0 && !value.isEmpty() && value.charAt(0) == '\uFEFF') {
                value = value.substring(1);
            }
            headers.add(value.trim());
        }
        return headers;
    }

    /**
     * Rejects binary files renamed to .csv: NUL bytes, and byte sequences that are not UTF-8.
     */
    private static void requireText(byte[] bytes) {
        if (bytes.length == 0) {
            throw new ValidationException("The CSV file is empty.");
        }
        for (byte b : bytes) {
            if (b == 0) {
                throw new UnsupportedMediaTypeException(
                        "The uploaded file contains binary data, not CSV text.");
            }
        }
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            decoder.decode(ByteBuffer.wrap(bytes));
        } catch (CharacterCodingException e) {
            throw new UnsupportedMediaTypeException("The uploaded file is not valid UTF-8 text.");
        }
    }
}
