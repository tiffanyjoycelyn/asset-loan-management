package com.assetloan.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Konfigurasi aplikasi (prefix {@code app.*} di application.yml).
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @NotBlank String timezone,
        @NotNull @Valid Security security,
        @NotNull @Valid Seed seed) {

    public record Security(
            @NotNull @Valid Jwt jwt,
            @NotNull @Valid Cookie cookie,
            @NotNull @Valid Login login) {
    }

    public record Jwt(String secret, @NotBlank String issuer, @NotNull Duration ttl) {
    }

    public record Cookie(@NotBlank String name, boolean secure) {
    }

    public record Login(@Min(1) int maxAttempts, @NotNull Duration lockDuration) {
    }

    public record Seed(String adminPassword, String userPassword) {

        @Override
        public String toString() {
            return "Seed[adminPassword=***, userPassword=***]";
        }
    }
}
