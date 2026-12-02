package com.lifelink.controller;

import com.lifelink.util.TextSanitizer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Accepts lightweight client-side error reports from the ErrorBoundary component.
 * No PII is stored — only the error message, route, and component stack trace.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/client-errors")
public class ClientErrorController {

    public record ClientErrorReport(
            @Size(max = 500) String message,
            @Size(max = 200) String route,
            @Size(max = 300) String component
    ) {}

    @PostMapping
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> report(@Valid @RequestBody ClientErrorReport body) {
        String message = TextSanitizer.cleanAndLimit(body != null && body.message() != null ? body.message() : "unknown", 500);
        String route = TextSanitizer.cleanAndLimit(body != null && body.route() != null ? body.route() : "/", 200);
        String component = TextSanitizer.cleanAndLimit(body != null && body.component() != null ? body.component() : "", 300);
        log.warn("CLIENT_ERROR route={} message={} component={}", route, message, component);
        return ResponseEntity.noContent().build();
    }
}
