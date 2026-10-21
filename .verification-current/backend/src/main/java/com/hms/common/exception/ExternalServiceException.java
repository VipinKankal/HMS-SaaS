package com.hms.common.exception;

/**
 * A required external dependency (PACS, payment gateway, provider) is unavailable (HTTP 503).
 */
public class ExternalServiceException extends DomainException {

    public ExternalServiceException(String code, String message) {
        super(code, message);
    }

    public ExternalServiceException(String code, String message, Throwable cause) {
        super(code, message, cause);
    }
}
