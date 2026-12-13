package com.datashelf.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class for errors that are safe to show to clients.
 *
 * <p>Controllers and services throw these; {@code GlobalExceptionHandler} turns them into
 * the consistent JSON error body: {status, error, message, path, timestamp}.</p>
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
