package com.virtualbanking.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class UserProfileResponse {
    private Long id;
    private String username;
    private String phone;
    private String email;
    private String gender;
    private String role;
    private String accountNumber;
    private BigDecimal balance;
    private BigDecimal withdrawalLimit;
    private LocalDateTime createdAt;
    private String status;
    private String freezeSource;

    public UserProfileResponse() {}

    public UserProfileResponse(Long id, String username, String phone, String email, String gender, String role, String accountNumber, BigDecimal balance, BigDecimal withdrawalLimit, LocalDateTime createdAt) {
        this.id = id;
        this.username = username;
        this.phone = phone;
        this.email = email;
        this.gender = gender;
        this.role = role;
        this.accountNumber = accountNumber;
        this.balance = balance;
        this.withdrawalLimit = withdrawalLimit;
        this.createdAt = createdAt;
    }

    public static UserProfileResponseBuilder builder() {
        return new UserProfileResponseBuilder();
    }

    public static class UserProfileResponseBuilder {
        private Long id;
        private String username;
        private String phone;
        private String email;
        private String gender;
        private String role;
        private String accountNumber;
        private BigDecimal balance;
        private BigDecimal withdrawalLimit;
        private LocalDateTime createdAt;
        private String status;
        private String freezeSource;

        public UserProfileResponseBuilder id(Long id) { this.id = id; return this; }
        public UserProfileResponseBuilder username(String username) { this.username = username; return this; }
        public UserProfileResponseBuilder phone(String phone) { this.phone = phone; return this; }
        public UserProfileResponseBuilder email(String email) { this.email = email; return this; }
        public UserProfileResponseBuilder gender(String gender) { this.gender = gender; return this; }
        public UserProfileResponseBuilder role(String role) { this.role = role; return this; }
        public UserProfileResponseBuilder accountNumber(String accountNumber) { this.accountNumber = accountNumber; return this; }
        public UserProfileResponseBuilder balance(BigDecimal balance) { this.balance = balance; return this; }
        public UserProfileResponseBuilder withdrawalLimit(BigDecimal withdrawalLimit) { this.withdrawalLimit = withdrawalLimit; return this; }
        public UserProfileResponseBuilder createdAt(LocalDateTime createdAt) { this.createdAt = createdAt; return this; }
        public UserProfileResponseBuilder status(String status) { this.status = status; return this; }
        public UserProfileResponseBuilder freezeSource(String freezeSource) { this.freezeSource = freezeSource; return this; }

        public UserProfileResponse build() {
            UserProfileResponse response = new UserProfileResponse(id, username, phone, email, gender, role, accountNumber, balance, withdrawalLimit, createdAt);
            response.setStatus(status);
            response.setFreezeSource(freezeSource);
            return response;
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }

    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }

    public BigDecimal getWithdrawalLimit() { return withdrawalLimit; }
    public void setWithdrawalLimit(BigDecimal withdrawalLimit) { this.withdrawalLimit = withdrawalLimit; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getFreezeSource() { return freezeSource; }
    public void setFreezeSource(String freezeSource) { this.freezeSource = freezeSource; }
}
