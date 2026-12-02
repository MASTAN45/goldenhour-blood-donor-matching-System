package com.lifelink.controller;

import com.lifelink.dto.AdminDtos.*;
import com.lifelink.entity.AuditLog;
import com.lifelink.entity.User;
import com.lifelink.realtime.RealtimeEvent;
import com.lifelink.realtime.RealtimePublisher;
import com.lifelink.repository.AuditLogRepository;
import com.lifelink.repository.UserRepository;
import com.lifelink.security.AdminStepUpService;
import com.lifelink.security.AuthUser;
import com.lifelink.service.AdminService;
import com.lifelink.service.RegistrationRules;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService admin;
    private final RealtimePublisher publisher;
    private final AuditLogRepository auditLogs;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    private AdminStepUpService stepUpService;

    @Autowired(required = false)
    public void setStepUpService(AdminStepUpService stepUpService) {
        this.stepUpService = stepUpService;
    }

    private void requireStepUp(AuthUser user) {
        if (stepUpService != null) {
            stepUpService.requireRecentStepUp(user.id());
        }
    }

    // ---------------------------------------------------------
    // Step-up authentication (10-minute confirmation window)
    // ---------------------------------------------------------

    @PostMapping("/step-up")
    public Map<String, Object> verifyStepUp(
            @AuthenticationPrincipal AuthUser authUser,
            @Valid @RequestBody StepUpRequest req,
            HttpServletRequest servletReq) {
        User u = users.findById(authUser.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (!passwordEncoder.matches(req.password(), u.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid password");
        }
        if (stepUpService != null) {
            stepUpService.recordStepUp(authUser.id());
        }
        try {
            auditLogs.save(AuditLog.builder()
                    .actor(u)
                    .action("ADMIN_STEP_UP_VERIFIED")
                    .entity("User")
                    .entityId(u.getId())
                    .ipAddress(servletReq.getRemoteAddr())
                    .build());
        } catch (Exception ignored) {}
        return Map.of("verified", true, "expiresInSeconds", AdminStepUpService.STEP_UP_TTL.toSeconds());
    }

    @GetMapping("/step-up/status")
    public Map<String, Object> stepUpStatus(@AuthenticationPrincipal AuthUser authUser) {
        boolean verified = stepUpService != null && stepUpService.isVerified(authUser.id());
        long remaining = stepUpService != null ? stepUpService.remainingSeconds(authUser.id()) : 0L;
        return Map.of("verified", verified, "remainingSeconds", remaining);
    }

    // ---------------------------------------------------------
    // Hospitals
    // ---------------------------------------------------------

    private static final java.util.Set<String> ALLOWED_HOSPITAL_SORTS = java.util.Set.of("createdAt", "name", "status");
    private static final java.util.Set<String> ALLOWED_DONOR_SORTS = java.util.Set.of("createdAt", "fullName", "reliabilityScore");
    private static final java.util.Set<String> ALLOWED_REQUEST_SORTS = java.util.Set.of("createdAt", "urgency", "status");

    private void validateSort(String sort, java.util.Set<String> allowed) {
        if (sort != null && !sort.isBlank() && !allowed.contains(sort.trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid sort field: " + sort);
        }
    }

    public ResponseEntity<?> hospitals(String status, String city, String search, Integer page, Integer size) {
        return hospitals(status, city, search, page, size, null);
    }

    @GetMapping("/hospitals")
    public ResponseEntity<?> hospitals(
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort) {
        validateSort(sort, ALLOWED_HOSPITAL_SORTS);
        if (page != null) {
            return ResponseEntity.ok(admin.listHospitals(status, city, search, page, size != null ? size : 20));
        }
        return ResponseEntity.ok(admin.list(status));
    }

    @GetMapping("/hospitals/{id}")
    public HospitalDetailAdminView getHospital(@PathVariable Long id) {
        return admin.getHospitalDetail(id);
    }

    @PostMapping("/hospitals/{id}/verify")
    public HospitalAdminView verify(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, HttpServletRequest req) {
        HospitalAdminView v = admin.verify(id, user.id());
        publisher.toUser(v.userId(), RealtimeEvent.of("HOSPITAL_VERIFIED", null, "Hospital verified",
                "You can now post urgent blood requests.", null));

        try {
            User actor = users.findById(user.id()).orElse(null);
            auditLogs.save(AuditLog.builder()
                    .actor(actor)
                    .action("HOSPITAL_VERIFIED")
                    .entity("Hospital")
                    .entityId(id)
                    .detailsJson("{\"name\":\"" + v.name() + "\",\"city\":\"" + v.city() + "\"}")
                    .ipAddress(req.getRemoteAddr())
                    .build());
        } catch (Exception ignored) {}

        return v;
    }

    @PostMapping("/hospitals/{id}/reject")
    public HospitalAdminView reject(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                    @Valid @RequestBody RejectRequest body, HttpServletRequest req) {
        HospitalAdminView v = admin.reject(id, user.id(), body.reason());
        publisher.toUser(v.userId(), RealtimeEvent.of("HOSPITAL_REJECTED", null, "Verification declined",
                body.reason().trim(), null));

        try {
            User actor = users.findById(user.id()).orElse(null);
            auditLogs.save(AuditLog.builder()
                    .actor(actor)
                    .action("HOSPITAL_REJECTED")
                    .entity("Hospital")
                    .entityId(id)
                    .detailsJson("{\"name\":\"" + v.name() + "\",\"reason\":\"" + body.reason().replace("\"", "\\\"") + "\"}")
                    .ipAddress(req.getRemoteAddr())
                    .build());
        } catch (Exception ignored) {}

        return v;
    }

    @PostMapping("/hospitals/{id}/suspend")
    public HospitalAdminView suspendHospital(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                             @Valid @RequestBody SuspendRequest body, HttpServletRequest req) {
        requireStepUp(user);
        HospitalAdminView v = admin.suspendHospital(id, user.id(), body.reason());
        try {
            User actor = users.findById(user.id()).orElse(null);
            auditLogs.save(AuditLog.builder()
                    .actor(actor)
                    .action("HOSPITAL_SUSPENDED")
                    .entity("Hospital")
                    .entityId(id)
                    .detailsJson("{\"name\":\"" + v.name() + "\",\"reason\":\"" + body.reason().replace("\"", "\\\"") + "\"}")
                    .ipAddress(req.getRemoteAddr())
                    .build());
        } catch (Exception ignored) {}

        return v;
    }

    @PostMapping("/hospitals/{id}/reactivate")
    public HospitalAdminView reactivateHospital(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, HttpServletRequest req) {
        requireStepUp(user);
        HospitalAdminView v = admin.reactivateHospital(id, user.id());
        try {
            User actor = users.findById(user.id()).orElse(null);
            auditLogs.save(AuditLog.builder()
                    .actor(actor)
                    .action("HOSPITAL_REACTIVATED")
                    .entity("Hospital")
                    .entityId(id)
                    .detailsJson("{\"name\":\"" + v.name() + "\"}")
                    .ipAddress(req.getRemoteAddr())
                    .build());
        } catch (Exception ignored) {}

        return v;
    }

    @PutMapping("/hospitals/{id}/notes")
    public HospitalDetailAdminView updateHospitalNotes(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                       @Valid @RequestBody AdminNotesRequest body, HttpServletRequest req) {
        HospitalDetailAdminView v = admin.updateHospitalNotes(id, user.id(), body.notes());
        try {
            User actor = users.findById(user.id()).orElse(null);
            auditLogs.save(AuditLog.builder()
                    .actor(actor)
                    .action("HOSPITAL_NOTES_UPDATED")
                    .entity("Hospital")
                    .entityId(id)
                    .ipAddress(req.getRemoteAddr())
                    .build());
        } catch (Exception ignored) {}

        return v;
    }

    // ---------------------------------------------------------
    // Donors
    // ---------------------------------------------------------

    public PageResponse<DonorAdminView> listDonors(
            String bloodGroup, String city, String status, String search, int page, int size) {
        return listDonors(bloodGroup, city, status, search, page, size, null);
    }

    @GetMapping("/donors")
    public PageResponse<DonorAdminView> listDonors(
            @RequestParam(defaultValue = "ALL") String bloodGroup,
            @RequestParam(required = false) String city,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        validateSort(sort, ALLOWED_DONOR_SORTS);
        return admin.listDonors(bloodGroup, city, status, search, page, size);
    }

    @GetMapping("/donors/{id}")
    public DonorDetailAdminView getDonor(@PathVariable Long id) {
        return admin.getDonorDetail(id);
    }

    @PostMapping("/donors/{id}/reveal")
    public DonorRevealView revealDonorContact(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                              @Valid @RequestBody RevealContactRequest body, HttpServletRequest req) {
        requireStepUp(user);
        return admin.revealDonor(id, user.id(), body.reason(), req.getRemoteAddr());
    }

    @PostMapping("/donors/{id}/suspend")
    public DonorDetailAdminView suspendDonor(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                             @Valid @RequestBody SuspendRequest body, HttpServletRequest req) {
        requireStepUp(user);
        DonorDetailAdminView v = admin.suspendDonor(id, user.id(), body.reason());
        try {
            User actor = users.findById(user.id()).orElse(null);
            auditLogs.save(AuditLog.builder()
                    .actor(actor)
                    .action("DONOR_SUSPENDED")
                    .entity("DonorProfile")
                    .entityId(id)
                    .detailsJson("{\"reason\":\"" + body.reason().replace("\"", "\\\"") + "\"}")
                    .ipAddress(req.getRemoteAddr())
                    .build());
        } catch (Exception ignored) {}

        return v;
    }

    @PostMapping("/donors/{id}/reactivate")
    public DonorDetailAdminView reactivateDonor(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, HttpServletRequest req) {
        requireStepUp(user);
        DonorDetailAdminView v = admin.reactivateDonor(id, user.id());
        try {
            User actor = users.findById(user.id()).orElse(null);
            auditLogs.save(AuditLog.builder()
                    .actor(actor)
                    .action("DONOR_REACTIVATED")
                    .entity("DonorProfile")
                    .entityId(id)
                    .ipAddress(req.getRemoteAddr())
                    .build());
        } catch (Exception ignored) {}

        return v;
    }

    @PutMapping("/donors/{id}/notes")
    public DonorDetailAdminView updateDonorNotes(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                 @Valid @RequestBody AdminNotesRequest body, HttpServletRequest req) {
        DonorDetailAdminView v = admin.updateDonorNotes(id, user.id(), body.notes());
        try {
            User actor = users.findById(user.id()).orElse(null);
            auditLogs.save(AuditLog.builder()
                    .actor(actor)
                    .action("DONOR_NOTES_UPDATED")
                    .entity("DonorProfile")
                    .entityId(id)
                    .ipAddress(req.getRemoteAddr())
                    .build());
        } catch (Exception ignored) {}

        return v;
    }

    // ---------------------------------------------------------
    // Requests
    // ---------------------------------------------------------

    public PageResponse<RequestAdminView> listRequests(
            String status, String urgency, String bloodGroup, Long hospitalId, int page, int size) {
        return listRequests(status, urgency, bloodGroup, hospitalId, page, size, null);
    }

    @GetMapping("/requests")
    public PageResponse<RequestAdminView> listRequests(
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "ALL") String urgency,
            @RequestParam(defaultValue = "ALL") String bloodGroup,
            @RequestParam(required = false) Long hospitalId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        validateSort(sort, ALLOWED_REQUEST_SORTS);
        return admin.listRequests(status, urgency, bloodGroup, hospitalId, page, size);
    }

    @GetMapping("/requests/{id}")
    public RequestDetailAdminView getRequest(@PathVariable Long id) {
        return admin.getRequestDetail(id);
    }

    @PostMapping("/requests/{id}/cancel")
    public RequestDetailAdminView cancelRequest(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                                @Valid @RequestBody CancelRequestAdmin body, HttpServletRequest req) {
        return admin.cancelRequestByAdmin(id, user.id(), body.reason());
    }

    // ---------------------------------------------------------
    // Stats & System & Profile
    // ---------------------------------------------------------

    @GetMapping("/stats")
    public Stats stats() {
        return admin.stats();
    }

    @GetMapping("/profile")
    public AdminProfileView profile(@AuthenticationPrincipal AuthUser authUser) {
        User u = users.findById(authUser.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return new AdminProfileView(
                u.getId(),
                u.getEmail(),
                u.getPhone(),
                u.getRole().name(),
                u.getLastLoginAt(),
                u.getCreatedAt()
        );
    }

    @GetMapping("/audit")
    public List<AuditLogView> getAuditLogs() {
        return auditLogs.findRecentAuditLogs().stream()
                .map(log -> new AuditLogView(
                        log.getId(),
                        log.getActor() != null ? log.getActor().getId() : null,
                        log.getActor() != null ? log.getActor().getEmail() : "system",
                        log.getAction(),
                        log.getEntity(),
                        log.getEntityId(),
                        log.getDetailsJson(),
                        log.getIpAddress(),
                        log.getCreatedAt()
                ))
                .collect(Collectors.toList());
    }

    @GetMapping("/export/{type}")
    public ResponseEntity<byte[]> exportCsv(@AuthenticationPrincipal AuthUser user, @PathVariable String type) {
        requireStepUp(user);
        String csv = admin.exportCsv(type);
        String filename = "admin-" + type + "-" + LocalDate.now() + ".csv";
        byte[] bom = new byte[] { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };
        byte[] csvBytes = csv.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] result = new byte[bom.length + csvBytes.length];
        System.arraycopy(bom, 0, result, 0, bom.length);
        System.arraycopy(csvBytes, 0, result, bom.length, csvBytes.length);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(result);
    }

    @PostMapping("/password/change")
    @Transactional
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal AuthUser authUser,
            @Valid @RequestBody ChangePasswordRequest req,
            HttpServletRequest servletReq) {
        User u = users.findById(authUser.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (!passwordEncoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is incorrect");
        }

        String issue = RegistrationRules.validatePasswordIssues(req.newPassword(), u.getEmail());
        if (issue != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, issue);
        }

        u.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        users.save(u);

        try {
            auditLogs.save(AuditLog.builder()
                    .actor(u)
                    .action("PASSWORD_CHANGED")
                    .entity("User")
                    .entityId(u.getId())
                    .ipAddress(servletReq.getRemoteAddr())
                    .build());
        } catch (Exception ignored) {}

        return ResponseEntity.noContent().build();
    }
}
