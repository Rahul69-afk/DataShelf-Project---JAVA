package com.datashelf.profiler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.datashelf.model.HistogramBin;
import com.datashelf.model.ValueCount;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the profiling engine and the quality score formula:
 * score = 40 * completeness + 25 * (1 - duplicate rows ratio) + 35 * type consistency.
 */
class DatasetProfilerTest {

    private final DatasetProfiler profiler = new DatasetProfiler();

    private static CsvTable table(List<String> headers, String[]... rows) {
        List<List<String>> data = new ArrayList<>();
        for (String[] row : rows) {
            data.add(Arrays.asList(row));
        }
        return new CsvTable(headers, data);
    }

    @Test
    void cleanTableScoresOneHundred() {
        CsvTable table = table(List.of("id", "name", "score"),
                new String[]{"1", "Asha", "90"},
                new String[]{"2", "Ravi", "80"},
                new String[]{"3", "Meera", "70"},
                new String[]{"4", "Kiran", "60"},
                new String[]{"5", "Divya", "95"});
        DatasetProfile profile = profiler.profile(table);
        assertEquals(5, profile.rowCount());
        assertEquals(3, profile.columnCount());
        assertEquals(0, profile.duplicateRowCount());
        assertEquals(100, profile.qualityScore());
        assertTrue(profile.qualityExplanation().contains("Completeness 100.0%"));
    }

    @Test
    void missingCellsLowerCompleteness() {
        CsvTable table = table(List.of("id", "name", "score"),
                new String[]{"1", "Asha", "90"},
                new String[]{"2", "", "80"},
                new String[]{"3", "Meera", ""},
                new String[]{"4", "Kiran", "60"},
                new String[]{"5", "Divya", "95"});
        DatasetProfile profile = profiler.profile(table);
        // 2 nulls of 15 cells: 40 * (13/15) = 34.67, plus 25 plus 35 = 94.67 -> 95.
        assertEquals(95, profile.qualityScore());
        assertTrue(profile.qualityExplanation().contains("duplicate rows"));
    }

    @Test
    void duplicateRowsLowerUniqueness() {
        CsvTable table = table(List.of("id", "name"),
                new String[]{"1", "Asha"},
                new String[]{"2", "Ravi"},
                new String[]{"3", "Meera"},
                new String[]{"1", "Asha"},
                new String[]{"1", "Asha"});
        DatasetProfile profile = profiler.profile(table);
        assertEquals(2, profile.duplicateRowCount());
        // 40 + 25 * (1 - 2/5) + 35 = 40 + 15 + 35 = 90.
        assertEquals(90, profile.qualityScore());
    }

    @Test
    void numericColumnGetsStatisticsAndHistogram() {
        CsvTable table = table(List.of("value"),
                new String[]{"10"},
                new String[]{"20"},
                new String[]{"30"},
                new String[]{"40"},
                new String[]{"50"});
        DatasetProfile profile = profiler.profile(table);
        ColumnProfile column = profile.columns().get(0);
        assertEquals(ColumnType.INTEGER, column.type());
        assertEquals(30.0, column.mean(), 0.0001);
        assertEquals(30.0, column.median(), 0.0001);
        assertEquals(15.8114, column.stddev(), 0.0001);
        assertEquals("10", column.minValue());
        assertEquals("50", column.maxValue());
        assertEquals(10, column.histogram().size());
        assertEquals(5, column.histogram().stream().mapToLong(HistogramBin::count).sum());
    }

    @Test
    void categoricalColumnGetsTopValues() {
        CsvTable table = table(List.of("grade"),
                new String[]{"A"}, new String[]{"A"},
                new String[]{"B"}, new String[]{"B"},
                new String[]{"C"}, new String[]{"C"});
        DatasetProfile profile = profiler.profile(table);
        ColumnProfile column = profile.columns().get(0);
        assertEquals(ColumnType.CATEGORICAL, column.type());
        assertEquals(3, column.topValues().size());
        assertEquals(new ValueCount("A", 2), column.topValues().get(0));
        assertTrue(column.histogram().isEmpty());
    }

    @Test
    void nullPercentageAndUniqueCountAreReported() {
        CsvTable table = table(List.of("city"),
                new String[]{"Chennai"},
                new String[]{"Mumbai"},
                new String[]{"Chennai"},
                new String[]{""});
        DatasetProfile profile = profiler.profile(table);
        ColumnProfile column = profile.columns().get(0);
        assertEquals(1, column.nullCount());
        assertEquals(25.0, column.nullPercentage(), 0.0001);
        assertEquals(2, column.uniqueCount());
        assertNotNull(profile.qualityExplanation());
    }
}
