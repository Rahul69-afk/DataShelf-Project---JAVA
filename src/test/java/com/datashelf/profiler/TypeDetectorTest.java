package com.datashelf.profiler;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Unit tests for the type-detection algorithm (no database needed). */
class TypeDetectorTest {

    @Test
    void detectsIntegers() {
        TypeDetection detection = TypeDetector.detect(List.of("1", "2", "-3", "40"));
        assertEquals(ColumnType.INTEGER, detection.type());
        assertEquals(1.0, detection.confidence());
    }

    @Test
    void detectsDecimals() {
        assertEquals(ColumnType.DECIMAL, TypeDetector.detect(List.of("1.5", "2.25", "-0.75")).type());
    }

    @Test
    void detectsBooleanWords() {
        assertEquals(ColumnType.BOOLEAN, TypeDetector.detect(List.of("true", "false", "TRUE")).type());
        assertEquals(ColumnType.BOOLEAN, TypeDetector.detect(List.of("yes", "no", "yes")).type());
    }

    @Test
    void zeroAndOneStayInteger() {
        // "0"/"1" is far more often a flag stored as a number than a boolean column.
        assertEquals(ColumnType.INTEGER, TypeDetector.detect(List.of("0", "1", "1", "0")).type());
    }

    @Test
    void detectsIsoDates() {
        assertEquals(ColumnType.DATE,
                TypeDetector.detect(List.of("2024-06-01", "2024-06-02", "2024-06-03")).type());
    }

    @Test
    void repeatedTextIsCategorical() {
        // 3 distinct values in 6 rows: a distinct ratio of 0.5 is repetitive enough.
        assertEquals(ColumnType.CATEGORICAL,
                TypeDetector.detect(List.of("A", "B", "A", "B", "C", "C")).type());
    }

    @Test
    void manyDistinctValuesAreText() {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            values.add("student name " + i);
        }
        assertEquals(ColumnType.TEXT, TypeDetector.detect(values).type());
    }

    @Test
    void mixedColumnKeepsMajorityTypeWithConfidence() {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            values.add(String.valueOf(i));
        }
        values.add("n/a");
        TypeDetection detection = TypeDetector.detect(values);
        assertEquals(ColumnType.INTEGER, detection.type());
        assertEquals(0.9, detection.confidence(), 0.0001);
    }

    @Test
    void junkColumnFallsBackToText() {
        assertEquals(ColumnType.TEXT, TypeDetector.detect(List.of("234", "abc", "12.5")).type());
    }

    @Test
    void allNullColumnIsTextWithFullConfidence() {
        TypeDetection detection = TypeDetector.detect(List.of());
        assertEquals(ColumnType.TEXT, detection.type());
        assertEquals(1.0, detection.confidence());
    }
}
