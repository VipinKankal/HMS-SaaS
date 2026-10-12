package com.hms.common.exception;

/**
 * Authentication failure such as invalid credentials or an invalid refresh token (HTTP 401).
 */
public class UnauthorizedException extends DomainException {

    public UnauthorizedException(String code, String message) {
        super(code, message);
    }
}
