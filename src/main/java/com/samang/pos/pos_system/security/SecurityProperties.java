package com.samang.pos.pos_system.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/**
 * Settings under "pos.security".
 *
 * @param jwtSecret       HMAC key used to sign login tokens; at least 32 characters. Set POS_JWT_SECRET in production.
 * @param tokenLifetime   how long a login lasts
 * @param allowedOrigins  browser origins allowed to call the API from another site (e.g. a separate frontend)
 * @param adminUsername   if set and there are no users yet, an admin with this username is created at startup
 * @param adminPassword   password for that first admin
 */
@ConfigurationProperties(prefix = "pos.security")
public record SecurityProperties(
        String jwtSecret,
        Duration tokenLifetime,
        List<String> allowedOrigins,
        String adminUsername,
        String adminPassword) {

    public SecurityProperties {
        if (jwtSecret == null || jwtSecret.length() < 32) {
            throw new IllegalStateException(
                    "pos.security.jwt-secret (env POS_JWT_SECRET) must be set and at least 32 characters long");
        }
        if (tokenLifetime == null) {
            tokenLifetime = Duration.ofHours(12);
        }
        if (allowedOrigins == null) {
            allowedOrigins = List.of();
        }
    }
}
