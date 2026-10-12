package com.hms.common.exception;

/**
 * A domain/business rule rejected an otherwise well-formed request (HTTP 422).
 */
public class BusinessRuleException extends DomainException {

    public BusinessRuleException(String code, String message) {
        super(code, message);
    }
}
