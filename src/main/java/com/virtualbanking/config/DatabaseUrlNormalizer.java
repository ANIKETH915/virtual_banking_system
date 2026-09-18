package com.virtualbanking.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

public class DatabaseUrlNormalizer {

    public static class NormalizedDatabaseConfig {
        private final String jdbcUrl;
        private final String username;
        private final String password;

        public NormalizedDatabaseConfig(String jdbcUrl, String username, String password) {
            this.jdbcUrl = jdbcUrl;
            this.username = username;
            this.password = password;
        }

        public String getJdbcUrl() {
            return jdbcUrl;
        }

        public String getUsername() {
            return username;
        }

        public String getPassword() {
            return password;
        }
    }

    public static NormalizedDatabaseConfig normalize(String rawUrl, String providedUsername, String providedPassword) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            return new NormalizedDatabaseConfig(
                    "jdbc:postgresql://localhost:5432/virtualbank",
                    hasText(providedUsername) ? providedUsername.trim() : "postgres",
                    hasText(providedPassword) ? providedPassword : "postgres"
            );
        }

        String trimmedUrl = rawUrl.trim();
        String extractedUser = null;
        String extractedPassword = null;
        String jdbcUrl;

        if (trimmedUrl.startsWith("jdbc:")) {
            String subUrl = trimmedUrl.substring(5);
            if (subUrl.startsWith("postgres://") || subUrl.startsWith("postgresql://")) {
                NormalizedDatabaseConfig parsed = parseUri(subUrl);
                jdbcUrl = parsed.getJdbcUrl();
                extractedUser = parsed.getUsername();
                extractedPassword = parsed.getPassword();
            } else {
                jdbcUrl = trimmedUrl;
            }
        } else if (trimmedUrl.startsWith("postgres://") || trimmedUrl.startsWith("postgresql://")) {
            NormalizedDatabaseConfig parsed = parseUri(trimmedUrl);
            jdbcUrl = parsed.getJdbcUrl();
            extractedUser = parsed.getUsername();
            extractedPassword = parsed.getPassword();
        } else {
            jdbcUrl = "jdbc:postgresql://" + trimmedUrl;
        }

        String finalUsername;
        if (hasText(providedUsername)) {
            finalUsername = providedUsername.trim();
        } else if (hasText(extractedUser)) {
            finalUsername = extractedUser;
        } else {
            finalUsername = "postgres";
        }

        String finalPassword;
        if (hasText(providedPassword)) {
            finalPassword = providedPassword;
        } else if (extractedPassword != null && !extractedPassword.isEmpty()) {
            finalPassword = extractedPassword;
        } else {
            finalPassword = "postgres";
        }

        return new NormalizedDatabaseConfig(jdbcUrl, finalUsername, finalPassword);
    }

    private static NormalizedDatabaseConfig parseUri(String uriString) {
        try {
            String tempUriString = uriString.replaceFirst("^(postgres|postgresql):", "http:");
            URI uri = URI.create(tempUriString);

            String extractedUser = null;
            String extractedPassword = null;

            if (uri.getUserInfo() != null && !uri.getUserInfo().isEmpty()) {
                String userInfo = uri.getUserInfo();
                int colonIdx = userInfo.indexOf(':');
                if (colonIdx != -1) {
                    extractedUser = decode(userInfo.substring(0, colonIdx));
                    extractedPassword = decode(userInfo.substring(colonIdx + 1));
                } else {
                    extractedUser = decode(userInfo);
                }
            }

            String host = uri.getHost();
            int port = uri.getPort();
            String path = uri.getPath();
            if (path == null || path.isEmpty() || path.equals("/")) {
                path = "/virtualbank";
            }
            String query = uri.getQuery();

            StringBuilder sb = new StringBuilder("jdbc:postgresql://");
            sb.append(host != null ? host : "localhost");
            if (port != -1) {
                sb.append(":").append(port);
            }
            sb.append(path);
            if (query != null && !query.isEmpty()) {
                sb.append("?").append(query);
            }

            return new NormalizedDatabaseConfig(sb.toString(), extractedUser, extractedPassword);
        } catch (Exception e) {
            String converted = uriString.replaceFirst("^postgres://", "jdbc:postgresql://")
                    .replaceFirst("^postgresql://", "jdbc:postgresql://");
            return new NormalizedDatabaseConfig(converted, null, null);
        }
    }

    public static String sanitizeUrl(String url) {
        if (url == null) {
            return "N/A";
        }
        String sanitized = url.replaceAll("(?i)password=[^&]*", "password=***");
        sanitized = sanitized.replaceAll("://([^:/@]+):([^@]+)@", "://$1:***@");
        return sanitized;
    }

    private static boolean hasText(String str) {
        return str != null && !str.trim().isEmpty();
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return value;
        }
    }
}