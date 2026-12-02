package com.lifelink.controller;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Handles error dispatches to /error ensuring JSON ApiError format is always returned.
 */
@RestController
public class CustomErrorController implements ErrorController {

    @PreAuthorize("permitAll()")
    @RequestMapping("/error")
    public ResponseEntity<Map<String, String>> handleError(HttpServletRequest request) {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int statusCode = 404;
        if (status != null) {
            try {
                statusCode = Integer.parseInt(status.toString());
            } catch (NumberFormatException ignored) {
                statusCode = 500;
            }
        }

        HttpStatus httpStatus = HttpStatus.resolve(statusCode);
        if (httpStatus == null) httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;

        String code = httpStatus == HttpStatus.NOT_FOUND ? "NOT_FOUND" : httpStatus.name();
        String message = httpStatus == HttpStatus.NOT_FOUND
                ? "The requested endpoint does not exist."
                : (httpStatus.is5xxServerError() ? "An unexpected error occurred." : httpStatus.getReasonPhrase());

        return ResponseEntity.status(httpStatus).body(Map.of("code", code, "message", message));
    }
}
