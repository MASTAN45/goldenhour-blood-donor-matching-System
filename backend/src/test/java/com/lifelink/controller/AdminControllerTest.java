package com.lifelink.controller;

import com.lifelink.dto.AdminDtos.*;
import com.lifelink.entity.AuditLog;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.realtime.RealtimePublisher;
import com.lifelink.repository.AuditLogRepository;
import com.lifelink.repository.UserRepository;
import com.lifelink.security.AuthUser;
import com.lifelink.service.AdminService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminControllerTest {

    @Mock
    private AdminService adminService;

    @Mock
    private RealtimePublisher publisher;

    @Mock
    private AuditLogRepository auditLogs;

    @Mock
    private UserRepository users;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private HttpServletRequest servletRequest;

    @InjectMocks
    private AdminController controller;

    private User adminUser;
    private AuthUser authUser;

    @BeforeEach
    void setUp() {
        adminUser = User.builder()
                .id(1L)
                .email("admin@goldenhour.org")
                .passwordHash("encodedOldPassword")
                .role(Role.ADMIN)
                .build();

        authUser = new AuthUser(1L, "admin@goldenhour.org", "ADMIN");
    }

    @Test
    void getAuditLogs_returnsLogsList() {
        AuditLog log = AuditLog.builder()
                .id(100L)
                .actor(adminUser)
                .action("HOSPITAL_VERIFIED")
                .entity("Hospital")
                .entityId(5L)
                .detailsJson("{\"name\":\"Apollo\"}")
                .ipAddress("127.0.0.1")
                .createdAt(LocalDateTime.now())
                .build();

        when(auditLogs.findRecentAuditLogs()).thenReturn(List.of(log));

        List<AuditLogView> views = controller.getAuditLogs();

        assertEquals(1, views.size());
        assertEquals("HOSPITAL_VERIFIED", views.get(0).action());
        assertEquals("admin@goldenhour.org", views.get(0).actorEmail());
    }

    @Test
    void changePassword_successWhenOldPasswordMatches() {
        when(users.findById(1L)).thenReturn(Optional.of(adminUser));
        when(passwordEncoder.matches("oldPass123", "encodedOldPassword")).thenReturn(true);
        when(passwordEncoder.encode("newPass456!")).thenReturn("encodedNewPassword");
        when(servletRequest.getRemoteAddr()).thenReturn("127.0.0.1");

        ChangePasswordRequest req = new ChangePasswordRequest("oldPass123", "newPass456!");
        ResponseEntity<Void> res = controller.changePassword(authUser, req, servletRequest);

        assertEquals(204, res.getStatusCode().value());
        assertEquals("encodedNewPassword", adminUser.getPasswordHash());
        verify(users).save(adminUser);
        verify(auditLogs).save(any(AuditLog.class));
    }

    @Test
    void changePassword_throwsWhenOldPasswordIncorrect() {
        when(users.findById(1L)).thenReturn(Optional.of(adminUser));
        when(passwordEncoder.matches("wrongPass", "encodedOldPassword")).thenReturn(false);

        ChangePasswordRequest req = new ChangePasswordRequest("wrongPass", "newPass456");

        assertThrows(ResponseStatusException.class, () ->
                controller.changePassword(authUser, req, servletRequest));

        verify(users, never()).save(any());
    }
}
