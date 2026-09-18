package com.virtualbanking.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_number", nullable = false, unique = true, length = 20)
    private String accountNumber;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal balance;

    @Column(name = "wlimit", nullable = false, precision = 15, scale = 2)
    private BigDecimal withdrawalLimit;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "freeze_source", length = 20)
    private String freezeSource;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToOne
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @JsonIgnore
    private User user;

    @OneToMany(mappedBy = "account", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonIgnore
    private List<Transaction> transactions = new ArrayList<>();

    public Account() {}

    public Account(Long id, String accountNumber, BigDecimal balance, BigDecimal withdrawalLimit, String status, LocalDateTime createdAt, User user, List<Transaction> transactions) {
        this(id, accountNumber, balance, withdrawalLimit, status, null, createdAt, user, transactions);
    }

    public Account(Long id, String accountNumber, BigDecimal balance, BigDecimal withdrawalLimit, String status, String freezeSource, LocalDateTime createdAt, User user, List<Transaction> transactions) {
        this.id = id;
        this.accountNumber = accountNumber;
        this.balance = balance;
        this.withdrawalLimit = withdrawalLimit;
        this.status = status;
        this.freezeSource = freezeSource;
        this.createdAt = createdAt;
        this.user = user;
        this.transactions = transactions != null ? transactions : new ArrayList<>();
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.balance == null) {
            this.balance = BigDecimal.ZERO;
        }
        if (this.withdrawalLimit == null) {
            this.withdrawalLimit = new BigDecimal("50000.00");
        }
        if (this.status == null) {
            this.status = "ACTIVE";
        }
    }

    public static AccountBuilder builder() {
        return new AccountBuilder();
    }

    public static class AccountBuilder {
        private Long id;
        private String accountNumber;
        private BigDecimal balance;
        private BigDecimal withdrawalLimit;
        private String status;
        private String freezeSource;
        private LocalDateTime createdAt;
        private User user;
        private List<Transaction> transactions = new ArrayList<>();

        public AccountBuilder id(Long id) { this.id = id; return this; }
        public AccountBuilder accountNumber(String accountNumber) { this.accountNumber = accountNumber; return this; }
        public AccountBuilder balance(BigDecimal balance) { this.balance = balance; return this; }
        public AccountBuilder withdrawalLimit(BigDecimal withdrawalLimit) { this.withdrawalLimit = withdrawalLimit; return this; }
        public AccountBuilder status(String status) { this.status = status; return this; }
        public AccountBuilder freezeSource(String freezeSource) { this.freezeSource = freezeSource; return this; }
        public AccountBuilder createdAt(LocalDateTime createdAt) { this.createdAt = createdAt; return this; }
        public AccountBuilder user(User user) { this.user = user; return this; }
        public AccountBuilder transactions(List<Transaction> transactions) { this.transactions = transactions; return this; }

        public Account build() {
            return new Account(id, accountNumber, balance, withdrawalLimit, status, freezeSource, createdAt, user, transactions);
        }
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }

    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }

    public BigDecimal getWithdrawalLimit() { return withdrawalLimit; }
    public void setWithdrawalLimit(BigDecimal withdrawalLimit) { this.withdrawalLimit = withdrawalLimit; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getFreezeSource() { return freezeSource; }
    public void setFreezeSource(String freezeSource) { this.freezeSource = freezeSource; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public List<Transaction> getTransactions() { return transactions; }
    public void setTransactions(List<Transaction> transactions) { this.transactions = transactions; }
}
