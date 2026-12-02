package com.lifelink;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guard Test: Asserts that all Flyway migrations apply cleanly, validate passes with zero errors,
 * and no migration is left in PENDING, FAILED, or mismatched state.
 */
@SpringBootTest
@ActiveProfiles("test")
class MigrationIntegrityTest {

    @Autowired
    private Flyway flyway;

    @Test
    @DisplayName("Flyway validate succeeds with zero pending or failed migrations")
    void flywayValidate_assertsCleanMigrationState() {
        assertNotNull(flyway, "Flyway bean must be present in Spring test context");

        // Validate applied migrations against classpath
        assertDoesNotThrow(() -> flyway.validate(), "Flyway validate() must pass cleanly against test database");

        MigrationInfo[] migrations = flyway.info().all();
        assertTrue(migrations.length > 0, "Flyway migrations must have been discovered and applied");

        for (MigrationInfo info : migrations) {
            MigrationState state = info.getState();
            assertNotEquals(MigrationState.FAILED, state,
                    "Migration " + info.getScript() + " must not be in FAILED state");
            assertNotEquals(MigrationState.PENDING, state,
                    "Migration " + info.getScript() + " must not be in PENDING state");
        }
    }
}
