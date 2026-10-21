package com.hms.common.exception;

/**
 * Raised when a requested resource does not exist or is not visible to the caller.
 * Carries the domain error code returned to clients.
 */
public class ResourceNotFoundException extends RuntimeException {

    private final String code;

    public ResourceNotFoundException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
