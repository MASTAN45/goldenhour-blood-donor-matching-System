package com.lifelink.exception;

import org.springframework.http.HttpStatus;
import java.util.Map;

/** Carries per-field messages so the UI can show each error under the right input. */
public class FieldErrorsException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final Map<String, String> details;

    public FieldErrorsException(HttpStatus status, String code, String message, Map<String, String> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Map<String, String> getDetails() {
        return details;
    }
}