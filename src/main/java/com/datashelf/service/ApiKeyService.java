package com.datashelf.service;

import com.datashelf.config.Db;
import com.datashelf.dao.ApiKeyDao;
import com.datashelf.dao.UserDao;
import com.datashelf.exception.NotFoundException;
import com.datashelf.exception.UnauthorizedException;
import com.datashelf.model.ApiKey;
import com.datashelf.model.User;
import com.datashelf.util.Hashing;
import org.springframework.stereotype.Service;

/**
 * API keys for script access (X-API-Key header).
 *
 * <p>A member has at most one active key. Regenerating deletes the old key in the same
 * transaction, so the previous key stops working immediately.</p>
 */
@Service
public class ApiKeyService {

    private final Db db;
    private final ApiKeyDao apiKeyDao;
    private final UserDao userDao;

    public ApiKeyService(Db db, ApiKeyDao apiKeyDao, UserDao userDao) {
        this.db = db;
        this.apiKeyDao = apiKeyDao;
        this.userDao = userDao;
    }

    /**
     * Resolves the X-API-Key header to its owner and records the usage time.
     * Throws 401 when the header is missing or the key does not exist.
     */
    public ApiKeyContext authenticate(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new UnauthorizedException(
                    "Missing X-API-Key header. Generate a key in DataShelf (API key page).");
        }
        String key = rawKey.trim();
        return db.inTransaction(connection -> {
            ApiKey apiKey = apiKeyDao.findByKey(connection, key)
                    .orElseThrow(() -> new UnauthorizedException("Invalid API key."));
            User user = userDao.findById(connection, apiKey.userId())
                    .orElseThrow(() -> new UnauthorizedException(
                            "The owner of this API key no longer exists."));
            apiKeyDao.touch(connection, apiKey.id());
            return new ApiKeyContext(apiKey, user);
        });
    }

    public ApiKey forUser(long userId) {
        return db.read(connection -> apiKeyDao.findByUserId(connection, userId))
                .orElseThrow(() -> new NotFoundException(
                        "No API key yet. Generate one on the API key page."));
    }

    /** Creates the first key, or replaces the existing one. */
    public ApiKey generate(long userId) {
        String key = "ds_" + Hashing.randomHex(24);
        return db.inTransaction(connection -> {
            apiKeyDao.deleteByUserId(connection, userId);
            apiKeyDao.insert(connection, userId, key);
            return apiKeyDao.findByUserId(connection, userId).orElseThrow(
                    () -> new IllegalStateException("API key disappeared after insert"));
        });
    }
}
