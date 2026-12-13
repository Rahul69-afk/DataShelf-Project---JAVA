package com.datashelf.exception;

import org.springframework.http.HttpStatus;

/** 409 - duplicate username/email, or a second review for the same dataset. */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "CONFLICT", message);
    }
}
