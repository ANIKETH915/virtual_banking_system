package com.virtualbanking.dto;

import java.math.BigDecimal;

public class AccountResponse {
    private String accountNumber;
    private String username;
    private BigDecimal balance;
    private BigDecimal withdrawalLimit;
    private String status;
    private String freezeSource;

    public AccountResponse() {}

    public AccountResponse(String accountNumber, String username, BigDecimal balance, BigDecimal withdrawalLimit, String status) {
        this(accountNumber, username, balance, withdrawalLimit, status, null);
    }

    public AccountResponse(String accountNumber, String username, BigDecimal balance, BigDecimal withdrawalLimit, String status, String freezeSource) {
        this.accountNumber = accountNumber;
        this.username = username;
        this.balance = balance;
        this.withdrawalLimit = withdrawalLimit;
        this.status = status;
        this.freezeSource = freezeSource;
    }

    public static AccountResponseBuilder builder() {
        return new AccountResponseBuilder();
    }

    public static class AccountResponseBuilder {
        private String accountNumber;
        private String username;
        private BigDecimal balance;
        private BigDecimal withdrawalLimit;
        private String status;
        private String freezeSource;

        public AccountResponseBuilder accountNumber(String accountNumber) { this.accountNumber = accountNumber; return this; }
        public AccountResponseBuilder username(String username) { this.username = username; return this; }
        public AccountResponseBuilder balance(BigDecimal balance) { this.balance = balance; return this; }
        public AccountResponseBuilder withdrawalLimit(BigDecimal withdrawalLimit) { this.withdrawalLimit = withdrawalLimit; return this; }
        public AccountResponseBuilder status(String status) { this.status = status; return this; }
        public AccountResponseBuilder freezeSource(String freezeSource) { this.freezeSource = freezeSource; return this; }

        public AccountResponse build() {
            return new AccountResponse(accountNumber, username, balance, withdrawalLimit, status, freezeSource);
        }
    }

    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }

    public BigDecimal getWithdrawalLimit() { return withdrawalLimit; }
    public void setWithdrawalLimit(BigDecimal withdrawalLimit) { this.withdrawalLimit = withdrawalLimit; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getFreezeSource() { return freezeSource; }
    public void setFreezeSource(String freezeSource) { this.freezeSource = freezeSource; }
}
