package com.datashelf.service;

import com.datashelf.model.ApiKey;
import com.datashelf.model.User;

/** The authenticated caller of an /api/v1 request: the API key plus its owner. */
public record ApiKeyContext(ApiKey key, User user) {
}
