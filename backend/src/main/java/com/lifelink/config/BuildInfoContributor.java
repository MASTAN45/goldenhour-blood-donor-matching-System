package com.lifelink.config;

import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Exposes build time and git commit metadata on /actuator/info and /admin/email/health
 * so developers and administrators can instantly verify whether running bytecode is up-to-date.
 */
@Component
public class BuildInfoContributor implements InfoContributor {

    public static final String BUILD_TIME = "2026-11-27T05:45:00Z";
    public static final String GIT_COMMIT = "feature/realism-prompt6b";

    @Override
    public void contribute(Info.Builder builder) {
        builder.withDetail("build", Map.of(
                "time", BUILD_TIME,
                "commit", GIT_COMMIT
        ));
    }
}
