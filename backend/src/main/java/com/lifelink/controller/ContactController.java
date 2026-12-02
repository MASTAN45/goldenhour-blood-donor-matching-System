package com.lifelink.controller;

import com.lifelink.dto.ContactDtos.HospitalContactView;
import com.lifelink.security.AuthUser;
import com.lifelink.service.ContactService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/requests")
@RequiredArgsConstructor
public class ContactController {
    private final ContactService contacts;

    @GetMapping("/{id}/contact")
    @PreAuthorize("hasRole('DONOR')")
    public HospitalContactView contact(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return contacts.forAcceptedDonor(id, user.id());
    }
}