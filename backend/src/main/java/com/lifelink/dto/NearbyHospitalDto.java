package com.lifelink.dto;

public class NearbyHospitalDto {
    public record NearbyHospitalView(
            Long id,
            String name,
            String city,
            String address,
            Double latitude,
            Double longitude,
            boolean open24x7,
            OpenRequestSummary openRequest
    ) {}

    public record OpenRequestSummary(
            String bloodGroup,
            Integer unitsNeeded,
            String urgency
    ) {}
}