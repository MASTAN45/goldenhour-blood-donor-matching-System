package com.lifelink.service;

import com.lifelink.entity.DonorProfile;
import com.lifelink.entity.DonorResponseStatus;
import com.lifelink.entity.Gender;
import com.lifelink.entity.Urgency;
import com.lifelink.exception.DonorInCooldownException;
import com.lifelink.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DonationLifecycleServiceTest {
    private final DonationLifecycleService service = new DonationLifecycleService();

    @Test
    void stateTransitionNotifiedToAcceptedAllowed() {
        service.validateTransition(DonorResponseStatus.NOTIFIED, DonorResponseStatus.ACCEPTED);
    }

    @Test
    void stateTransitionAcceptedToWithdrawnAllowed() {
        service.validateTransition(DonorResponseStatus.ACCEPTED, DonorResponseStatus.WITHDRAWN);
    }

    @Test
    void stateTransitionAcceptedToConfirmedDonatedAllowed() {
        service.validateTransition(DonorResponseStatus.ACCEPTED, DonorResponseStatus.CONFIRMED_DONATED);
    }

    @Test
    void stateTransitionNotifiedToWithdrawnBlocked() {
        assertThatThrownBy(() -> service.validateTransition(DonorResponseStatus.NOTIFIED, DonorResponseStatus.WITHDRAWN))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("Cannot transition from NOTIFIED to WITHDRAWN");
    }

    @Test
    void stateTransitionDeclinedToAcceptedBlocked() {
        assertThatThrownBy(() -> service.validateTransition(DonorResponseStatus.DECLINED, DonorResponseStatus.ACCEPTED))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    @Test
    void cooldownMale90Days() {
        DonorProfile donor = DonorProfile.builder()
                .gender(Gender.MALE)
                .lastDonationDate(LocalDate.now().minusDays(30))
                .build();
        
        assertThatThrownBy(() -> service.checkDonorEligibility(donor))
                .isInstanceOf(DonorInCooldownException.class);
        
        LocalDate nextEligible = service.calculateNextEligibleDate(donor);
        assertThat(nextEligible).isEqualTo(LocalDate.now().minusDays(30).plusDays(90));
    }

    @Test
    void cooldownFemale120Days() {
        DonorProfile donor = DonorProfile.builder()
                .gender(Gender.FEMALE)
                .lastDonationDate(LocalDate.now().minusDays(30))
                .build();
        
        assertThatThrownBy(() -> service.checkDonorEligibility(donor))
                .isInstanceOf(DonorInCooldownException.class);
        
        LocalDate nextEligible = service.calculateNextEligibleDate(donor);
        assertThat(nextEligible).isEqualTo(LocalDate.now().minusDays(30).plusDays(120));
    }

    @Test
    void cooldownOther120Days() {
        DonorProfile donor = DonorProfile.builder()
                .gender(Gender.OTHER)
                .lastDonationDate(LocalDate.now().minusDays(30))
                .build();
        
        assertThatThrownBy(() -> service.checkDonorEligibility(donor))
                .isInstanceOf(DonorInCooldownException.class);
        
        LocalDate nextEligible = service.calculateNextEligibleDate(donor);
        assertThat(nextEligible).isEqualTo(LocalDate.now().minusDays(30).plusDays(120));
    }

    @Test
    void noCooldownIfNoPriorDonation() {
        DonorProfile donor = DonorProfile.builder()
                .gender(Gender.MALE)
                .lastDonationDate(null)
                .build();
        
        service.checkDonorEligibility(donor);
        assertThat(service.calculateNextEligibleDate(donor)).isNull();
    }

    @Test
    void reliabilityScoreBounds() {
        assertThat(service.applyReliabilityChange(100, 10)).isEqualTo(100);
        assertThat(service.applyReliabilityChange(0, -10)).isEqualTo(0);
        assertThat(service.applyReliabilityChange(50, 2)).isEqualTo(52);
        assertThat(service.applyReliabilityChange(50, -3)).isEqualTo(47);
    }

    @Test
    void defaultReachWindow() {
        assertThat(service.getDefaultReachWindow(Urgency.CRITICAL)).isEqualTo(60);
        assertThat(service.getDefaultReachWindow(Urgency.URGENT)).isEqualTo(180);
        assertThat(service.getDefaultReachWindow(Urgency.ROUTINE)).isNull();
    }
}
