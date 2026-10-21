package com.hms.common.exception;

/**
 * Authenticated caller is not permitted to perform the operation (HTTP 403).
 */
public class AuthorizationException extends DomainException {

    public AuthorizationException(String code, String message) {
        super(code, message);
    }

    public AuthorizationException(String message) {
        super("ACCESS_DENIED", message);
    }
}
