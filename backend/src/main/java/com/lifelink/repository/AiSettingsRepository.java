package com.lifelink.repository;

import com.lifelink.entity.AiSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AiSettingsRepository extends JpaRepository<AiSettings, Long> {
    
    @Query("SELECT s FROM AiSettings s ORDER BY s.id LIMIT 1")
    Optional<AiSettings> findSettings();
    
    default AiSettings getSettings() {
        return findSettings().orElseThrow(() -> 
            new IllegalStateException("AI settings not initialized. Run database migration V64."));
    }
}
