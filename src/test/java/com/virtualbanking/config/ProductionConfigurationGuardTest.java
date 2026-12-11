package com.virtualbanking.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class ProductionConfigurationGuardTest {
    @Test void missingEnvironmentFailsClosedBeforeContextCreation() {
        assertThrows(IllegalStateException.class, () -> ProductionConfigurationGuard.validate(new MockEnvironment()));
    }
    @Test void testProfileRejectsExternalDatasource() {
        MockEnvironment env = new MockEnvironment().withProperty("APP_ENVIRONMENT", "local")
                .withProperty("spring.datasource.url", "jdbc:postgresql://external.invalid/bank");
        env.setActiveProfiles("test");
        assertThrows(IllegalStateException.class, () -> ProductionConfigurationGuard.validate(env));
    }
    @Test void localInMemoryTestProfileIsAllowed() {
        MockEnvironment env = new MockEnvironment().withProperty("APP_ENVIRONMENT", "local")
                .withProperty("spring.datasource.url", "jdbc:h2:mem:demo");
        env.setActiveProfiles("test");
        assertDoesNotThrow(() -> ProductionConfigurationGuard.validate(env));
    }
    @Test void productionRejectsTestProfile() {
        MockEnvironment env = new MockEnvironment().withProperty("APP_ENVIRONMENT", "production")
                .withProperty("spring.datasource.url", "jdbc:h2:mem:demo");
        env.setActiveProfiles("test");
        assertThrows(IllegalStateException.class, () -> ProductionConfigurationGuard.validate(env));
    }
    @Test void productionRejectsSchemaUpdate() {
        MockEnvironment env = new MockEnvironment().withProperty("APP_ENVIRONMENT", "production")
                .withProperty("spring.datasource.url", "jdbc:postgresql://db.invalid/bank?sslmode=verify-full")
                .withProperty("DB_USERNAME", "demo") .withProperty("DB_PASSWORD", "long-local-test-password")
                .withProperty("JWT_SECRET", "x".repeat(64)).withProperty("APP_ADMIN_PASSWORD", "long-local-admin-password")
                .withProperty("spring.datasource.username", "demo").withProperty("spring.datasource.password", "long-local-test-password")
                .withProperty("app.jwt.secret", "x".repeat(64)).withProperty("app.admin.password", "long-local-admin-password")
                .withProperty("spring.jpa.hibernate.ddl-auto", "update");
        assertThrows(IllegalStateException.class, () -> ProductionConfigurationGuard.validate(env));
    }
}
