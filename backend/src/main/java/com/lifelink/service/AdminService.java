package com.lifelink.service;

import com.lifelink.dto.AdminDtos.*;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {
    private final HospitalRepository hospitals;
    private final DonorProfileRepository donors;
    private final BloodRequestRepository requests;
    private final EmailOutboxRepository outbox;
    private final UserRepository users;
    private final AuditLogRepository auditLogs;
    private final RefreshTokenRepository refreshTokens;
    private final HospitalStaffMemberRepository hospitalStaff;
    private final DonorResponseRepository donorResponses;
    private final DonationRecordRepository donationRecords;

    public static String statusOf(Hospital h) {
        if (!h.getUser().isEnabled()) return "SUSPENDED";
        if (h.isVerified()) return "VERIFIED";
        return h.getRejectionReason() != null ? "REJECTED" : "PENDING";
    }

    public static String statusOf(DonorProfile d) {
        if (!d.getUser().isEnabled()) return "SUSPENDED";
        if (d.getLastDonationDate() != null) {
            long cooldownDays = d.getGender() == Gender.FEMALE ? 120 : 90;
            if (d.getLastDonationDate().plusDays(cooldownDays).isAfter(LocalDate.now())) {
                return "COOLDOWN";
            }
        }
        if (!d.isAvailable()) return "UNAVAILABLE";
        if (!d.isHealthDeclarationOk()) return "HEALTH_DECLARATION_PENDING";
        return "AVAILABLE";
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) return "";
        String trimmed = phone.trim();
        if (trimmed.length() <= 4) return "****";
        return "*".repeat(trimmed.length() - 4) + trimmed.substring(trimmed.length() - 4);
    }

    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) return "";
        String trimmed = email.trim();
        int at = trimmed.indexOf('@');
        if (at <= 1) return "***" + trimmed.substring(Math.max(0, at));
        return trimmed.substring(0, 1) + "***" + trimmed.substring(at);
    }

    public static String maskName(String name) {
        if (name == null || name.isBlank()) return "";
        String[] parts = name.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(" ");
            String p = parts[i];
            if (p.length() <= 1) sb.append(p).append("*");
            else sb.append(p.charAt(0)).append("*".repeat(Math.min(4, p.length() - 1)));
        }
        return sb.toString();
    }

    // ---------------------------------------------------------
    // Hospitals
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public List<HospitalAdminView> list(String status) {
        String s = status == null ? "ALL" : status.toUpperCase();
        return hospitals.findAllWithUser().stream().map(this::view)
                .filter(v -> s.equals("ALL") || v.status().equals(s)).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<HospitalAdminView> listHospitals(String status, String city, String search, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        String s = status == null ? "ALL" : status.toUpperCase();
        String c = city == null ? "" : city.trim().toLowerCase();
        String q = search == null ? "" : search.trim().toLowerCase();

        List<HospitalAdminView> all = hospitals.findAllWithUser().stream()
                .map(this::view)
                .filter(h -> s.equals("ALL") || h.status().equals(s))
                .filter(h -> c.isEmpty() || (h.city() != null && h.city().toLowerCase().contains(c)))
                .filter(h -> q.isEmpty() ||
                        (h.name() != null && h.name().toLowerCase().contains(q)) ||
                        (h.registrationNo() != null && h.registrationNo().toLowerCase().contains(q)) ||
                        (h.email() != null && h.email().toLowerCase().contains(q)))
                .toList();

        return paginate(all, safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public HospitalDetailAdminView getHospitalDetail(Long id) {
        Hospital h = find(id);
        List<HospitalStaffView> staff = hospitalStaff.findByHospital_IdOrderByIdAsc(id).stream()
                .map(s -> new HospitalStaffView(s.getId(), s.getName(), s.getRole(), s.getPhone(), s.getEmail()))
                .toList();

        long totalReqs = requests.countByHospital_Id(id);
        long activeReqs = requests.countByHospital_IdAndStatusIn(id, List.of(RequestStatus.OPEN, RequestStatus.PARTIALLY_FILLED));

        return new HospitalDetailAdminView(
                h.getId(), h.getUser().getId(), h.getUser().getEmail(), h.getName(), h.getType(),
                h.getRegistrationNo(), h.getAddress(), h.getCity(), h.getState(), h.getPostalCode(),
                h.getPhone(), h.getEmergencyContact(), h.is24x7(), h.getBloodBankPhone(),
                h.getLatitude(), h.getLongitude(), statusOf(h), h.getRejectionReason(),
                h.getVerifiedAt(), h.getVerifiedBy(), h.getCreatedAt(), h.getAdminNotes(),
                h.getUser().isEnabled(), staff, totalReqs, activeReqs
        );
    }

    @Transactional
    public HospitalAdminView verify(Long id, Long adminId) {
        Hospital h = find(id);

        String normalized = normalizeHospitalName(h.getName());
        hospitals.findAll().stream()
                .filter(existing -> !existing.getId().equals(h.getId()))
                .filter(existing -> existing.getCity().equalsIgnoreCase(h.getCity()))
                .filter(existing -> normalizeHospitalName(existing.getName()).equals(normalized))
                .findFirst()
                .ifPresent(duplicate -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "A hospital with this name (after normalization) already exists in " + h.getCity());
                });

        h.setVerified(true);
        h.setVerifiedBy(adminId);
        h.setVerifiedAt(LocalDateTime.now());
        h.setRejectionReason(null);
        Hospital saved = hospitals.save(h);

        try {
            outbox.save(EmailOutbox.builder()
                    .user(h.getUser())
                    .emailType(EmailType.HOSPITAL_APPROVED)
                    .build());
        } catch (Exception ignored) {
        }

        return view(saved);
    }

    private String normalizeHospitalName(String name) {
        return name.toLowerCase()
                .replaceAll("[\\s\\-_.,()\\[\\]{}/'\\\\&+]", "");
    }

    @Transactional
    public HospitalAdminView reject(Long id, Long adminId, String reason) {
        Hospital h = find(id);
        h.setVerified(false);
        h.setVerifiedBy(adminId);
        h.setVerifiedAt(null);
        h.setRejectionReason(com.lifelink.util.TextSanitizer.cleanAndLimit(reason, 500));
        Hospital saved = hospitals.save(h);

        try {
            outbox.save(EmailOutbox.builder()
                    .user(h.getUser())
                    .emailType(EmailType.HOSPITAL_REJECTED)
                    .build());
        } catch (Exception ignored) {
        }

        return view(saved);
    }

    @Transactional
    public HospitalAdminView suspendHospital(Long id, Long adminId, String reason) {
        Hospital h = find(id);
        User u = h.getUser();
        u.setEnabled(false);
        users.save(u);
        refreshTokens.deleteByUser_Id(u.getId());

        try {
            outbox.save(EmailOutbox.builder()
                    .user(u)
                    .emailType(EmailType.HOSPITAL_SUSPENDED)
                    .build());
        } catch (Exception ignored) {
        }

        return view(h);
    }

    @Transactional
    public HospitalAdminView reactivateHospital(Long id, Long adminId) {
        Hospital h = find(id);
        User u = h.getUser();
        u.setEnabled(true);
        users.save(u);
        return view(h);
    }

    @Transactional
    public HospitalDetailAdminView updateHospitalNotes(Long id, Long adminId, String notes) {
        Hospital h = find(id);
        h.setAdminNotes(notes != null ? com.lifelink.util.TextSanitizer.cleanAndLimit(notes, 2000) : null);
        hospitals.save(h);
        return getHospitalDetail(id);
    }

    // ---------------------------------------------------------
    // Donors
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public PageResponse<DonorAdminView> listDonors(String bloodGroup, String city, String status, String search, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        String bg = bloodGroup == null ? "ALL" : bloodGroup.toUpperCase();
        String c = city == null ? "" : city.trim().toLowerCase();
        String s = status == null ? "ALL" : status.toUpperCase();
        String q = search == null ? "" : search.trim().toLowerCase();

        List<DonorAdminView> all = donors.findAllWithUser().stream()
                .map(this::viewDonor)
                .filter(d -> bg.equals("ALL") || (d.bloodGroup() != null && d.bloodGroup().name().equals(bg)))
                .filter(d -> c.isEmpty() || (d.city() != null && d.city().toLowerCase().contains(c)))
                .filter(d -> s.equals("ALL") || d.status().equals(s))
                .filter(d -> q.isEmpty() ||
                        (d.fullNameMasked() != null && d.fullNameMasked().toLowerCase().contains(q)) ||
                        (d.city() != null && d.city().toLowerCase().contains(q)))
                .toList();

        return paginate(all, safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public DonorDetailAdminView getDonorDetail(Long id) {
        DonorProfile d = donors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donor profile not found"));

        List<DonorDonationHistoryView> donationHistory = donationRecords.findByDonor_IdOrderByDonatedAtDesc(d.getUser().getId()).stream()
                .map(dr -> new DonorDonationHistoryView(
                        dr.getId(),
                        dr.getRequest() != null && dr.getRequest().getHospital() != null ? dr.getRequest().getHospital().getName() : "LifeLink Blood Center",
                        dr.getRequest() != null && dr.getRequest().getComponent() != null ? dr.getRequest().getComponent().name() : "WHOLE_BLOOD",
                        dr.getUnits(),
                        dr.getDonatedAt() != null ? dr.getDonatedAt().toLocalDate() : null,
                        dr.getVerifiedBy() != null ? "Hospital Staff" : "System"
                ))
                .toList();

        List<DonorResponseHistoryView> responseHistory = donorResponses.findByDonor_IdOrderByIdDesc(d.getUser().getId()).stream()
                .map(resp -> new DonorResponseHistoryView(
                        resp.getId(),
                        resp.getRequest() != null ? resp.getRequest().getId() : null,
                        resp.getRequest() != null && resp.getRequest().getHospital() != null ? resp.getRequest().getHospital().getName() : "Hospital",
                        resp.getRequest() != null ? resp.getRequest().getBloodGroupNeeded() : null,
                        resp.getRequest() != null ? resp.getRequest().getUrgency() : null,
                        resp.getStatus(),
                        resp.getRespondedAt()
                ))
                .toList();

        return new DonorDetailAdminView(
                d.getId(), d.getUser().getId(), d.getFullName(), d.getBloodGroup(), d.getGender(),
                d.getDateOfBirth(), d.getWeightKg(), d.getCity(), null,
                d.getLatitude(), d.getLongitude(), statusOf(d), d.getReliabilityScore(),
                d.getNoShowCount(), d.getTotalDonations(), d.getTotalUnitsDonated(),
                d.getLastDonationDate(), d.isAvailable(), d.isHealthDeclarationOk(),
                d.isLocationConsent(), d.getAlertRadiusKm(), d.getEmergencyContactName(),
                maskPhone(d.getEmergencyContactPhone()), maskPhone(d.getUser().getPhone()),
                maskEmail(d.getUser().getEmail()), d.getUser().isEnabled(), d.getCreatedAt(),
                d.getAdminNotes(), donationHistory, responseHistory
        );
    }

    @Transactional
    public DonorRevealView revealDonor(Long id, Long adminId, String reason, String ipAddress) {
        DonorProfile d = donors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donor profile not found"));
        User adminUser = users.findById(adminId).orElse(null);

        // Audit log the reveal event
        try {
            auditLogs.save(AuditLog.builder()
                    .actor(adminUser)
                    .action("DONOR_CONTACT_REVEALED")
                    .entity("DonorProfile")
                    .entityId(id)
                    .detailsJson("{\"reason\":\"" + reason.replace("\"", "\\\"") + "\",\"donorUserId\":" + d.getUser().getId() + "}")
                    .ipAddress(ipAddress)
                    .build());
        } catch (Exception ignored) {
        }

        return new DonorRevealView(
                d.getId(),
                d.getFullName(),
                d.getUser().getPhone(),
                d.getUser().getEmail(),
                d.getEmergencyContactPhone(),
                LocalDateTime.now(),
                reason,
                adminUser != null ? adminUser.getEmail() : "admin"
        );
    }

    @Transactional
    public DonorDetailAdminView suspendDonor(Long id, Long adminId, String reason) {
        DonorProfile d = donors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donor profile not found"));
        User u = d.getUser();
        u.setEnabled(false);
        users.save(u);
        refreshTokens.deleteByUser_Id(u.getId());
        return getDonorDetail(id);
    }

    @Transactional
    public DonorDetailAdminView reactivateDonor(Long id, Long adminId) {
        DonorProfile d = donors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donor profile not found"));
        User u = d.getUser();
        u.setEnabled(true);
        users.save(u);
        return getDonorDetail(id);
    }

    @Transactional
    public DonorDetailAdminView updateDonorNotes(Long id, Long adminId, String notes) {
        DonorProfile d = donors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donor profile not found"));
        d.setAdminNotes(notes != null ? com.lifelink.util.TextSanitizer.cleanAndLimit(notes, 2000) : null);
        donors.save(d);
        return getDonorDetail(id);
    }

    // ---------------------------------------------------------
    // Requests
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public PageResponse<RequestAdminView> listRequests(String status, String urgency, String bloodGroup, Long hospitalId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        String s = status == null ? "ALL" : status.toUpperCase();
        String u = urgency == null ? "ALL" : urgency.toUpperCase();
        String bg = bloodGroup == null ? "ALL" : bloodGroup.toUpperCase();

        List<RequestAdminView> all = requests.findAllWithHospital().stream()
                .filter(r -> s.equals("ALL") || r.getStatus().name().equals(s))
                .filter(r -> u.equals("ALL") || r.getUrgency().name().equals(u))
                .filter(r -> bg.equals("ALL") || r.getBloodGroupNeeded().name().equals(bg))
                .filter(r -> hospitalId == null || (r.getHospital() != null && r.getHospital().getId().equals(hospitalId)))
                .map(this::viewRequest)
                .toList();

        return paginate(all, safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public RequestDetailAdminView getRequestDetail(Long id) {
        BloodRequest r = requests.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Blood request not found"));

        List<RequestResponseAdminView> responses = donorResponses.findByRequest_IdOrderByIdAsc(id).stream()
                .map(resp -> {
                    String maskedDonorName = "Donor";
                    BloodGroup donorBg = null;
                    if (resp.getDonor() != null) {
                        Optional<DonorProfile> dp = donors.findByUser_Id(resp.getDonor().getId());
                        if (dp.isPresent()) {
                            maskedDonorName = maskName(dp.get().getFullName());
                            donorBg = dp.get().getBloodGroup();
                        }
                    }
                    LocalDateTime reachDeadline = null;
                    if (resp.getRespondedAt() != null) {
                        int minutes = r.getReachWithinMinutes() != null ? r.getReachWithinMinutes() : 180;
                        reachDeadline = resp.getRespondedAt().plusMinutes(minutes);
                        if (r.getExpiresAt() != null && r.getExpiresAt().isBefore(reachDeadline)) {
                            reachDeadline = r.getExpiresAt();
                        }
                    }
                    return new RequestResponseAdminView(
                            resp.getId(),
                            resp.getDonor() != null ? resp.getDonor().getId() : null,
                            maskedDonorName,
                            donorBg,
                            resp.getStatus(),
                            resp.getRespondedAt(),
                            reachDeadline,
                            resp.getStatus() == DonorResponseStatus.CONFIRMED_DONATED ? resp.getRespondedAt() : null
                    );
                })
                .toList();

        return new RequestDetailAdminView(
                r.getId(),
                r.getHospital() != null ? r.getHospital().getId() : null,
                r.getHospital() != null ? r.getHospital().getName() : "Unknown Hospital",
                r.getHospital() != null ? r.getHospital().getCity() : "",
                r.getHospital() != null ? r.getHospital().getPhone() : "",
                r.getPatientNameMasked(),
                r.getBloodGroupNeeded(),
                r.getComponent(),
                r.getUnitsNeeded(),
                r.getUnitsAccepted(),
                r.getUrgency(),
                r.getStatus(),
                r.getReachWithinMinutes(),
                r.getNotes(),
                r.getExpiresAt(),
                r.getCreatedAt(),
                responses
        );
    }

    @Transactional
    public RequestDetailAdminView cancelRequestByAdmin(Long id, Long adminId, String reason) {
        BloodRequest r = requests.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Blood request not found"));

        r.setStatus(RequestStatus.CANCELLED);
        requests.save(r);

        donorResponses.closeAllForRequest(id, LocalDateTime.now());

        try {
            String safeReason = com.lifelink.util.TextSanitizer.cleanAndLimit(reason, 500);
            User adminUser = users.findById(adminId).orElse(null);
            auditLogs.save(AuditLog.builder()
                    .actor(adminUser)
                    .action("REQUEST_CANCELLED_BY_ADMIN")
                    .entity("BloodRequest")
                    .entityId(id)
                    .detailsJson("{\"reason\":\"" + (safeReason != null ? safeReason.replace("\"", "\\\"") : "") + "\"}")
                    .build());
        } catch (Exception ignored) {
        }

        return getRequestDetail(id);
    }

    // ---------------------------------------------------------
    // Stats & System
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public Stats stats() {
        long totalDonors = donors.count();
        long activeDonors = donors.findAllWithUser().stream()
                .filter(d -> d.getUser().isEnabled() && d.isAvailable() && d.isHealthDeclarationOk())
                .count();

        long totalHospitals = hospitals.count();
        long pendingHospitals = hospitals.countByVerifiedFalseAndRejectionReasonIsNull();

        long openReqs = requests.countByStatusIn(List.of(RequestStatus.OPEN, RequestStatus.PARTIALLY_FILLED));
        long filledReqs = requests.countByStatusIn(List.of(RequestStatus.FILLED, RequestStatus.FULFILLED));
        long totalReqs = requests.count();

        double fulfillmentRate = totalReqs > 0
                ? Math.round((double) filledReqs / totalReqs * 1000.0) / 10.0
                : 0.0;

        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        long donations30 = donationRecords.countByDonatedAtAfter(thirtyDaysAgo);

        return new Stats(
                totalDonors, totalHospitals, pendingHospitals, openReqs, filledReqs, totalReqs,
                activeDonors, fulfillmentRate, donations30
        );
    }

    @Transactional(readOnly = true)
    public String exportCsv(String type) {
        String t = type == null ? "hospitals" : type.toLowerCase().trim();
        StringBuilder sb = new StringBuilder();

        switch (t) {
            case "donors" -> {
                sb.append("ID,Masked Name,Blood Group,Gender,City,Status,Reliability Score,Total Donations,Created At\n");
                for (DonorAdminView d : donors.findAllWithUser().stream().map(this::viewDonor).toList()) {
                    sb.append(d.id()).append(",")
                            .append(escapeCsv(d.fullNameMasked())).append(",")
                            .append(d.bloodGroup()).append(",")
                            .append(d.gender()).append(",")
                            .append(escapeCsv(d.city())).append(",")
                            .append(d.status()).append(",")
                            .append(d.reliabilityScore()).append(",")
                            .append(d.totalDonations()).append(",")
                            .append(d.createdAt()).append("\n");
                }
            }
            case "requests" -> {
                sb.append("ID,Hospital Name,City,Blood Group,Component,Units Needed,Units Accepted,Urgency,Status,Created At,Expires At\n");
                for (RequestAdminView r : requests.findAllWithHospital().stream().map(this::viewRequest).toList()) {
                    sb.append(r.id()).append(",")
                            .append(escapeCsv(r.hospitalName())).append(",")
                            .append(escapeCsv(r.hospitalCity())).append(",")
                            .append(r.bloodGroupNeeded()).append(",")
                            .append(r.component()).append(",")
                            .append(r.unitsNeeded()).append(",")
                            .append(r.unitsAccepted()).append(",")
                            .append(r.urgency()).append(",")
                            .append(r.status()).append(",")
                            .append(r.createdAt()).append(",")
                            .append(r.expiresAt()).append("\n");
                }
            }
            default -> { // hospitals
                sb.append("ID,Name,Registration No,City,State,Phone,Status,Verified,Created At\n");
                for (HospitalAdminView h : hospitals.findAllWithUser().stream().map(this::view).toList()) {
                    sb.append(h.id()).append(",")
                            .append(escapeCsv(h.name())).append(",")
                            .append(escapeCsv(h.registrationNo())).append(",")
                            .append(escapeCsv(h.city())).append(",")
                            .append(escapeCsv(h.state())).append(",")
                            .append(escapeCsv(h.phone())).append(",")
                            .append(h.status()).append(",")
                            .append(h.status().equals("VERIFIED")).append(",")
                            .append(h.createdAt()).append("\n");
                }
            }
        }

        return sb.toString();
    }

    private String escapeCsv(String val) {
        return neutralizeCsvCell(val);
    }

    /**
     * Escapes CSV fields and neutralizes formula injection payloads starting with =, +, -, @, tab, or CR.
     */
    public static String neutralizeCsvCell(String val) {
        if (val == null) return "";
        String safe = val;
        if (!val.isEmpty()) {
            String trimmed = val.trim();
            char first = val.charAt(0);
            char firstTrimmed = trimmed.isEmpty() ? first : trimmed.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r'
                    || firstTrimmed == '=' || firstTrimmed == '+' || firstTrimmed == '-' || firstTrimmed == '@') {
                safe = "'" + val;
            }
        }
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    private Hospital find(Long id) {
        return hospitals.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hospital not found"));
    }

    private HospitalAdminView view(Hospital h) {
        return new HospitalAdminView(
                h.getId(), h.getUser().getId(), h.getUser().getEmail(), h.getName(),
                h.getRegistrationNo(), h.getAddress(), h.getCity(), h.getState(), h.getPhone(),
                h.getEmergencyContact(), h.getLatitude(), h.getLongitude(), statusOf(h), h.getRejectionReason(),
                h.getCreatedAt(), h.getAdminNotes(), h.getUser().isEnabled()
        );
    }

    private DonorAdminView viewDonor(DonorProfile d) {
        return new DonorAdminView(
                d.getId(),
                d.getUser().getId(),
                maskName(d.getFullName()),
                d.getBloodGroup(),
                d.getGender(),
                d.getCity(),
                null,
                d.getLatitude(),
                d.getLongitude(),
                statusOf(d),
                d.getReliabilityScore(),
                d.getTotalDonations(),
                d.getTotalUnitsDonated(),
                d.getLastDonationDate(),
                d.getUser().isEnabled(),
                d.getCreatedAt(),
                maskPhone(d.getUser().getPhone()),
                maskEmail(d.getUser().getEmail())
        );
    }

    private RequestAdminView viewRequest(BloodRequest r) {
        return new RequestAdminView(
                r.getId(),
                r.getHospital() != null ? r.getHospital().getId() : null,
                r.getHospital() != null ? r.getHospital().getName() : "Hospital",
                r.getHospital() != null ? r.getHospital().getCity() : "",
                r.getPatientNameMasked(),
                r.getBloodGroupNeeded(),
                r.getComponent(),
                r.getUnitsNeeded(),
                r.getUnitsAccepted(),
                r.getUrgency(),
                r.getStatus(),
                r.getReachWithinMinutes(),
                r.getExpiresAt(),
                r.getCreatedAt()
        );
    }

    private <T> PageResponse<T> paginate(List<T> all, int page, int size) {
        int totalElements = all.size();
        int totalPages = (int) Math.ceil((double) totalElements / size);
        int fromIndex = Math.min(page * size, totalElements);
        int toIndex = Math.min(fromIndex + size, totalElements);

        List<T> content = all.subList(fromIndex, toIndex);
        boolean last = page >= totalPages - 1;

        return new PageResponse<>(content, page, size, totalElements, totalPages, last);
    }
}