package com.lifelink.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.time.LocalDateTime;
import java.util.Map;

@ResponseStatus(HttpStatus.CONFLICT)
@Getter
public class DonorBusyException extends RuntimeException {
    private final Map<String, Object> details;

    public DonorBusyException(Long requestId, String hospitalName, LocalDateTime acceptedAt) {
        super("DONOR_BUSY");
        this.details = Map.of(
            "requestId", requestId,
            "hospitalName", hospitalName,
            "acceptedAt", acceptedAt
        );
    }
}
