package com.datashelf.model;

import java.time.LocalDateTime;

/** One personal API key (used from scripts with the X-API-Key header). */
public record ApiKey(long id, long userId, String apiKey, LocalDateTime createdAt, LocalDateTime lastUsedAt) {
}
