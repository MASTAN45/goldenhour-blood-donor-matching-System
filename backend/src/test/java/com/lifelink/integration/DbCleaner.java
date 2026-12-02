package com.lifelink.integration;

import lombok.RequiredArgsConstructor;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import javax.sql.DataSource;
import java.util.List;

@RequiredArgsConstructor
public class DbCleaner {
    private final JdbcTemplate jdbc;
    private final DataSource dataSource;
    private static boolean initialized = false;

    public void clean() {
        // On first call per JVM, ensure clean slate by dropping and recreating
        if (!initialized) {
            String url = null;
            try {
                url = dataSource.getConnection().getMetaData().getURL();
            } catch (Exception e) {
                throw new RuntimeException("Cannot get DB URL", e);
            }
            
            if (!url.contains("lifelink_test")) {
                throw new IllegalStateException("Refusing to clean non-test database: " + url);
            }
            
            Flyway flyway = Flyway.configure()
                    .dataSource(dataSource)
                    .cleanDisabled(false)
                    .load();
            flyway.clean();
            flyway.migrate();
            initialized = true;
        } else {
            // Subsequent calls: fast truncate
            jdbc.execute("SET FOREIGN_KEY_CHECKS = 0");
            List<String> tables = List.of(
                "password_reset_audits", "password_reset_tokens", "email_outbox", "donation_records",
                "donor_responses", "notification_log", "blood_requests",
                "donor_profiles", "hospitals", "refresh_tokens", "users"
            );
            for (String table : tables) {
                jdbc.execute("TRUNCATE TABLE " + table);
            }
            jdbc.execute("SET FOREIGN_KEY_CHECKS = 1");
        }
    }
}