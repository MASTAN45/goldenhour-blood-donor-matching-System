package com.lifelink.exception;

import com.lifelink.security.RequestBodySizeLimitFilter;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private ResponseEntity<ApiError> build(HttpStatus s, String code, String msg, Map<String, String> details) {
        return ResponseEntity.status(s).body(new ApiError(Instant.now(), s.value(), code, msg, details));
    }

    @ExceptionHandler(FieldErrorsException.class)
    ResponseEntity<ApiError> fields(FieldErrorsException e) {
        return build(e.getStatus(), e.getCode(), e.getMessage(), e.getDetails());
    }

    @ExceptionHandler(RequestAlreadyFilledException.class)
    ResponseEntity<ApiError> filled(RequestAlreadyFilledException e) {
        return build(HttpStatus.CONFLICT, "REQUEST_ALREADY_FILLED", "This request has already been filled", null);
    }

    @ExceptionHandler(DonorBusyException.class)
    ResponseEntity<ApiError> donorBusy(DonorBusyException e) {
        Map<String, String> details = new LinkedHashMap<>();
        e.getDetails().forEach((k, v) -> details.put(k, v.toString()));
        return build(HttpStatus.CONFLICT, "DONOR_BUSY", "You already have an active donation commitment", details);
    }

    @ExceptionHandler(DonorInCooldownException.class)
    ResponseEntity<ApiError> donorCooldown(DonorInCooldownException e) {
        Map<String, String> details = new LinkedHashMap<>();
        e.getDetails().forEach((k, v) -> details.put(k, v.toString()));
        return build(HttpStatus.CONFLICT, "DONOR_IN_COOLDOWN", "You are in the donation cooldown period", details);
    }

    @ExceptionHandler(InvalidStateTransitionException.class)
    ResponseEntity<ApiError> invalidTransition(InvalidStateTransitionException e) {
        return build(HttpStatus.CONFLICT, "INVALID_STATE_TRANSITION", e.getMessage(), null);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    ResponseEntity<ApiError> rateLimited(RateLimitExceededException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()))
                .body(new ApiError(Instant.now(), 429, "TOO_MANY_REQUESTS", e.getMessage(), null));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ApiError> status(ResponseStatusException e) {
        HttpStatus s = HttpStatus.valueOf(e.getStatusCode().value());
        String reason = e.getReason() == null ? s.getReasonPhrase() : e.getReason();
        String code = s.name();
        if (reason.startsWith("TOTP_REQUIRED:")) {
            code = "TOTP_REQUIRED";
        } else if (reason.startsWith("STEP_UP_REQUIRED:")) {
            code = "STEP_UP_REQUIRED";
        }
        return build(s, code, reason, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> invalid(MethodArgumentNotValidException e) {
        Map<String, String> d = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> d.put(f.getField(), f.getDefaultMessage()));
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed", d);
    }

    @ExceptionHandler({ConstraintViolationException.class, MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    ResponseEntity<ApiError> badParameter(Exception e) {
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Invalid request parameter", null);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> unreadable(HttpMessageNotReadableException e) {
        if (RequestBodySizeLimitFilter.containsPayloadTooLarge(e)) {
            return build(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE",
                    "Request body exceeds maximum allowed size of 100 KB", null);
        }
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Malformed JSON or invalid value", null);
    }

    @ExceptionHandler(RequestBodySizeLimitFilter.PayloadTooLargeException.class)
    ResponseEntity<ApiError> payloadTooLarge(RequestBodySizeLimitFilter.PayloadTooLargeException e) {
        return build(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE",
                "Request body exceeds maximum allowed size of 100 KB", null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiError> multipartTooLarge(MaxUploadSizeExceededException e) {
        return build(HttpStatus.PAYLOAD_TOO_LARGE, "PAYLOAD_TOO_LARGE",
                "Upload exceeds maximum allowed size", null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiError> methodNotAllowed(HttpRequestMethodNotSupportedException e) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "HTTP method not supported", null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiError> unsupportedMediaType(HttpMediaTypeNotSupportedException e) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "Unsupported content type", null);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ApiError> locking(ObjectOptimisticLockingFailureException e) {
        return build(HttpStatus.CONFLICT, "CONCURRENT_UPDATE", "The record was changed by someone else, please retry", null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> integrity(DataIntegrityViolationException e) {
        return build(HttpStatus.CONFLICT, "DATA_CONFLICT", "Duplicate or conflicting data", null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiError> noResource(NoResourceFoundException e) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", "The requested resource was not found.", null);
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    ResponseEntity<ApiError> noHandler(NoHandlerFoundException e) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", "The requested endpoint does not exist.", null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> accessDenied(AccessDeniedException e) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not have permission to access this resource.", null);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> catchAll(Exception e) {
        String correlationId = UUID.randomUUID().toString();
        log.error("Unhandled internal error correlationId={}", correlationId, e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected error occurred. Reference: " + correlationId,
                Map.of("correlationId", correlationId));
    }
}
