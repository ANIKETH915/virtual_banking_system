package com.virtualbanking.config;

import org.springframework.context.ApplicationListener;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.core.env.Environment;
import java.net.URI;
import java.util.Arrays;
import java.util.Locale;

/** Validate resolved properties before the application context and datasource exist. */
public final class ProductionConfigurationGuard implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {
    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) { validate(event.getEnvironment()); }

    public static void validate(Environment env) {
        String mode = env.getProperty("APP_ENVIRONMENT", "production").trim().toLowerCase(Locale.ROOT);
        if (!mode.equals("production") && !mode.equals("local")) fail("APP_ENVIRONMENT must be production or local");
        boolean test = Arrays.stream(env.getActiveProfiles()).anyMatch(p -> p.equalsIgnoreCase("test"));
        String url = env.getProperty("spring.datasource.url", "").trim();
        if (test && (!mode.equals("local") || !url.startsWith("jdbc:h2:mem:") || url.toUpperCase(Locale.ROOT).contains("INIT=")))
            fail("The test profile requires local mode and an in-memory H2 datasource without INIT");
        if (!mode.equals("production")) {
            if (!test && !url.matches("(?i)jdbc:postgresql://(localhost|127\\.0\\.0\\.1)(:[0-9]+)?/[^?]+(\\?.*)?"))
                fail("Local mode requires a localhost PostgreSQL datasource or the test profile");
            return;
        }
        String normalizedUrl = url.toLowerCase(Locale.ROOT);
        if (!normalizedUrl.startsWith("jdbc:postgresql://") ||
                !normalizedUrl.matches(".*[?&]sslmode=verify-full(?:&.*)?$") ||
                normalizedUrl.split("sslmode=", -1).length != 2)
            fail("Production datasource must be PostgreSQL with sslmode=verify-full");
        requireSafe(env, "DB_USERNAME", 1);
        requireSafe(env, "DB_PASSWORD", 1);
        requireSafe(env, "JWT_SECRET", 64);
        requireSafe(env, "APP_ADMIN_PASSWORD", 12);
        requireSafe(env, "spring.datasource.username", 1);
        requireSafe(env, "spring.datasource.password", 1);
        requireSafe(env, "app.jwt.secret", 64);
        requireSafe(env, "app.admin.password", 12);
        if (!"validate".equalsIgnoreCase(env.getProperty("spring.jpa.hibernate.ddl-auto", "")))
            fail("Production schema mode must be validate; review schema compatibility before deployment");
        String origins = requireSafe(env, "APP_CORS_ALLOWED_ORIGINS", 1);
        if (!origins.equals(env.getProperty("app.cors.allowed-origins", "").trim()))
            fail("Effective production CORS origins must match APP_CORS_ALLOWED_ORIGINS");
        for (String origin : origins.split(",", -1)) {
            try {
                URI uri = URI.create(origin.trim());
                if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null ||
                        uri.getHost().equalsIgnoreCase("localhost") || uri.getHost().equals("127.0.0.1") ||
                        (uri.getPath() != null && !uri.getPath().isEmpty()) || uri.getQuery() != null || uri.getFragment() != null)
                    fail("Production CORS origins must be exact HTTPS origins");
            } catch (IllegalArgumentException ex) { fail("Invalid production CORS origin"); }
        }
    }
    private static String requireSafe(Environment env, String key, int min) {
        String v = env.getProperty(key, "").trim();
        String n = v.toLowerCase(Locale.ROOT);
        if (v.length() < min || n.contains("change-me") || n.contains("replace-with") || n.contains("your-") || n.contains("example"))
            fail(key + " is missing or insecure");
        return v;
    }
    private static void fail(String reason) { throw new IllegalStateException("Unsafe configuration: " + reason); }
}
