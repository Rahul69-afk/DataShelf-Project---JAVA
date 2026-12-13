package com.datashelf.profiler;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Type detection for one CSV column.
 *
 * <h2>Algorithm (see docs/ for the viva explanation)</h2>
 * <ol>
 *   <li>Blank cells are nulls: they are removed before detection but still counted.</li>
 *   <li>Two thresholds are used:
 *       <ul>
 *         <li>{@code MIN_MATCH_RATIO = 0.80}: a typed column may contain up to 20% "odd" values
 *             (e.g. one "unknown" among numbers), which keeps type consistency meaningful.</li>
 *         <li>{@code WORD_BOOLEAN}: only true/false/yes/no count as booleans. Digits 0/1 are NOT
 *             treated as boolean, because 0/1 is far more often an integer column.</li>
 *       </ul></li>
 *   <li>Candidates are tried in a fixed priority: BOOLEAN, INTEGER, DECIMAL, DATE. The first
 *       candidate whose match ratio is at least 0.80 wins, and its match ratio becomes the
 *       column's type confidence (stored as type_confidence and used by the quality score).</li>
 *   <li>If no structured type reaches 0.80 the column is free text. It is labelled CATEGORICAL
 *       when it is repetitive (at most 50 distinct values and at most 50% distinct values),
 *       otherwise TEXT. Free-text values always "match", so their confidence is 1.0.</li>
 * </ol>
 */
public final class TypeDetector {

    public static final double MIN_MATCH_RATIO = 0.80;
    public static final int CATEGORICAL_MAX_DISTINCT = 50;
    public static final double CATEGORICAL_MAX_DISTINCT_RATIO = 0.50;

    /** Pure digits with an optional sign (an integer may be up to Long.MAX_VALUE in size). */
    private static final Pattern INTEGER = Pattern.compile("[+-]?\\d{1,18}");

    /** Digits with an optional decimal part and exponent (validated separately for '.'/exponent). */
    private static final Pattern DECIMAL_SHAPE =
            Pattern.compile("[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?");

    /** Only word booleans: "1" and "0" stay INTEGER on purpose. */
    private static final Set<String> BOOLEANS = Set.of("true", "false", "yes", "no");

    private static final List<String> DATE_PATTERNS = List.of(
            "yyyy-MM-dd",
            "dd-MM-yyyy",
            "yyyy/MM/dd",
            "dd/MM/yyyy",
            "dd-MMM-yyyy",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss");

    private TypeDetector() {
    }

    /**
     * Detects the type of a column from its non-null values.
     *
     * @param nonNullValues trimmed, non-blank cell values in file order
     */
    public static TypeDetection detect(List<String> nonNullValues) {
        if (nonNullValues.isEmpty()) {
            // A column with nothing but nulls has no evidence: keep it as TEXT, confidence 1.0.
            return new TypeDetection(ColumnType.TEXT, 1.0);
        }

        int total = nonNullValues.size();
        double booleanRatio = ratio(nonNullValues, TypeDetector::isBoolean);
        double integerRatio = ratio(nonNullValues, TypeDetector::isInteger);
        double decimalRatio = ratio(nonNullValues, TypeDetector::isDecimal);
        double dateRatio = ratio(nonNullValues, TypeDetector::isDate);

        if (booleanRatio >= MIN_MATCH_RATIO) {
            return new TypeDetection(ColumnType.BOOLEAN, booleanRatio);
        }
        if (integerRatio >= MIN_MATCH_RATIO) {
            return new TypeDetection(ColumnType.INTEGER, integerRatio);
        }
        if (decimalRatio >= MIN_MATCH_RATIO) {
            return new TypeDetection(ColumnType.DECIMAL, decimalRatio);
        }
        if (dateRatio >= MIN_MATCH_RATIO) {
            return new TypeDetection(ColumnType.DATE, dateRatio);
        }

        // No structured type fits: decide between CATEGORICAL and TEXT from repetition.
        long distinct = nonNullValues.stream().distinct().count();
        double distinctRatio = (double) distinct / total;
        if (distinct <= CATEGORICAL_MAX_DISTINCT && distinctRatio <= CATEGORICAL_MAX_DISTINCT_RATIO) {
            return new TypeDetection(ColumnType.CATEGORICAL, 1.0);
        }
        return new TypeDetection(ColumnType.TEXT, 1.0);
    }

    /** True when every value parses under the given type (used for spot checks and tests). */
    public static boolean matches(ColumnType type, String value) {
        return switch (type) {
            case INTEGER -> isInteger(value);
            case DECIMAL -> isDecimal(value);
            case BOOLEAN -> isBoolean(value);
            case DATE -> isDate(value);
            case CATEGORICAL, TEXT -> true;
        };
    }

    public static boolean isBoolean(String value) {
        return BOOLEANS.contains(value.toLowerCase(Locale.ROOT));
    }

    public static boolean isInteger(String value) {
        return INTEGER.matcher(value).matches();
    }

    /** A DECIMAL needs a '.' or an exponent, so "42" is INTEGER and "42.0" is DECIMAL. */
    public static boolean isDecimal(String value) {
        if (!DECIMAL_SHAPE.matcher(value).matches()) {
            return false;
        }
        if (value.indexOf('.') < 0 && value.indexOf('e') < 0 && value.indexOf('E') < 0) {
            return false;
        }
        try {
            Double.parseDouble(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isDate(String value) {
        for (String pattern : DATE_PATTERNS) {
            java.time.format.DateTimeFormatter formatter =
                    java.time.format.DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH);
            try {
                if (pattern.contains("H")) {
                    java.time.LocalDateTime.parse(value, formatter);
                } else {
                    java.time.LocalDate.parse(value, formatter);
                }
                return true;
            } catch (java.time.format.DateTimeParseException ignored) {
                // try the next pattern
            }
        }
        return false;
    }

    private static double ratio(List<String> values, java.util.function.Predicate<String> test) {
        int matches = 0;
        for (String value : values) {
            if (test.test(value)) {
                matches++;
            }
        }
        return (double) matches / values.size();
    }

    /** Parses a numeric column into doubles (used by the statistics step). */
    public static List<Double> toDoubles(List<String> values) {
        List<Double> numbers = new ArrayList<>(values.size());
        for (String value : values) {
            try {
                double parsed = Double.parseDouble(value);
                if (Double.isFinite(parsed)) {
                    numbers.add(parsed);
                }
            } catch (NumberFormatException ignored) {
                // non numeric values are simply not part of the numeric statistics
            }
        }
        return numbers;
    }
}
