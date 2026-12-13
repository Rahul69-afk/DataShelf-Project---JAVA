package com.datashelf.model;

/** Dataset category; datasetCount is the number of APPROVED datasets in it. */
public record Category(long id, String name, String description, int datasetCount) {
}
