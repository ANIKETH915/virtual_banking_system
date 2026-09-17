package com.virtualbanking.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;

@Component
public class DatabaseLogger {

    private static final Logger logger = LoggerFactory.getLogger(DatabaseLogger.class);

    @Autowired
    private DataSource dataSource;

    @Autowired
    private Environment environment;

    @EventListener(ApplicationReadyEvent.class)
    public void logDatabaseDetails() {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            String rawUrl = metaData.getURL();
            String sanitizedUrl = sanitizeUrl(rawUrl);
            String databaseProductName = metaData.getDatabaseProductName();
            String databaseProductVersion = metaData.getDatabaseProductVersion();
            String catalog = connection.getCatalog();
            String activeProfiles = String.join(", ", environment.getActiveProfiles());
            if (activeProfiles.isEmpty()) {
                activeProfiles = "default";
            }

            logger.info("==================================================");
            logger.info("DATABASE CONNECTION INITIALIZED SUCCESSFULLY");
            logger.info("Active Profiles      : {}", activeProfiles);
            logger.info("Database Type        : {}", databaseProductName);
            logger.info("Database Version     : {}", databaseProductVersion);
            logger.info("Database Name        : {}", catalog != null ? catalog : "virtualbank");
            logger.info("Datasource URL       : {}", sanitizedUrl);
            logger.info("Driver Name          : {}", metaData.getDriverName());
            logger.info("==================================================");
        } catch (Exception e) {
            logger.error("FAILED TO LOG DATABASE METADATA", e);
        }
    }

    private String sanitizeUrl(String url) {
        if (url == null) {
            return "N/A";
        }
        // Remove password parameter if present in query string
        return url.replaceAll("(?i)password=[^&]*", "password=***");
    }
}
