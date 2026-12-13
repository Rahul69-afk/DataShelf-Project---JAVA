package com.datashelf.profiler;

import java.util.List;

import com.datashelf.model.HistogramBin;
import com.datashelf.model.ValueCount;

/**
 * The profile of one column, produced by {@link DatasetProfiler} and stored in dataset_columns.
 *
 * <p>Numeric statistics are null for non-numeric columns; top values are filled for
 * CATEGORICAL columns; the histogram is filled for INTEGER/DECIMAL columns.</p>
 */
public record ColumnProfile(
        int position,
        String name,
        ColumnType type,
        double typeConfidence,
        int nullCount,
        double nullPercentage,
        int uniqueCount,
        String minValue,
        String maxValue,
        Double mean,
        Double median,
        Double stddev,
        List<ValueCount> topValues,
        List<HistogramBin> histogram) {
}
