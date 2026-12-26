package com.hms.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.HttpRequestMethodNotSupportedException;

import java.util.List;
import java.util.Objects;

import com.hms.common.response.ApiErrorResponse;
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler({jakarta.validation.ConstraintViolationException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class,
            org.springframework.web.bind.MissingRequestHeaderException.class,
            org.springframework.web.method.annotation.HandlerMethodValidationException.class})
    ResponseEntity<ApiErrorResponse> handleParameterValidation(HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.failure(
                "VALIDATION_ERROR", "Request validation failed", requestId(request)));
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ResponseEntity<ApiErrorResponse> handleUploadTooLarge(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(ApiErrorResponse.failure(
                "DOCUMENT_CONTENT_INVALID", "Each document must be 5 MB or smaller", requestId(request)));
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorResponse> handleIntegrityConflict(HttpServletRequest request) {
        // Never echo SQL, constraint names or conflicting tenant data.
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiErrorResponse.failure(
                "RESOURCE_CONFLICT", "The operation conflicts with existing data", requestId(request)));
    }

    @ExceptionHandler({org.springframework.dao.ConcurrencyFailureException.class,
            jakarta.persistence.OptimisticLockException.class, jakarta.persistence.PessimisticLockException.class})
    ResponseEntity<ApiErrorResponse> handleConcurrentModification(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiErrorResponse.failure(
                "CONCURRENT_MODIFICATION", "The resource changed concurrently; retry the operation", requestId(request)));
    }

    @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
    ResponseEntity<ApiErrorResponse> handleAuthenticationFailure(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiErrorResponse.failure(
                "UNAUTHORIZED", "Authentication is required", requestId(request)));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidRequest(MethodArgumentNotValidException exception,
                                                           HttpServletRequest request) {
        List<String> details = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + Objects.requireNonNullElse(
                        error.getDefaultMessage(), "Invalid value"))
                .distinct()
                .sorted()
                .toList();
        return ResponseEntity.badRequest().body(ApiErrorResponse.failure(
                "VALIDATION_ERROR", "Request validation failed", details, requestId(request)));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> handleUnreadableRequest(HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.failure(
                "INVALID_REQUEST", "Request body is missing or malformed", requestId(request)));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiErrorResponse> handleResourceNotFound(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiErrorResponse.failure(
                "RESOURCE_NOT_FOUND", "The requested resource was not found", requestId(request)));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiErrorResponse> handleMethodNotSupported(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(ApiErrorResponse.failure(
                "METHOD_NOT_ALLOWED", "This HTTP method is not supported for the requested resource", requestId(request)));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ApiErrorResponse> handleDomainResourceNotFound(
            ResourceNotFoundException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiErrorResponse.failure(
                exception.getCode(), exception.getMessage(), requestId(request)));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiErrorResponse> handleTypeMismatch(HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.failure(
                "INVALID_REQUEST", "A request parameter has an invalid format", requestId(request)));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiErrorResponse> handleAccessDenied(HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiErrorResponse.failure(
                "FORBIDDEN", "Access is denied", requestId(request)));
    }

    @ExceptionHandler(InvalidStateTransitionException.class)
    ResponseEntity<ApiErrorResponse> handleInvalidStateTransition(
            InvalidStateTransitionException exception,
            HttpServletRequest request
    ) {
        String message = exception.getMessage() == null || exception.getMessage().isBlank()
                ? "The requested state transition is not allowed"
                : exception.getMessage();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiErrorResponse.failure(
                "INVALID_STATE_TRANSITION", message, requestId(request)));
    }

    @ExceptionHandler(UnauthorizedException.class)
    ResponseEntity<ApiErrorResponse> handleUnauthorized(UnauthorizedException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiErrorResponse.failure(
                exception.getCode(), exception.getMessage(), requestId(request)));
    }

    @ExceptionHandler(LoginRateLimitedException.class)
    ResponseEntity<ApiErrorResponse> handleLoginRateLimited(LoginRateLimitedException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(exception.getRetryAfterSeconds()))
                .body(ApiErrorResponse.failure(exception.getCode(), exception.getMessage(), requestId(request)));
    }

    @ExceptionHandler(AuthorizationException.class)
    ResponseEntity<ApiErrorResponse> handleAuthorization(AuthorizationException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiErrorResponse.failure(
                exception.getCode(), exception.getMessage(), requestId(request)));
    }

    @ExceptionHandler(ConflictException.class)
    ResponseEntity<ApiErrorResponse> handleConflict(ConflictException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiErrorResponse.failure(
                exception.getCode(), exception.getMessage(), requestId(request)));
    }

    @ExceptionHandler(BusinessRuleException.class)
    ResponseEntity<ApiErrorResponse> handleBusinessRule(BusinessRuleException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(ApiErrorResponse.failure(
                exception.getCode(), exception.getMessage(), requestId(request)));
    }

    @ExceptionHandler(BusinessValidationException.class)
    ResponseEntity<ApiErrorResponse> handleBusinessValidation(
            BusinessValidationException exception,
            HttpServletRequest request
    ) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.failure(
                exception.getCode(), exception.getMessage(), requestId(request)));
    }

    @ExceptionHandler(ExternalServiceException.class)
    ResponseEntity<ApiErrorResponse> handleExternalService(
            ExternalServiceException exception,
            HttpServletRequest request
    ) {
        LOGGER.error("External service failure code={}", exception.getCode());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiErrorResponse.failure(
                exception.getCode(), exception.getMessage(), requestId(request)));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> handleUnexpectedException(
            Exception exception,
            HttpServletRequest request
    ) {
        LOGGER.error("Unhandled exception type {} message={}", exception.getClass().getName(), exception.getMessage(), exception);

        ApiErrorResponse body = ApiErrorResponse.failure(
                "INTERNAL_SERVER_ERROR",
                "An unexpected error occurred",
                requestId(request)
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }

    private static String requestId(HttpServletRequest request) {
        Object requestId = request.getAttribute("requestId");
        return requestId instanceof String value && !value.isBlank() ? value : null;
    }
}
