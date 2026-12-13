package com.datashelf.model;

import java.util.List;

/**
 * Generic pagination envelope used by every list endpoint:
 * {"content":[...], "page":1, "size":12, "total":42, "totalPages":4}.
 */
public record Page<T>(List<T> content, int page, int size, long total) {

    public int totalPages() {
        return size <= 0 ? 0 : (int) Math.ceil((double) total / size);
    }
}
