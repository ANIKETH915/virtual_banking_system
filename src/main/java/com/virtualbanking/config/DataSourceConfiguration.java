package com.virtualbanking.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;

@Configuration
public class DataSourceConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(DataSourceConfiguration.class);

    @Value("${spring.datasource.url:${DB_URL:${DATABASE_URL:jdbc:postgresql://localhost:5432/virtualbank}}}")
    private String rawUrl;

    @Value("${spring.datasource.username:${DB_USERNAME:}}")
    private String username;

    @Value("${spring.datasource.password:${DB_PASSWORD:}}")
    private String password;

    @Value("${spring.datasource.driver-class-name:org.postgresql.Driver}")
    private String driverClassName;

    @Bean
    @Primary
    public DataSource dataSource() {
        DatabaseUrlNormalizer.NormalizedDatabaseConfig normalized =
                DatabaseUrlNormalizer.normalize(rawUrl, username, password);

        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(normalized.getJdbcUrl());
        hikariConfig.setUsername(normalized.getUsername());
        hikariConfig.setPassword(normalized.getPassword());
        hikariConfig.setDriverClassName(driverClassName);
        hikariConfig.setPoolName("VirtualBankHikariPool");

        logger.info("Initializing DataSource with JDBC URL: {}",
                DatabaseUrlNormalizer.sanitizeUrl(normalized.getJdbcUrl()));

        return new HikariDataSource(hikariConfig);
    }
}