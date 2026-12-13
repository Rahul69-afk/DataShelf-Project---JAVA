package com.datashelf.service;

import com.datashelf.model.Dataset;

import java.nio.file.Path;

/** A dataset plus the resolved path of its stored CSV file, ready to be streamed. */
public record DownloadTicket(Dataset dataset, Path path) {
}
