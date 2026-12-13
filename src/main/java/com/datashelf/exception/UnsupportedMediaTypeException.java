package com.datashelf.exception;

import org.springframework.http.HttpStatus;

/** 415 - not a .csv file, or the bytes are binary / not valid UTF-8. */
public class UnsupportedMediaTypeException extends ApiException {

    public UnsupportedMediaTypeException(String message) {
        super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", message);
    }
}
