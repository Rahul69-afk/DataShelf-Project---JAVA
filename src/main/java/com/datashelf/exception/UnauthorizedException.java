package com.datashelf.exception;

import org.springframework.http.HttpStatus;

/** 401 - no logged-in session, or a missing/invalid X-API-Key header. */
public class UnauthorizedException extends ApiException {

    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }
}
