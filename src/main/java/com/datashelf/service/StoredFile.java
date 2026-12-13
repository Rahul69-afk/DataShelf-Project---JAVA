package com.datashelf.service;

/** A file that was written to the uploads folder, with its checksum and display name. */
public record StoredFile(String originalFilename, String storedFilename, String relativePath,
                         long sizeBytes, String checksumSha256) {
}
