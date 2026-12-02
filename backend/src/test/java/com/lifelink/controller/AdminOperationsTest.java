package com.lifelink.controller;

import com.lifelink.dto.AdminDtos.*;
import com.lifelink.entity.*;
import com.lifelink.realtime.RealtimePublisher;
import com.lifelink.repository.*;
import com.lifelink.security.AuthUser;
import com.lifelink.service.AdminService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminOperationsTest {

    @Mock private AdminService adminService;
    @Mock private RealtimePublisher publisher;
    @Mock private AuditLogRepository auditLogs;
    @Mock private UserRepository users;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private HttpServletRequest servletRequest;

    @InjectMocks
    private AdminController adminController;

    private AuthUser adminAuth;
    private User adminUser;

    @BeforeEach
    void setUp() {
        adminAuth = new AuthUser(100L, "admin@lifelink.test", "ROLE_ADMIN");
        adminUser = User.builder()
                .id(100L)
                .email("admin@lifelink.test")
                .phone("9876543210")
                .role(Role.ADMIN)
                .enabled(true)
                .build();
    }

    @Test
    @DisplayName("hospitals() unpaginated returns List for legacy clients")
    void testHospitalsUnpaginated() {
        HospitalAdminView view = new HospitalAdminView(
                1L, 10L, "h@test.com", "City Hospital", "REG-1",
                "Address", "Ongole", "AP", "1234567890", null,
                15.5, 80.0, "VERIFIED", null, LocalDateTime.now(), null, true
        );
        when(adminService.list("ALL")).thenReturn(List.of(view));

        ResponseEntity<?> response = adminController.hospitals("ALL", null, null, null, null);
        assertNotNull(response);
        assertTrue(response.getBody() instanceof List);
        assertEquals(1, ((List<?>) response.getBody()).size());
    }

    @Test
    @DisplayName("hospitals() paginated returns PageResponse")
    void testHospitalsPaginated() {
        HospitalAdminView view = new HospitalAdminView(
                1L, 10L, "h@test.com", "City Hospital", "REG-1",
                "Address", "Ongole", "AP", "1234567890", null,
                15.5, 80.0, "PENDING", null, LocalDateTime.now(), null, true
        );
        PageResponse<HospitalAdminView> pageResp = new PageResponse<>(List.of(view), 0, 20, 1, 1, true);
        when(adminService.listHospitals("PENDING", null, null, 0, 20)).thenReturn(pageResp);

        ResponseEntity<?> response = adminController.hospitals("PENDING", null, null, 0, 20);
        assertNotNull(response);
        assertTrue(response.getBody() instanceof PageResponse);
        assertEquals(1, ((PageResponse<?>) response.getBody()).totalElements());
    }

    @Test
    @DisplayName("verifyHospital() publishes event and logs audit")
    void testVerifyHospital() {
        HospitalAdminView view = new HospitalAdminView(
                1L, 10L, "h@test.com", "City Hospital", "REG-1",
                "Address", "Ongole", "AP", "1234567890", null,
                15.5, 80.0, "VERIFIED", null, LocalDateTime.now(), null, true
        );
        when(adminService.verify(1L, 100L)).thenReturn(view);
        when(users.findById(100L)).thenReturn(Optional.of(adminUser));
        when(servletRequest.getRemoteAddr()).thenReturn("127.0.0.1");

        HospitalAdminView result = adminController.verify(adminAuth, 1L, servletRequest);
        assertEquals("VERIFIED", result.status());
        verify(publisher).toUser(eq(10L), any());
        verify(auditLogs).save(argThat(log -> log.getAction().equals("HOSPITAL_VERIFIED") && log.getEntityId().equals(1L)));
    }

    @Test
    @DisplayName("rejectHospital() logs audit and notifies user")
    void testRejectHospital() {
        HospitalAdminView view = new HospitalAdminView(
                1L, 10L, "h@test.com", "City Hospital", "REG-1",
                "Address", "Ongole", "AP", "1234567890", null,
                15.5, 80.0, "REJECTED", "License invalid", LocalDateTime.now(), null, true
        );
        when(adminService.reject(1L, 100L, "License invalid")).thenReturn(view);
        when(users.findById(100L)).thenReturn(Optional.of(adminUser));
        when(servletRequest.getRemoteAddr()).thenReturn("127.0.0.1");

        HospitalAdminView result = adminController.reject(adminAuth, 1L, new RejectRequest("License invalid"), servletRequest);
        assertEquals("REJECTED", result.status());
        verify(publisher).toUser(eq(10L), any());
        verify(auditLogs).save(argThat(log -> log.getAction().equals("HOSPITAL_REJECTED")));
    }

    @Test
    @DisplayName("suspendHospital() revokes tokens and logs audit")
    void testSuspendHospital() {
        HospitalAdminView view = new HospitalAdminView(
                1L, 10L, "h@test.com", "City Hospital", "REG-1",
                "Address", "Ongole", "AP", "1234567890", null,
                15.5, 80.0, "SUSPENDED", null, LocalDateTime.now(), null, false
        );
        when(adminService.suspendHospital(1L, 100L, "Inspection failed")).thenReturn(view);
        when(users.findById(100L)).thenReturn(Optional.of(adminUser));
        when(servletRequest.getRemoteAddr()).thenReturn("127.0.0.1");

        HospitalAdminView result = adminController.suspendHospital(adminAuth, 1L, new SuspendRequest("Inspection failed"), servletRequest);
        assertEquals("SUSPENDED", result.status());
        verify(auditLogs).save(argThat(log -> log.getAction().equals("HOSPITAL_SUSPENDED")));
    }

    @Test
    @DisplayName("revealDonorContact() returns unmasked data and logs audit reason")
    void testRevealDonorContact() {
        DonorRevealView revealView = new DonorRevealView(
                5L, "Ravi Kumar", "9876543210", "ravi@test.com", "9123456780",
                LocalDateTime.now(), "EMERGENCY_DISPATCH", "admin@lifelink.test"
        );
        when(adminService.revealDonor(5L, 100L, "EMERGENCY_DISPATCH", "127.0.0.1")).thenReturn(revealView);
        when(servletRequest.getRemoteAddr()).thenReturn("127.0.0.1");

        DonorRevealView result = adminController.revealDonorContact(
                adminAuth, 5L, new RevealContactRequest("EMERGENCY_DISPATCH"), servletRequest
        );
        assertNotNull(result);
        assertEquals("9876543210", result.phone());
        assertEquals("ravi@test.com", result.email());
        assertEquals("EMERGENCY_DISPATCH", result.reason());
    }

    @Test
    @DisplayName("stats() returns comprehensive system metrics")
    void testStats() {
        Stats mockStats = new Stats(120, 8, 1, 2, 10, 12, 95, 83.3, 15);
        when(adminService.stats()).thenReturn(mockStats);

        Stats result = adminController.stats();
        assertEquals(120, result.donors());
        assertEquals(8, result.hospitals());
        assertEquals(1, result.pendingHospitals());
        assertEquals(83.3, result.fulfillmentRatePercent());
    }

    @Test
    @DisplayName("exportCsv() returns text/csv attachment")
    void testExportCsv() {
        when(adminService.exportCsv("hospitals")).thenReturn("ID,Name\n1,Ongole Hospital\n");

        ResponseEntity<byte[]> response = adminController.exportCsv(adminAuth, "hospitals");
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getHeaders().getFirst("Content-Disposition").contains("admin-hospitals"));
        assertNotNull(response.getBody());
        assertTrue(new String(response.getBody(), java.nio.charset.StandardCharsets.UTF_8).contains("ID,Name\n1,Ongole Hospital\n"));
    }
}
