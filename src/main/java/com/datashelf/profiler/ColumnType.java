package com.datashelf.profiler;

/**
 * The column types the profiler can detect, in confidence order.
 *
 * <p>The name strings are stored in dataset_columns.detected_type and sent to the UI as-is.</p>
 */
public enum ColumnType {
    INTEGER,
    DECIMAL,
    BOOLEAN,
    DATE,
    CATEGORICAL,
    TEXT;

    public boolean isNumeric() {
        return this == INTEGER || this == DECIMAL;
    }
}
