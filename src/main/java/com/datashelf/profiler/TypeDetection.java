package com.datashelf.profiler;

/**
 * Result of type detection for one column.
 *
 * @param type       the winning column type
 * @param confidence fraction (0..1) of non-null values that match that type; 1.0 for TEXT
 */
public record TypeDetection(ColumnType type, double confidence) {
}
