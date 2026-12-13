package com.datashelf.model;

import java.time.LocalDateTime;

/** A rating + review. There is at most one per (user, dataset) thanks to a unique key. */
public record Review(long id, long datasetId, long userId, String username, int rating,
                     String reviewText, LocalDateTime createdAt, LocalDateTime updatedAt) {
}
