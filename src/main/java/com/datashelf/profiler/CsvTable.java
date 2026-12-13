package com.datashelf.profiler;

import java.util.List;

/** A parsed CSV file: header names plus data rows (every row has exactly header.size() cells). */
public record CsvTable(List<String> headers, List<List<String>> rows) {

    public int columnCount() {
        return headers.size();
    }

    public int rowCount() {
        return rows.size();
    }
}
