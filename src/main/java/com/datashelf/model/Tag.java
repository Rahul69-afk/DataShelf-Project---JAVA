package com.datashelf.model;

/** Tag; datasetCount is how many APPROVED datasets use it. */
public record Tag(long id, String name, int datasetCount) {
}
