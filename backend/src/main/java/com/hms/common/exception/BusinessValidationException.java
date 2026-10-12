package com.hms.common.exception;

/**
 * Semantic validation beyond bean validation, e.g. cross-field business validation (HTTP 400).
 */
public class BusinessValidationException extends DomainException {

    public BusinessValidationException(String code, String message) {
        super(code, message);
    }
}
