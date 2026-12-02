package com.lifelink.controller;

import com.lifelink.dto.HospitalDtos.*;
import com.lifelink.entity.Hospital;
import com.lifelink.entity.HospitalType;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.HospitalRepository;
import com.lifelink.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HospitalControllerTest {

    @Mock
    private HospitalRepository hospitals;

    @Mock
    private com.lifelink.repository.HospitalStaffMemberRepository staffMembers;

    @InjectMocks
    private HospitalController controller;

    private User testUser;
    private Hospital testHospital;
    private AuthUser authUser;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(10L)
                .email("care@hospital.org")
                .role(Role.REQUESTER)
                .build();

        testHospital = Hospital.builder()
                .id(1L)
                .user(testUser)
                .name("City General Hospital")
                .type(HospitalType.GOVERNMENT)
                .registrationNo("REG-12345")
                .address("100 Main Road")
                .city("Hyderabad")
                .latitude(17.3850)
                .longitude(78.4867)
                .phone("+91-40-12345678")
                .verified(true)
                .staffName("Dr. Rao")
                .staffRole("CMO")
                .staffPhone("9876543210")
                .staffEmail("rao@hospital.org")
                .notifyDonorAccepted(true)
                .notifyRequestFilled(true)
                .notifyExpiringSoon(true)
                .defaultUrgency("URGENT")
                .build();

        authUser = new AuthUser(10L, "care@hospital.org", "REQUESTER");
    }

    @Test
    void me_returnsFullProfile() {
        when(hospitals.findFirstByUser_Id(10L)).thenReturn(Optional.of(testHospital));

        HospitalProfileView view = controller.me(authUser);

        assertNotNull(view);
        assertEquals("City General Hospital", view.name());
        assertEquals("Hyderabad", view.city());
        assertEquals("VERIFIED", view.status());
        assertEquals("Dr. Rao", view.staffName());
        assertTrue(view.notifyDonorAccepted());
        assertEquals("URGENT", view.defaultUrgency());
    }

    @Test
    void updateStaff_updatesStaffDetails() {
        when(hospitals.findFirstByUser_Id(10L)).thenReturn(Optional.of(testHospital));
        when(hospitals.save(any(Hospital.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HospitalStaffRequest req = new HospitalStaffRequest(
                "Dr. Anitha Reddy",
                "Blood Bank Director",
                "9988776655",
                "anitha@hospital.org"
        );

        HospitalStaffView staffView = controller.updateStaff(authUser, req);

        assertNotNull(staffView);
        assertEquals("Dr. Anitha Reddy", staffView.staffName());
        assertEquals("Blood Bank Director", staffView.staffRole());
        assertEquals("9988776655", staffView.staffPhone());
        assertEquals("anitha@hospital.org", staffView.staffEmail());
    }

    @Test
    void updateSettings_updatesNotificationSettings() {
        when(hospitals.findFirstByUser_Id(10L)).thenReturn(Optional.of(testHospital));
        when(hospitals.save(any(Hospital.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HospitalSettingsRequest req = new HospitalSettingsRequest(
                false,
                true,
                false,
                "CRITICAL"
        );

        HospitalSettingsView settingsView = controller.updateSettings(authUser, req);

        assertNotNull(settingsView);
        assertFalse(settingsView.notifyDonorAccepted());
        assertTrue(settingsView.notifyRequestFilled());
        assertFalse(settingsView.notifyExpiringSoon());
        assertEquals("CRITICAL", settingsView.defaultUrgency());
    }
}
