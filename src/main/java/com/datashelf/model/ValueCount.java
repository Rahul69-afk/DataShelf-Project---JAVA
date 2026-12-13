package com.datashelf.model;

/** One "value -> frequency" entry, used for the top-5 categorical values. */
public record ValueCount(String value, long count) {
}
