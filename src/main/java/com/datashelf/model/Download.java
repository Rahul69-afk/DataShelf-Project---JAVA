package com.datashelf.model;

import java.time.LocalDateTime;

/** One download event (by a member session or by an API key). */
public record Download(long id, long datasetId, String datasetTitle, Long userId, String username,
                       Long apiKeyId, String clientIp, LocalDateTime downloadedAt) {
}
