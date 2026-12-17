package com.coworkhub.business.exception;

/** Wrong username or password. Mapped to HTTP 401. */
public class AuthenticationFailedException extends RuntimeException {

    public AuthenticationFailedException(String message) {
        super(message);
    }
}
