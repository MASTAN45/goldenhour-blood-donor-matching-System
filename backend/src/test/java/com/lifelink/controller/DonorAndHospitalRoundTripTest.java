package com.lifelink.controller;

import com.lifelink.dto.HospitalDtos.*;
import com.lifelink.dto.RequestDtos.*;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.security.AuthUser;
import com.lifelink.service.CompatibilityService;
import com.lifelink.service.GeoService;
import com.lifelink.service.MatchingService;
import com.lifelink.service.RequestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DonorAndHospitalRoundTripTest {

    // Donor Controller Mocks
    @Mock private DonorProfileRepository donorProfiles;
    @Mock private UserRepository users;
    @Mock private DonationRecordRepository donationRecords;
    @Mock private AuditLogRepository auditLogs;
    @Mock private GeoService geo;
    @Mock private CompatibilityService compatibility;
    @Mock private MatchingService matching;
    @Mock private RequestService requestService;

    @InjectMocks
    private DonorController donorController;

    // Hospital Controller Mocks
    @Mock private HospitalRepository hospitals;
    @Mock private HospitalStaffMemberRepository staffMembers;

    @InjectMocks
    private HospitalController hospitalController;

    private AuthUser donorAuth;
    private AuthUser hospitalAuth;
    private User donorUser;
    private DonorProfile donorProfile;
    private Hospital unverifiedHospital;
    private Hospital verifiedHospital;

    @BeforeEach
    void setUp() {
        donorAuth = new AuthUser(10L, "donor@test.org", "ROLE_DONOR");
        hospitalAuth = new AuthUser(20L, "hospital@test.org", "ROLE_REQUESTER");

        donorUser = User.builder()
                .id(10L)
                .email("donor@test.org")
                .phone("+91 9876543210")
                .role(Role.DONOR)
                .build();

        donorProfile = DonorProfile.builder()
                .id(100L)
                .user(donorUser)
                .fullName("Shaik Mastan")
                .dateOfBirth(LocalDate.now().minusYears(25))
                .gender(Gender.MALE)
                .weightKg(68.0)
                .bloodGroup(BloodGroup.O_POSITIVE)
                .available(true)
                .healthDeclarationOk(true)
                .locationConsent(true)
                .latitude(15.5057)
                .longitude(80.0499)
                .alertRadiusKm(25)
                .build();

        unverifiedHospital = Hospital.builder()
                .id(200L)
                .user(User.builder().id(20L).build())
                .name("Ongole General Hospital")
                .type(HospitalType.GOVERNMENT)
                .registrationNo("REG-12345")
                .city("Ongole")
                .address("Collectorate Road")
                .phone("+91 8592112233")
                .latitude(15.5057)
                .longitude(80.0499)
                .verified(false)
                .build();

        verifiedHospital = Hospital.builder()
                .id(201L)
                .user(User.builder().id(20L).build())
                .name("RIMS Hospital Ongole")
                .type(HospitalType.GOVERNMENT)
                .registrationNo("REG-99999")
                .city("Ongole")
                .address("RIMS Road")
                .phone("+91 8592998877")
                .latitude(15.5057)
                .longitude(80.0499)
                .verified(true)
                .build();
    }

    // =========================================================================
    // DONOR PROFILE TESTS
    // =========================================================================

    @Test
    @DisplayName("S1: Partial update with unchanged phone number succeeds without collision error")
    void donorProfile_unchangedPhone_succeeds() {
        when(donorProfiles.findByUser_Id(10L)).thenReturn(Optional.of(donorProfile));
        when(users.findById(10L)).thenReturn(Optional.of(donorUser));
        when(donorProfiles.save(any(DonorProfile.class))).thenReturn(donorProfile);
        when(requestService.getDonorProfileView(10L)).thenReturn(mock(DonorProfileView.class));

        // UpdateDonorProfileRequest takes 10 parameters
        UpdateDonorProfileRequest req = new UpdateDonorProfileRequest(
                "Shaik Mastan Vali",
                "+91 9876543210", // identical to current phone
                null, null, null, null, null, null, null, null
        );

        assertDoesNotThrow(() -> donorController.updateProfile(donorAuth, req));
        verify(donorProfiles).save(argThat(p -> p.getFullName().equals("Shaik Mastan Vali")));
    }

    @Test
    @DisplayName("S1: Updating phone number to one already owned by another user throws conflict")
    void donorProfile_phoneTakenByOtherUser_throwsConflict() {
        when(donorProfiles.findByUser_Id(10L)).thenReturn(Optional.of(donorProfile));
        when(users.findById(10L)).thenReturn(Optional.of(donorUser));

        User otherUser = User.builder().id(999L).phone("+91 9999999999").build();
        when(users.findByPhone("+91 9999999999")).thenReturn(Optional.of(otherUser));

        UpdateDonorProfileRequest req = new UpdateDonorProfileRequest(
                null, "+91 9999999999", null, null, null, null, null, null, null, null
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> donorController.updateProfile(donorAuth, req));
        assertEquals(409, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("already registered"));
    }

    @Test
    @DisplayName("S1: Attempting to change blood group when donor has confirmed donations throws 409 conflict")
    void donorProfile_bloodGroupChangeWithConfirmedDonations_throwsConflict() {
        when(donorProfiles.findByUser_Id(10L)).thenReturn(Optional.of(donorProfile));
        when(users.findById(10L)).thenReturn(Optional.of(donorUser));
        when(donationRecords.countByDonor_Id(10L)).thenReturn(2L);

        UpdateDonorProfileRequest req = new UpdateDonorProfileRequest(
                null, null, null, null, BloodGroup.AB_POSITIVE, null, null, null, null, null
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> donorController.updateProfile(donorAuth, req));
        assertEquals(409, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("locked after first confirmed donation"));
    }

    @Test
    @DisplayName("S1: Future last donation date is rejected with 400 bad request")
    void donorProfile_futureLastDonationDate_throwsBadRequest() {
        when(donorProfiles.findByUser_Id(10L)).thenReturn(Optional.of(donorProfile));
        when(users.findById(10L)).thenReturn(Optional.of(donorUser));

        UpdateDonorProfileRequest req = new UpdateDonorProfileRequest(
                null, null, null, null, null, null, null, null, null,
                LocalDate.now().plusDays(2)
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> donorController.updateProfile(donorAuth, req));
        assertEquals(400, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("cannot be in the future"));
    }

    @Test
    @DisplayName("S1: Emergency contact requires both name and phone if either is provided")
    void donorProfile_emergencyContactIncomplete_throwsBadRequest() {
        when(donorProfiles.findByUser_Id(10L)).thenReturn(Optional.of(donorProfile));
        when(users.findById(10L)).thenReturn(Optional.of(donorUser));

        UpdateDonorProfileRequest req = new UpdateDonorProfileRequest(
                null, null, null, null, null, null,
                "Brother", null, // name provided, phone missing
                null, null
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> donorController.updateProfile(donorAuth, req));
        assertEquals(400, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("Emergency contact name and phone must both be provided"));
    }

    // =========================================================================
    // HOSPITAL PROFILE & STAGE 2 TESTS
    // =========================================================================

    @Test
    @DisplayName("Stage 2: Verified hospital cannot change name, type, or registration number (409)")
    void hospitalProfile_verifiedHospitalLockedFields_throwsConflict() {
        when(hospitals.findFirstByUser_Id(20L)).thenReturn(Optional.of(verifiedHospital));

        // UpdateHospitalProfileRequest takes 15 parameters
        UpdateHospitalProfileRequest req = new UpdateHospitalProfileRequest(
                "Different Name Hospital", null, null, null, null, null, null, null, null, null, null, null, null, null, null
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> hospitalController.updateProfile(hospitalAuth, req));
        assertEquals(409, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("locked once verified"));
    }

    @Test
    @DisplayName("Stage 2: Unverified hospital coordinates outside India bounds are rejected (400)")
    void hospitalProfile_coordinatesOutsideIndia_throwsBadRequest() {
        when(hospitals.findFirstByUser_Id(20L)).thenReturn(Optional.of(unverifiedHospital));

        UpdateHospitalProfileRequest req = new UpdateHospitalProfileRequest(
                null, null, null, null, null, null, null,
                45.0, 10.0, // outside India
                null, null, null, null, null, null
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> hospitalController.updateProfile(hospitalAuth, req));
        assertEquals(400, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("within India"));
    }

    @Test
    @DisplayName("Stage 2: Hospital phone already registered to another hospital throws conflict (409)")
    void hospitalProfile_phoneTakenByAnotherHospital_throwsConflict() {
        when(hospitals.findFirstByUser_Id(20L)).thenReturn(Optional.of(unverifiedHospital));
        when(hospitals.existsByPhoneAndIdNot("+91 9999999999", 200L)).thenReturn(true);

        UpdateHospitalProfileRequest req = new UpdateHospitalProfileRequest(
                null, null, null, null, null, null, null, null, null,
                "+91 9999999999", null, null, null, null, null
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> hospitalController.updateProfile(hospitalAuth, req));
        assertEquals(409, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("already registered to another hospital"));
    }

    @Test
    @DisplayName("Stage 2: Hospital staff limit of 20 members is enforced (400)")
    void hospitalStaff_maxLimit20_throwsBadRequest() {
        when(hospitals.findFirstByUser_Id(20L)).thenReturn(Optional.of(unverifiedHospital));
        when(staffMembers.countByHospital_Id(200L)).thenReturn(20L);

        CreateStaffMemberRequest req = new CreateStaffMemberRequest(
                "Dr. New Coordinator", "In-Charge", "+91 9876543211", "drnew@hospital.org"
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> hospitalController.addStaffMember(hospitalAuth, req));
        assertEquals(400, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("at most 20 staff members"));
    }

    @Test
    @DisplayName("Stage 2: Hospital settings with quiet hours round-trip succeeds")
    void hospitalSettings_quietHours_roundTripSucceeds() {
        when(hospitals.findFirstByUser_Id(20L)).thenReturn(Optional.of(unverifiedHospital));
        when(hospitals.save(any(Hospital.class))).thenAnswer(i -> i.getArgument(0));

        LocalTime start = LocalTime.of(22, 0);
        LocalTime end = LocalTime.of(6, 0);

        HospitalSettingsRequest req = new HospitalSettingsRequest(
                true, true, false, "URGENT", start, end
        );

        HospitalSettingsView view = hospitalController.updateSettings(hospitalAuth, req);
        assertEquals(start, view.quietHoursStart());
        assertEquals(end, view.quietHoursEnd());
        assertEquals("URGENT", view.defaultUrgency());
        assertFalse(view.notifyExpiringSoon());
    }

    @Test
    @DisplayName("Stage 2: Hospital staff member CRUD operations succeed")
    void hospitalStaff_crudOperations_succeed() {
        when(hospitals.findFirstByUser_Id(20L)).thenReturn(Optional.of(unverifiedHospital));
        when(staffMembers.countByHospital_Id(200L)).thenReturn(2L);

        HospitalStaffMember member = HospitalStaffMember.builder()
                .id(1L)
                .hospital(unverifiedHospital)
                .name("Dr. Rao")
                .role("CMO")
                .phone("+91 9876543210")
                .email("rao@hospital.org")
                .build();

        when(staffMembers.save(any(HospitalStaffMember.class))).thenReturn(member);

        CreateStaffMemberRequest createReq = new CreateStaffMemberRequest(
                "Dr. Rao", "CMO", "+91 9876543210", "rao@hospital.org"
        );
        HospitalStaffMemberView created = hospitalController.addStaffMember(hospitalAuth, createReq);
        assertEquals("Dr. Rao", created.name());
        assertEquals("CMO", created.role());

        when(staffMembers.findByIdAndHospital_Id(1L, 200L)).thenReturn(Optional.of(member));

        UpdateStaffMemberRequest updateReq = new UpdateStaffMemberRequest(
                "Dr. Rao Senior", null, null, null
        );
        HospitalStaffMemberView updated = hospitalController.updateStaffMember(hospitalAuth, 1L, updateReq);
        assertEquals("Dr. Rao Senior", updated.name());

        assertDoesNotThrow(() -> hospitalController.deleteStaffMember(hospitalAuth, 1L));
        verify(staffMembers).delete(member);
    }
}
