package com.datashelf.model;

import java.util.List;

/** One stored column profile (a row of dataset_columns). */
public record DatasetColumn(
        long id,
        long datasetId,
        int position,
        String name,
        String detectedType,
        double typeConfidence,
        int nullCount,
        double nullPercentage,
        int uniqueCount,
        String minValue,
        String maxValue,
        Double meanValue,
        Double medianValue,
        Double stddevValue,
        List<ValueCount> topValues,
        List<HistogramBin> histogram) {
}
