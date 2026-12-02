package com.lifelink.integration;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class TestData {

    /**
     * Eligible donor: available=true, healthDeclarationOk=true, age 18-65, weight>=50kg,
     * no recent donation, will set location near hospital (15.5057, 80.0499)
     */
    public Map<String, Object> eligibleDonor(String email, String phone, String bloodGroup) {
        Map<String, Object> req = new HashMap<>();
        req.put("email", email);
        req.put("phone", phone);
        req.put("password", "StrongPass123!");
        req.put("fullName", "Test Donor Alpha");
        req.put("dateOfBirth", LocalDate.now().minusYears(25).toString());
        req.put("gender", "MALE");
        req.put("bloodGroup", bloodGroup);
        req.put("weightKg", 60.0);
        req.put("healthDeclarationOk", true);
        req.put("lastDonationDate", null);
        return req;
    }

    public Map<String, Object> donorRequest(String email, String phone) {
        return eligibleDonor(email, phone, "O_NEGATIVE");
    }

    public Map<String, Object> hospitalRequest(String email, String phone) {
        Map<String, Object> req = new HashMap<>();
        req.put("email", email);
        req.put("phone", phone);
        req.put("password", "HospitalPass123!");
        req.put("name", "Test Hospital " + System.currentTimeMillis() + (int)(Math.random() * 10000));
        req.put("registrationNo", "REG" + System.currentTimeMillis() + (int)(Math.random() * 10000));
        req.put("address", "Test Address");
        req.put("city", "Ongole");
        req.put("state", "Andhra Pradesh");
        req.put("postalCode", "523001");
        req.put("emergencyContact", "Dr. Test");
        req.put("latitude", 15.5057);
        req.put("longitude", 80.0499);
        return req;
    }

    public Map<String, Object> hospitalRegistration(String email, String phone, String name) {
        Map<String, Object> req = hospitalRequest(email, phone);
        if (name != null) req.put("name", name);
        return req;
    }

    public String uniqueEmail() {
        return "test" + System.currentTimeMillis() + (int)(Math.random() * 1000) + "@gmail.com";
    }

    public String uniquePhone() {
        return "9" + String.format("%09d", (int)(Math.random() * 1000000000));
    }
}