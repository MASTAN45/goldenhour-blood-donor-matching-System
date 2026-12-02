package com.lifelink.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.time.LocalDate;
import java.util.Map;

@ResponseStatus(HttpStatus.CONFLICT)
@Getter
public class DonorInCooldownException extends RuntimeException {
    private final Map<String, Object> details;

    public DonorInCooldownException(LocalDate nextEligibleDate) {
        super("DONOR_IN_COOLDOWN");
        this.details = Map.of("nextEligibleDate", nextEligibleDate);
    }
}
