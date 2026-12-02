package com.lifelink.controller;

import com.lifelink.dto.DonorDtos;
import com.lifelink.security.AuthUser;
import com.lifelink.service.DonorProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;

/**
 * PART B: Donor profile management endpoints
 */
@RestController
@RequestMapping("/api/v1/donors/me")
@PreAuthorize("hasRole('DONOR')")
@RequiredArgsConstructor
public class DonorProfileController {
    private final DonorProfileService profileService;
    private final ObjectMapper objectMapper;


    @PostMapping("/password/change")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody DonorDtos.ChangePasswordRequest request) {
        profileService.changePassword(user.id(), request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/export")
    public ResponseEntity<Resource> exportData(@AuthenticationPrincipal AuthUser user) throws Exception {
        DonorDtos.DonorDataExport data = profileService.exportData(user.id());
        
        String json = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(data);
        ByteArrayResource resource = new ByteArrayResource(json.getBytes());

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=my-donor-data.json")
                .contentType(MediaType.APPLICATION_JSON)
                .contentLength(resource.contentLength())
                .body(resource);
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(
            @AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody DonorDtos.DeleteAccountRequest request) {
        profileService.deleteAccount(user.id(), request.password());
        return ResponseEntity.noContent().build();
    }
}