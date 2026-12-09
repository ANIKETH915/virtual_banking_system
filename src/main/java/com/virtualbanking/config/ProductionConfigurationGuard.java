package com.virtualbanking.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;

@Component
public class ProductionConfigurationGuard implements ApplicationRunner {

    private static final String PRODUCTION = "production";
    private static final int MINIMUM_JWT_SECRET_LENGTH = 64;

    private final Environment environment;

    public ProductionConfigurationGuard(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        String deploymentEnvironment = value("APP_ENVIRONMENT", "local");

        if (!PRODUCTION.equalsIgnoreCase(deploymentEnvironment)) {
            return;
        }

        validateDatabaseConfiguration();
        validateJwtConfiguration();
        validateAdminConfiguration();
        validateCorsConfiguration();
    }

    private void validateDatabaseConfiguration() {
        String databaseUrl = required("DB_URL");
        required("DB_USERNAME");
        String databasePassword = required("DB_PASSWORD");

        rejectPlaceholder("DB_PASSWORD", databasePassword);

        if (!databaseUrl.toLowerCase(Locale.ROOT).startsWith("jdbc:postgresql://")) {
            fail("DB_URL must be a PostgreSQL JDBC URL in production.");
        }
    }

    private void validateJwtConfiguration() {
        String jwtSecret = required("JWT_SECRET");
        rejectPlaceholder("JWT_SECRET", jwtSecret);

        if (jwtSecret.length() < MINIMUM_JWT_SECRET_LENGTH) {
            fail("JWT_SECRET must contain at least "
                    + MINIMUM_JWT_SECRET_LENGTH
                    + " characters in production.");
        }
    }

    private void validateAdminConfiguration() {
        String adminPassword = required("APP_ADMIN_PASSWORD");
        rejectPlaceholder("APP_ADMIN_PASSWORD", adminPassword);

        if (adminPassword.length() < 12) {
            fail("APP_ADMIN_PASSWORD must contain at least 12 characters in production.");
        }
    }

    private void validateCorsConfiguration() {
        String allowedOrigins = required("APP_CORS_ALLOWED_ORIGINS");

        Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .forEach(this::validateProductionOrigin);
    }

    private void validateProductionOrigin(String origin) {
        final URI uri;

        try {
            uri = URI.create(origin);
        } catch (IllegalArgumentException exception) {
            fail("APP_CORS_ALLOWED_ORIGINS contains an invalid origin.");
            return;
        }

        String scheme = uri.getScheme();
        String host = uri.getHost();

        if (!"https".equalsIgnoreCase(scheme)) {
            fail("Every production CORS origin must use HTTPS.");
        }

        if (host == null || host.isBlank()) {
            fail("Every production CORS origin must include a valid host.");
        }

        if ("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host)) {
            fail("Localhost is not allowed in production CORS origins.");
        }

        if (uri.getPath() != null && !uri.getPath().isBlank()
                && !"/".equals(uri.getPath())) {
            fail("Production CORS origins must not contain a path.");
        }

        if (uri.getQuery() != null || uri.getFragment() != null) {
            fail("Production CORS origins must not contain a query or fragment.");
        }
    }

    private String required(String name) {
        String value = environment.getProperty(name);

        if (value == null || value.isBlank()) {
            fail(name + " is required when APP_ENVIRONMENT=production.");
        }

        return value.trim();
    }

    private String value(String name, String fallback) {
        String value = environment.getProperty(name);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private void rejectPlaceholder(String name, String value) {
        String normalized = value.toLowerCase(Locale.ROOT);

        if (normalized.contains("change-me")
                || normalized.contains("replace-with")
                || normalized.contains("your-")
                || normalized.contains("example")) {
            fail(name + " still contains a placeholder value.");
        }
    }

    private void fail(String message) {
        throw new IllegalStateException(
                "Unsafe production configuration: " + message
        );
    }
}
