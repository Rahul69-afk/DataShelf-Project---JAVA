package com.datashelf.exception;

import org.springframework.http.HttpStatus;

/** 403 - logged in, but not the owner of the dataset (or not an admin). */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }
}
