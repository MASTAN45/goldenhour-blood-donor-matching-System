package com.lifelink;

import com.lifelink.entity.HospitalType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guard Test: Validates that HospitalType enum maintains strict agreement between
 * database schema, registration forms, seed files, and backend entities.
 * Prevents invalid constants (such as 'GENERAL') from breaking builds.
 */
class HospitalTypeIntegrityTest {

    private static final Set<String> ALLOWED_HOSPITAL_TYPES = Set.of(
            "GOVERNMENT",
            "PRIVATE",
            "TRUST",
            "BLOOD_BANK",
            "OTHER"
    );

    @Test
    @DisplayName("HospitalType enum matches exactly the canonical supported hospital types")
    void hospitalTypeEnum_containsOnlyCanonicalValues() {
        Set<String> actualNames = Arrays.stream(HospitalType.values())
                .map(Enum::name)
                .collect(Collectors.toSet());

        assertEquals(ALLOWED_HOSPITAL_TYPES, actualNames,
                "HospitalType enum values must strictly match canonical hospital types");
    }

    @ParameterizedTest
    @ValueSource(strings = {"GOVERNMENT", "PRIVATE", "TRUST", "BLOOD_BANK", "OTHER"})
    @DisplayName("HospitalType.valueOf succeeds for each canonical type")
    void valueOf_succeedsForCanonicalValues(String name) {
        assertDoesNotThrow(() -> HospitalType.valueOf(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"GENERAL", "CLINIC", "PUBLIC", "MILITARY", "UNKNOWN"})
    @DisplayName("HospitalType.valueOf rejects non-canonical types like GENERAL")
    void valueOf_rejectsNonCanonicalValues(String name) {
        assertThrows(IllegalArgumentException.class, () -> HospitalType.valueOf(name));
    }
}
