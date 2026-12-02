package com.lifelink.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CsvImportServiceTest {

    @Mock private CsvImportJobRepository jobRepo;
    @Mock private UserRepository users;
    @Mock private HospitalRepository hospitals;
    @Mock private DonorProfileRepository donors;
    @Mock private PasswordEncoder passwordEncoder;
    @Spy private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private CsvImportService csvImportService;

    private User adminUser;

    @BeforeEach
    void setUp() {
        adminUser = User.builder()
                .id(100L)
                .email("admin@lifelink.test")
                .role(Role.ADMIN)
                .enabled(true)
                .build();
    }

    @Test
    @DisplayName("generateTemplate returns CSV headers for hospitals and donors")
    void testGenerateTemplate() {
        String hospitalTemplate = csvImportService.generateTemplate("hospitals");
        assertTrue(hospitalTemplate.contains("name,type,registrationNo,email,phone"));

        String donorTemplate = csvImportService.generateTemplate("donors");
        assertTrue(donorTemplate.contains("fullName,email,phone,bloodGroup,gender,dateOfBirth,weightKg,city"));
    }

    @Test
    @DisplayName("preview validates donor CSV rows correctly")
    void testPreviewDonors() {
        when(users.findById(100L)).thenReturn(Optional.of(adminUser));
        when(jobRepo.save(any(CsvImportJob.class))).thenAnswer(inv -> {
            CsvImportJob j = inv.getArgument(0);
            j.setId(1L);
            return j;
        });

        String csv = """
                fullName,email,phone,bloodGroup,gender,dateOfBirth,weightKg,city
                Ravi Kumar,ravi@gmail.com,9876543210,O+,MALE,1995-05-15,68,Ongole
                Short Phone,bad@gmail.com,123,A+,MALE,1995-05-15,68,Ongole
                """;

        Map<String, Object> preview = csvImportService.preview(csv, "donors", "donors.csv", 100L);

        assertNotNull(preview);
        assertEquals(2, preview.get("totalRows"));
        assertEquals(1, preview.get("validRows"));
        assertEquals(1, preview.get("errorRows"));
    }

    @Test
    @DisplayName("preview validates hospital CSV rows correctly")
    void testPreviewHospitals() {
        when(users.findById(100L)).thenReturn(Optional.of(adminUser));
        when(jobRepo.save(any(CsvImportJob.class))).thenAnswer(inv -> {
            CsvImportJob j = inv.getArgument(0);
            j.setId(2L);
            return j;
        });

        String csv = """
                name,type,registrationNo,email,phone,address,city,state,postalCode,latitude,longitude,is24x7,bloodBankPhone,emergencyContact
                "Care Hospital",GENERAL,REG-999,care@hospital.com,9876543210,"Station Road",Ongole,"Andhra Pradesh",523001,15.5057,80.0499,true,9876543211,9876543212
                """;

        Map<String, Object> preview = csvImportService.preview(csv, "hospitals", "hospitals.csv", 100L);

        assertNotNull(preview);
        assertEquals(1, preview.get("totalRows"));
        assertEquals(1, preview.get("validRows"));
        assertEquals(0, preview.get("errorRows"));
    }

    @Test
    @DisplayName("preview rejects empty file or non-CSV target")
    void testPreviewInvalidInputs() {
        assertThrows(ResponseStatusException.class, () ->
                csvImportService.preview("", "donors", "empty.csv", 100L));

        assertThrows(ResponseStatusException.class, () ->
                csvImportService.preview("a,b\n1,2", "unknown", "file.csv", 100L));
    }
}
