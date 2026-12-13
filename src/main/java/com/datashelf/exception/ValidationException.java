package com.datashelf.exception;

import org.springframework.http.HttpStatus;

/** 400 - the request body, query string or CSV content is invalid. */
public class ValidationException extends ApiException {

    public ValidationException(String message) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }
}
