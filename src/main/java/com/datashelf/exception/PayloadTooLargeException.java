package com.datashelf.exception;

import org.springframework.http.HttpStatus;

/** 413 - the uploaded file (or the whole multipart request) is larger than 10 MB. */
public class PayloadTooLargeException extends ApiException {

    public PayloadTooLargeException(String message) {
        super(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE", message);
    }
}
