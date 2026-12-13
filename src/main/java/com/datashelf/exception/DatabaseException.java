package com.datashelf.exception;

import org.springframework.http.HttpStatus;

/** 500 - a JDBC failure. The SQL error is logged, never sent to the browser. */
public class DatabaseException extends ApiException {

    public DatabaseException(String message, Throwable cause) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, "DATABASE_ERROR",
                "A database error occurred. Please try again.");
        initCause(cause);
    }
}
