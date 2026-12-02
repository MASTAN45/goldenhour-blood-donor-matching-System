package com.lifelink.controller;

import com.lifelink.service.GeoService;
import com.lifelink.service.GeocodingService;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/geo")
@RequiredArgsConstructor
@Validated
public class GeoController {
    private final GeocodingService geocoding;
    private final GeoService geo;

    @GetMapping("/search")
    public List<GeocodingService.Place> search(@RequestParam @Size(max = 100) String q) {
        return geocoding.search(q);
    }

    @GetMapping("/reverse")
    public GeocodingService.Place reverse(@RequestParam double lat, @RequestParam double lon) {
        if (!geo.isValidIndiaCoordinate(lat, lon)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates must be within India (lat 5-40, lon 65-100)");
        }
        return geocoding.reverse(lat, lon);
    }
}