package com.lifelink.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "email_daily_budget")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmailDailyBudget {
    @Id
    @Column(name = "budget_date")
    private LocalDate budgetDate;

    @Column(name = "sent_count", nullable = false)
    @Builder.Default
    private int sentCount = 0;

    @Column(name = "daily_limit", nullable = false)
    @Builder.Default
    private int dailyLimit = 250;

    @Column(name = "reserved_count", nullable = false)
    @Builder.Default
    private int reservedCount = 0;

    @Column(name = "last_updated_at")
    @Builder.Default
    private LocalDateTime lastUpdatedAt = LocalDateTime.now();

    public int remaining() {
        return Math.max(0, dailyLimit - sentCount - reservedCount);
    }

    public boolean canSend() {
        return remaining() > 0;
    }

    public void incrementSent() {
        this.sentCount++;
        this.lastUpdatedAt = LocalDateTime.now();
    }
}
