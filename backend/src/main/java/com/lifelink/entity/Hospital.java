package com.lifelink.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "hospitals")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Hospital {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "ENUM('GOVERNMENT', 'PRIVATE', 'TRUST', 'BLOOD_BANK', 'OTHER')")
    private HospitalType type;

    @Column(name = "registration_no", nullable = false, unique = true)
    private String registrationNo;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String address;

    @Column(nullable = false)
    private String city;

    private String state;

    @Column(name = "postal_code", length = 6)
    private String postalCode;

    @Builder.Default
    private String country = "India";

    @Column(nullable = false, columnDefinition = "decimal(10,8)")
    private Double latitude;

    @Column(nullable = false, columnDefinition = "decimal(11,8)")
    private Double longitude;

    @Column(nullable = false)
    private String phone;

    @Column(name = "emergency_contact")
    private String emergencyContact;

    @Builder.Default
    @Column(name = "is_24x7")
    private boolean is24x7 = false;

    @Column(name = "blood_bank_phone")
    private String bloodBankPhone;

    @Builder.Default
    private boolean verified = false;

    @Column(name = "verified_by")
    private Long verifiedBy;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "staff_name")
    private String staffName;

    @Column(name = "staff_role")
    private String staffRole;

    @Column(name = "staff_phone")
    private String staffPhone;

    @Column(name = "staff_email")
    private String staffEmail;

    @Builder.Default
    @Column(name = "notify_donor_accepted")
    private boolean notifyDonorAccepted = true;

    @Builder.Default
    @Column(name = "notify_request_filled")
    private boolean notifyRequestFilled = true;

    @Builder.Default
    @Column(name = "notify_expiring_soon")
    private boolean notifyExpiringSoon = true;

    @Builder.Default
    @Column(name = "default_urgency")
    private String defaultUrgency = "URGENT";

    @Column(name = "quiet_hours_start")
    private java.time.LocalTime quietHoursStart;

    @Column(name = "quiet_hours_end")
    private java.time.LocalTime quietHoursEnd;

    @Column(name = "admin_notes", columnDefinition = "TEXT")
    private String adminNotes;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @Column(name = "name_normalised", insertable = false, updatable = false)
    private String nameNormalised;
}
