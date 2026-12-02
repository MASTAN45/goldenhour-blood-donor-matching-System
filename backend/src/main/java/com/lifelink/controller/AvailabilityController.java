package com.lifelink.controller;

import com.lifelink.repository.HospitalRepository;
import com.lifelink.service.RegistrationRules;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Live "is it already registered?" checks for the sign-up forms. Rate-limited per client address. */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AvailabilityController {
    private final RegistrationRules rules;
    private final HospitalRepository hospitals;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    @GetMapping("/availability")
    public Map<String, Boolean> availability(HttpServletRequest req,
                                             @RequestParam(required = false) String email,
                                             @RequestParam(required = false) String phone,
                                             @RequestParam(required = false) String registrationNo,
                                             @RequestParam(required = false) String hospitalName,
                                             @RequestParam(required = false) String city) {
        if (!allow(req.getRemoteAddr())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many checks, please slow down");
        }
        Map<String, Boolean> out = new LinkedHashMap<>();
        if (notBlank(email)) out.put("emailTaken", rules.emailTaken(email));
        if (notBlank(phone)) out.put("phoneTaken", rules.phoneTaken(phone));
        if (notBlank(registrationNo)) out.put("registrationNoTaken", hospitals.existsByRegistrationNo(registrationNo.trim()));
        if (notBlank(hospitalName) && notBlank(city)) out.put("hospitalNameTaken", rules.hospitalNameTaken(hospitalName, city));
        return out;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private boolean allow(String client) {
        if (hits.size() > 10000) hits.clear();
        long now = System.currentTimeMillis();
        Deque<Long> q = hits.computeIfAbsent(client, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > 60_000) q.pollFirst();
            if (q.size() >= 40) return false;
            q.addLast(now);
            return true;
        }
    }
}