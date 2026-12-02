package com.lifelink.controller;

import com.lifelink.security.AuthUser;
import com.lifelink.service.CsvImportService;
import com.lifelink.util.TextSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/import")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class CsvImportController {

    private final CsvImportService importService;

    private String normalizeImportType(String type) {
        if (type == null || (!"hospitals".equalsIgnoreCase(type.trim()) && !"donors".equalsIgnoreCase(type.trim()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Import type must be 'hospitals' or 'donors'");
        }
        return type.trim().toLowerCase();
    }

    @GetMapping("/{type}/template")
    public ResponseEntity<String> getTemplate(@PathVariable String type) {
        String normalizedType = normalizeImportType(type);
        String template = importService.generateTemplate(normalizedType);
        String filename = normalizedType + "-template.csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(template);
    }

    @PostMapping(value = "/{type}/preview", consumes = {MediaType.TEXT_PLAIN_VALUE, "text/csv", MediaType.ALL_VALUE})
    public ResponseEntity<Map<String, Object>> preview(
            @PathVariable String type,
            @RequestBody String csvContent,
            @RequestParam(required = false, defaultValue = "upload.csv") String filename,
            @AuthenticationPrincipal AuthUser user) {
        String normalizedType = normalizeImportType(type);
        String safeFilename = TextSanitizer.cleanAndLimit(filename, 100);
        log.info("[AUDIT] Admin {} requested preview for {} import", user.id(), normalizedType);
        Map<String, Object> preview = importService.preview(csvContent, normalizedType, safeFilename, user.id());
        return ResponseEntity.ok(preview);
    }

    @PostMapping("/{jobId}/commit")
    public ResponseEntity<Map<String, Object>> commit(
            @PathVariable Long jobId,
            @RequestBody(required = false) Map<String, Object> options,
            @AuthenticationPrincipal AuthUser user) {
        log.info("[AUDIT] Admin {} committed import job {}", user.id(), jobId);
        Map<String, Object> result = importService.commit(jobId, user.id(), options);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/{jobId}/cancel")
    public ResponseEntity<Map<String, Object>> cancel(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthUser user) {
        log.info("[AUDIT] Admin {} cancelled import job {}", user.id(), jobId);
        Map<String, Object> result = importService.cancel(jobId, user.id());
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{jobId}")
    public ResponseEntity<Map<String, Object>> getJob(
            @PathVariable Long jobId,
            @AuthenticationPrincipal AuthUser user) {
        return ResponseEntity.ok(importService.getJob(jobId, user.id()));
    }

    @GetMapping("/jobs")
    public ResponseEntity<List<Map<String, Object>>> listJobs(
            @AuthenticationPrincipal AuthUser user) {
        return ResponseEntity.ok(importService.listJobs(user.id()));
    }
}
