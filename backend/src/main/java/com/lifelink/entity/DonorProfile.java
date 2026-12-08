package com.lifelink.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "donor_profiles")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DonorProfile {
    public static final String CURRENT_PRIVACY_POLICY_VERSION = "2026-11-v1";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Gender gender;

    @Enumerated(EnumType.STRING)
    @Column(name = "blood_group", nullable = false)
    private BloodGroup bloodGroup;

    @Column(name = "weight_kg", nullable = false, columnDefinition = "decimal(5,2)")
    private Double weightKg;

    @Column(name = "last_donation_date")
    private LocalDate lastDonationDate;

    @Builder.Default
    private boolean available = true;

    @Builder.Default
    @Column(name = "health_declaration_ok")
    private boolean healthDeclarationOk = false;

    @Column(columnDefinition = "decimal(10,8)")
    private Double latitude;
    @Column(columnDefinition = "decimal(11,8)")
    private Double longitude;
    
    private String city;

    @Column(name = "location_updated_at")
    private LocalDateTime locationUpdatedAt;

    @Builder.Default
    @Column(name = "alert_radius_km")
    private int alertRadiusKm = 25;
    
    @Builder.Default
    @Column(name = "email_alerts_enabled")
    private boolean emailAlertsEnabled = true;

    @Column(name = "emergency_contact_name")
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone")
    private String emergencyContactPhone;
    
    @Column(name = "quiet_hours_start")
    private LocalTime quietHoursStart;
    
    @Column(name = "quiet_hours_end")
    private LocalTime quietHoursEnd;

    @Builder.Default
    @Column(name = "location_consent")
    private boolean locationConsent = false;

    @Column(name = "privacy_policy_version", length = 32)
    private String privacyPolicyVersion;

    @Column(name = "privacy_consent_at")
    private LocalDateTime privacyConsentAt;

    @Column(name = "health_consent_at")
    private LocalDateTime healthConsentAt;

    @Column(name = "location_consent_at")
    private LocalDateTime locationConsentAt;

    @Builder.Default
    @Column(name = "reliability_score")
    private int reliabilityScore = 100;

    @Builder.Default
    @Column(name = "no_show_count")
    private int noShowCount = 0;

    @Builder.Default
    @Column(name = "total_donations")
    private int totalDonations = 0;

    @Builder.Default
    @Column(name = "total_units_donated")
    private int totalUnitsDonated = 0;

    @Column(name = "admin_notes", columnDefinition = "TEXT")
    private String adminNotes;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;
}
