package com.datashelf.model;

/** One histogram bin: [from, to) with the number of numeric values inside it. */
public record HistogramBin(double from, double to, long count) {
}
