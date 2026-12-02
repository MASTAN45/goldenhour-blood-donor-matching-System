package com.lifelink.service;

import com.lifelink.entity.BloodGroup;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Blood Compatibility Matrix")
public class CompatibilityServiceTest {

    private final CompatibilityService service = new CompatibilityService();

    @ParameterizedTest(name = "{0} can donate to {1}: {2}")
    @CsvSource({
        "O_NEGATIVE, O_NEGATIVE, true", "O_NEGATIVE, O_POSITIVE, true",
        "O_NEGATIVE, A_NEGATIVE, true", "O_NEGATIVE, A_POSITIVE, true",
        "O_NEGATIVE, B_NEGATIVE, true", "O_NEGATIVE, B_POSITIVE, true",
        "O_NEGATIVE, AB_NEGATIVE, true", "O_NEGATIVE, AB_POSITIVE, true",
        "O_POSITIVE, O_POSITIVE, true", "O_POSITIVE, A_POSITIVE, true",
        "O_POSITIVE, B_POSITIVE, true", "O_POSITIVE, AB_POSITIVE, true",
        "O_POSITIVE, O_NEGATIVE, false", "O_POSITIVE, A_NEGATIVE, false",
        "O_POSITIVE, B_NEGATIVE, false", "O_POSITIVE, AB_NEGATIVE, false",
        "A_NEGATIVE, A_NEGATIVE, true", "A_NEGATIVE, A_POSITIVE, true",
        "A_NEGATIVE, AB_NEGATIVE, true", "A_NEGATIVE, AB_POSITIVE, true",
        "A_NEGATIVE, O_NEGATIVE, false", "A_NEGATIVE, O_POSITIVE, false",
        "A_NEGATIVE, B_NEGATIVE, false", "A_NEGATIVE, B_POSITIVE, false",
        "A_POSITIVE, A_POSITIVE, true", "A_POSITIVE, AB_POSITIVE, true",
        "A_POSITIVE, A_NEGATIVE, false", "A_POSITIVE, O_NEGATIVE, false",
        "B_NEGATIVE, B_NEGATIVE, true", "B_NEGATIVE, B_POSITIVE, true",
        "B_NEGATIVE, AB_NEGATIVE, true", "B_NEGATIVE, AB_POSITIVE, true",
        "B_NEGATIVE, O_NEGATIVE, false", "B_NEGATIVE, A_NEGATIVE, false",
        "B_POSITIVE, B_POSITIVE, true", "B_POSITIVE, AB_POSITIVE, true",
        "B_POSITIVE, B_NEGATIVE, false", "B_POSITIVE, O_POSITIVE, false",
        "AB_NEGATIVE, AB_NEGATIVE, true", "AB_NEGATIVE, AB_POSITIVE, true",
        "AB_NEGATIVE, O_NEGATIVE, false", "AB_NEGATIVE, A_NEGATIVE, false",
        "AB_NEGATIVE, B_NEGATIVE, false", "AB_NEGATIVE, O_POSITIVE, false",
        "AB_NEGATIVE, A_POSITIVE, false", "AB_NEGATIVE, B_POSITIVE, false",
        "AB_POSITIVE, AB_POSITIVE, true", "AB_POSITIVE, O_NEGATIVE, false",
        "AB_POSITIVE, O_POSITIVE, false", "AB_POSITIVE, A_NEGATIVE, false",
        "AB_POSITIVE, A_POSITIVE, false", "AB_POSITIVE, B_NEGATIVE, false",
        "AB_POSITIVE, B_POSITIVE, false", "AB_POSITIVE, AB_NEGATIVE, false"
    })
    public void testAllBloodGroupPairs(BloodGroup donor, BloodGroup recipient, boolean expected) {
        assertThat(service.canDonate(donor, recipient))
                .as("%s → %s should be %s", donor, recipient, expected)
                .isEqualTo(expected);
    }

    @ParameterizedTest(name = "O- universal donor to {0}")
    @CsvSource({"O_NEGATIVE", "O_POSITIVE", "A_NEGATIVE", "A_POSITIVE",
                "B_NEGATIVE", "B_POSITIVE", "AB_NEGATIVE", "AB_POSITIVE"})
    public void oNegativeIsUniversalDonor(BloodGroup recipient) {
        assertThat(service.canDonate(BloodGroup.O_NEGATIVE, recipient)).isTrue();
    }

    @ParameterizedTest(name = "{0} can donate to AB+")
    @CsvSource({"O_NEGATIVE", "O_POSITIVE", "A_NEGATIVE", "A_POSITIVE",
                "B_NEGATIVE", "B_POSITIVE", "AB_NEGATIVE", "AB_POSITIVE"})
    public void abPositiveIsUniversalRecipient(BloodGroup donor) {
        assertThat(service.canDonate(donor, BloodGroup.AB_POSITIVE)).isTrue();
    }
}