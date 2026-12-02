package com.lifelink.repository;

import com.lifelink.entity.EmailDailyBudget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface EmailDailyBudgetRepository extends JpaRepository<EmailDailyBudget, LocalDate> {
    default EmailDailyBudget getOrCreateToday(int dailyLimit) {
        LocalDate today = LocalDate.now();
        return findById(today).orElseGet(() -> {
            EmailDailyBudget b = EmailDailyBudget.builder()
                    .budgetDate(today)
                    .dailyLimit(dailyLimit)
                    .build();
            return save(b);
        });
    }
}
