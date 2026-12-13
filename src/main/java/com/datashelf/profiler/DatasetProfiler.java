package com.datashelf.profiler;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.datashelf.model.HistogramBin;
import com.datashelf.model.ValueCount;
import org.springframework.stereotype.Component;

/**
 * The automatic profiling engine: the centrepiece of DataShelf.
 *
 * <p>For every column it detects the type (see {@link TypeDetector}), counts nulls and distinct
 * values, computes min/max/mean/median/stddev for numbers, the top 5 values for categorical
 * columns, and a 10-bin histogram for numbers.</p>
 *
 * <h2>Quality score (0-100)</h2>
 * <pre>
 *   score = 40 * completeness + 25 * (1 - duplicateRowRatio) + 35 * typeConsistency
 * </pre>
 * <ul>
 *   <li><b>completeness</b> (40 points) = 1 - nullCells / allCells: how much of the file is
 *       actually filled in.</li>
 *   <li><b>uniqueness</b> (25 points) = 1 - duplicateRows / rows: rows that are exact copies
 *       of an earlier row add no information and lower the score.</li>
 *   <li><b>type consistency</b> (35 points) = weighted average of the per-column detection
 *       confidences (weighted by the number of non-null cells): a numeric column with 5%
 *       junk values keeps 95% consistency.</li>
 * </ul>
 * The explanation string stores the contribution of each component so the UI can show exactly
 * how the number was produced.
 */
@Component
public class DatasetProfiler {

    public static final int HISTOGRAM_BINS = 10;
    public static final int TOP_VALUES = 5;

    public DatasetProfile profile(Path csvFile) throws IOException {
        return profile(CsvParser.parse(csvFile));
    }

    public DatasetProfile profile(CsvTable table) {
        int rowCount = table.rowCount();
        int columnCount = table.columnCount();

        List<ColumnProfile> columns = new ArrayList<>(columnCount);
        int nullCells = 0;
        int nonNullCells = 0;
        double consistencyWeighted = 0.0;

        for (int index = 0; index < columnCount; index++) {
            String name = table.headers().get(index);
            List<String> rawValues = new ArrayList<>(rowCount);
            for (List<String> row : table.rows()) {
                rawValues.add(row.get(index));
            }
            ColumnProfile profile = profileColumn(index, name, rawValues);
            columns.add(profile);
            nullCells += profile.nullCount();
            int nonNull = rowCount - profile.nullCount();
            nonNullCells += nonNull;
            consistencyWeighted += profile.typeConfidence() * nonNull;
        }

        int duplicateRows = countDuplicateRows(table);
        int totalCells = rowCount * columnCount;

        double completeness = totalCells == 0 ? 1.0 : 1.0 - (double) nullCells / totalCells;
        double duplicateRatio = rowCount == 0 ? 0.0 : (double) duplicateRows / rowCount;
        double typeConsistency = nonNullCells == 0 ? 1.0 : consistencyWeighted / nonNullCells;

        double completenessPoints = 40.0 * completeness;
        double uniquenessPoints = 25.0 * (1.0 - duplicateRatio);
        double consistencyPoints = 35.0 * typeConsistency;
        int score = (int) Math.round(completenessPoints + uniquenessPoints + consistencyPoints);
        score = Math.max(0, Math.min(100, score));

        String explanation = String.format(Locale.ROOT,
                "Completeness %.1f%% -> %.1f/40; duplicate rows %d of %d (%.1f%%) -> %.1f/25; "
                        + "type consistency %.1f%% -> %.1f/35; total %.1f -> %d",
                completeness * 100, completenessPoints,
                duplicateRows, rowCount, duplicateRatio * 100, uniquenessPoints,
                typeConsistency * 100, consistencyPoints,
                completenessPoints + uniquenessPoints + consistencyPoints, score);

        return new DatasetProfile(rowCount, columnCount, List.copyOf(columns),
                duplicateRows, duplicateRatio * 100, typeConsistency, score, explanation);
    }

    private ColumnProfile profileColumn(int position, String name, List<String> rawValues) {
        List<String> nonNull = new ArrayList<>(rawValues.size());
        int nullCount = 0;
        for (String value : rawValues) {
            if (value == null || value.isBlank()) {
                nullCount++;
            } else {
                nonNull.add(value);
            }
        }
        double nullPercentage = rawValues.isEmpty() ? 0.0
                : (double) nullCount * 100 / rawValues.size();

        TypeDetection detection = TypeDetector.detect(nonNull);
        int uniqueCount = (int) nonNull.stream().distinct().count();

        String minValue = null;
        String maxValue = null;
        Double mean = null;
        Double median = null;
        Double stddev = null;
        List<ValueCount> topValues = List.of();
        List<HistogramBin> histogram = List.of();

        if (detection.type().isNumeric()) {
            double[] numbers = TypeDetector.toDoubles(nonNull).stream()
                    .mapToDouble(Double::doubleValue).toArray();
            if (numbers.length > 0) {
                double min = numbers[0];
                double max = numbers[0];
                for (double value : numbers) {
                    min = Math.min(min, value);
                    max = Math.max(max, value);
                }
                minValue = formatNumber(min);
                maxValue = formatNumber(max);
                mean = Statistics.mean(numbers);
                median = Statistics.median(numbers);
                stddev = Statistics.standardDeviation(numbers);
                histogram = Statistics.histogram(numbers, HISTOGRAM_BINS);
            }
        } else {
            // Lexicographic bounds are still useful for dates and text.
            minValue = nonNull.stream().min(String::compareTo).orElse(null);
            maxValue = nonNull.stream().max(String::compareTo).orElse(null);
        }

        if (detection.type() == ColumnType.CATEGORICAL) {
            topValues = topValues(nonNull, TOP_VALUES);
        }

        return new ColumnProfile(position, name, detection.type(), round(detection.confidence(), 4),
                nullCount, round(nullPercentage, 2), uniqueCount,
                minValue, maxValue,
                mean == null ? null : round(mean, 4),
                median == null ? null : round(median, 4),
                stddev == null ? null : round(stddev, 4),
                topValues, histogram);
    }

    /** Top N most frequent values; ties are broken alphabetically so the output is stable. */
    private List<ValueCount> topValues(List<String> values, int limit) {
        Map<String, Long> frequencies = new HashMap<>();
        for (String value : values) {
            frequencies.merge(value, 1L, Long::sum);
        }
        List<Map.Entry<String, Long>> entries = new ArrayList<>(frequencies.entrySet());
        entries.sort((a, b) -> {
            int byCount = Long.compare(b.getValue(), a.getValue());
            return byCount != 0 ? byCount : a.getKey().compareTo(b.getKey());
        });
        List<ValueCount> top = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, entries.size()); i++) {
            Map.Entry<String, Long> entry = entries.get(i);
            top.add(new ValueCount(entry.getKey(), entry.getValue()));
        }
        return List.copyOf(top);
    }

    /** Number of rows that are exact duplicates of some earlier row. */
    private int countDuplicateRows(CsvTable table) {
        Set<String> distinct = new HashSet<>();
        for (List<String> row : table.rows()) {
            distinct.add(String.join("\u0001", row));
        }
        return table.rowCount() - distinct.size();
    }

    private static String formatNumber(double value) {
        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            return String.valueOf((long) value);
        }
        return String.valueOf(round(value, 6));
    }

    private static double round(double value, int decimals) {
        double factor = Math.pow(10, decimals);
        return Math.round(value * factor) / factor;
    }
}
