package com.coworkhub.business.exception;

/** The request is syntactically valid but its data is not usable. Mapped to HTTP 400. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
