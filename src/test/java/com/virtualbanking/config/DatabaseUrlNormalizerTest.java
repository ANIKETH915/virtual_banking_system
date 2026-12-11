package com.virtualbanking.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class DatabaseUrlNormalizerTest {

    @Test
    @DisplayName("Should preserve standard JDBC PostgreSQL URL unchanged")
    void testStandardJdbcUrlRemainsUnchanged() {
        String inputUrl = "jdbc:postgresql://localhost:5432/virtualbank";
        DatabaseUrlNormalizer.NormalizedDatabaseConfig config =
                DatabaseUrlNormalizer.normalize(inputUrl, "myuser", "mypass");

        assertEquals("jdbc:postgresql://localhost:5432/virtualbank", config.getJdbcUrl());
        assertEquals("myuser", config.getUsername());
        assertEquals("mypass", config.getPassword());
    }

    @Test
    @DisplayName("Should convert postgresql:// scheme to jdbc:postgresql://")
    void testPostgresqlSchemeConversion() {
        String inputUrl = "postgresql://localhost:5432/virtualbank";
        DatabaseUrlNormalizer.NormalizedDatabaseConfig config =
                DatabaseUrlNormalizer.normalize(inputUrl, "postgres", "secret123");

        assertEquals("jdbc:postgresql://localhost:5432/virtualbank", config.getJdbcUrl());
        assertEquals("postgres", config.getUsername());
        assertEquals("secret123", config.getPassword());
    }

    @Test
    @DisplayName("Should convert postgres:// scheme to jdbc:postgresql://")
    void testPostgresSchemeConversion() {
        String inputUrl = "postgres://localhost:5432/virtualbank";
        DatabaseUrlNormalizer.NormalizedDatabaseConfig config =
                DatabaseUrlNormalizer.normalize(inputUrl, null, null);

        assertEquals("jdbc:postgresql://localhost:5432/virtualbank", config.getJdbcUrl());
        assertEquals("postgres", config.getUsername());
        assertEquals("postgres", config.getPassword());
    }

    @Test
    @DisplayName("Should parse Render-style URI with embedded credentials and produce clean JDBC URL")
    void testRenderStyleUrlWithCredentials() {
        String inputUrl = "postgresql://bank_admin:secure_password_99@dpg-render-postgres-host:5432/virtualbank";
        DatabaseUrlNormalizer.NormalizedDatabaseConfig config =
                DatabaseUrlNormalizer.normalize(inputUrl, null, null);

        assertEquals("jdbc:postgresql://dpg-render-postgres-host:5432/virtualbank", config.getJdbcUrl());
        assertEquals("bank_admin", config.getUsername());
        assertEquals("secure_password_99", config.getPassword());
    }

    @Test
    @DisplayName("Should preserve query parameters such as sslmode=require")
    void testRenderStyleUrlWithQueryParams() {
        String inputUrl = "postgresql://test_user:test_pass@dpg-render-postgres-host/virtualbank?sslmode=require";
        DatabaseUrlNormalizer.NormalizedDatabaseConfig config =
                DatabaseUrlNormalizer.normalize(inputUrl, "", "");

        assertEquals("jdbc:postgresql://dpg-render-postgres-host/virtualbank?sslmode=require", config.getJdbcUrl());
        assertEquals("test_user", config.getUsername());
        assertEquals("test_pass", config.getPassword());
    }

    @Test
    @DisplayName("Explicit DB_USERNAME and DB_PASSWORD take precedence if provided")
    void testExplicitCredentialsOverride() {
        String inputUrl = "postgresql://url_user:url_pass@dpg-render-postgres-host:5432/virtualbank";
        DatabaseUrlNormalizer.NormalizedDatabaseConfig config =
                DatabaseUrlNormalizer.normalize(inputUrl, "override_user", "override_pass");

        assertEquals("jdbc:postgresql://dpg-render-postgres-host:5432/virtualbank", config.getJdbcUrl());
        assertEquals("override_user", config.getUsername());
        assertEquals("override_pass", config.getPassword());
    }

    @Test
    @DisplayName("Should handle null or empty URL with local defaults")
    void testNullOrEmptyUrlFallback() {
        DatabaseUrlNormalizer.NormalizedDatabaseConfig config1 =
                DatabaseUrlNormalizer.normalize(null, null, null);
        assertEquals("jdbc:postgresql://localhost:5432/virtualbank", config1.getJdbcUrl());
        assertEquals("postgres", config1.getUsername());
        assertEquals("postgres", config1.getPassword());

        DatabaseUrlNormalizer.NormalizedDatabaseConfig config2 =
                DatabaseUrlNormalizer.normalize("   ", "", "");
        assertEquals("jdbc:postgresql://localhost:5432/virtualbank", config2.getJdbcUrl());
        assertEquals("postgres", config2.getUsername());
        assertEquals("postgres", config2.getPassword());
    }

    @Test
    @DisplayName("Should sanitize URLs with embedded credentials in logs")
    void testSanitizeUrl() {
        String urlWithCreds = "postgresql://my_user:secret_pass@db.render.com:5432/virtualbank";
        String sanitized = DatabaseUrlNormalizer.sanitizeUrl(urlWithCreds);

        assertFalse(sanitized.contains("secret_pass"));
        assertTrue(sanitized.contains("***"));
    }
}