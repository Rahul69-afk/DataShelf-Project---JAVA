package com.datashelf.profiler;

import java.util.List;

/**
 * The complete profile of one CSV file: row/column counts, one profile per column, duplicate
 * rows, and the 0-100 quality score with the text that explains how it was computed.
 */
public record DatasetProfile(
        int rowCount,
        int columnCount,
        List<ColumnProfile> columns,
        int duplicateRowCount,
        double duplicatePercentage,
        double typeConsistency,
        int qualityScore,
        String qualityExplanation) {
}
