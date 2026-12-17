package com.coworkhub.business.exception;

/** A business rule (RN-xx) or integrity restriction was violated. Mapped to HTTP 409. */
public class BusinessRuleException extends RuntimeException {

    private final String code;

    public BusinessRuleException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
