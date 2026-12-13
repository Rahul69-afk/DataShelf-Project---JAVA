package com.datashelf.exception;

import org.springframework.http.HttpStatus;

/** 404 - dataset, review, category or endpoint does not exist (or is not visible). */
public class NotFoundException extends ApiException {

    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }
}
