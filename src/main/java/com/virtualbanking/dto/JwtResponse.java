package com.virtualbanking.dto;

public class JwtResponse {
    private String token;
    private String type = "Bearer";
    private String username;
    private String role;
    private String accountNumber;
    private boolean pinSet;

    public JwtResponse() {}

    public JwtResponse(String token, String type, String username, String role, String accountNumber) {
        this.token = token;
        this.type = type != null ? type : "Bearer";
        this.username = username;
        this.role = role;
        this.accountNumber = accountNumber;
    }

    public JwtResponse(String token, String type, String username, String role, String accountNumber, boolean pinSet) {
        this(token, type, username, role, accountNumber);
        this.pinSet = pinSet;
    }

    public static JwtResponseBuilder builder() {
        return new JwtResponseBuilder();
    }

    public static class JwtResponseBuilder {
        private String token;
        private String type = "Bearer";
        private String username;
        private String role;
        private String accountNumber;
        private boolean pinSet;

        public JwtResponseBuilder token(String token) { this.token = token; return this; }
        public JwtResponseBuilder type(String type) { this.type = type; return this; }
        public JwtResponseBuilder username(String username) { this.username = username; return this; }
        public JwtResponseBuilder role(String role) { this.role = role; return this; }
        public JwtResponseBuilder accountNumber(String accountNumber) { this.accountNumber = accountNumber; return this; }
        public JwtResponseBuilder pinSet(boolean pinSet) { this.pinSet = pinSet; return this; }

        public JwtResponse build() {
            return new JwtResponse(token, type, username, role, accountNumber, pinSet);
        }
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }

    public boolean isPinSet() { return pinSet; }
    public void setPinSet(boolean pinSet) { this.pinSet = pinSet; }
}
