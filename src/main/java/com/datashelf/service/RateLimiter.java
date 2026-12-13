package com.datashelf.service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.datashelf.config.Settings;
import com.datashelf.exception.TooManyRequestsException;
import org.springframework.stereotype.Component;

/**
 * Sliding-window rate limiter for API keys: at most {@code datashelf.api-rate-limit}
 * requests per 60 seconds per key.
 *
 * <p>Each key gets a deque of request timestamps. Before a request is allowed, timestamps
 * older than 60 seconds are dropped from the front; if 60 or more remain, the request is
 * rejected with 429 and a Retry-After value. The state is in memory, which is fine for one
 * application instance; a cluster would move this counter to Redis.</p>
 */
@Component
public class RateLimiter {

    private static final long WINDOW_MILLIS = 60_000L;

    private final int limitPerMinute;
    private final Map<Long, Deque<Long>> windows = new ConcurrentHashMap<>();

    public RateLimiter(Settings settings) {
        this.limitPerMinute = settings.apiRateLimitPerMinute();
    }

    /** Allows the request or throws 429. */
    public void check(long apiKeyId) {
        long now = System.currentTimeMillis();
        Deque<Long> window = windows.computeIfAbsent(apiKeyId, id -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() >= WINDOW_MILLIS) {
                window.pollFirst();
            }
            if (window.size() >= limitPerMinute) {
                long oldest = window.peekFirst();
                int retryAfter = (int) Math.max(1, (WINDOW_MILLIS - (now - oldest)) / 1000);
                throw new TooManyRequestsException(
                        "Rate limit exceeded: " + limitPerMinute
                                + " requests per minute per API key. Try again in "
                                + retryAfter + " seconds.", retryAfter);
            }
            window.addLast(now);
        }
    }

    public int limitPerMinute() {
        return limitPerMinute;
    }
}
