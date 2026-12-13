package com.datashelf.model;

import java.time.LocalDateTime;

/**
 * A dataset plus the file information from its dataset_files row and the owner/category names
 * needed by the UI. Every query joins those tables, so the API never needs extra round trips.
 */
public record Dataset(
        long id,
        long ownerId,
        String ownerUsername,
        Long categoryId,
        String categoryName,
        String title,
        String description,
        String license,
        String source,
        String originalFilename,
        String storedFilename,
        String filePath,
        long fileSize,
        String checksumSha256,
        int rowCount,
        int columnCount,
        String status,
        String rejectionReason,
        int qualityScore,
        String qualityExplanation,
        int downloadCount,
        double ratingAvg,
        int ratingCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
