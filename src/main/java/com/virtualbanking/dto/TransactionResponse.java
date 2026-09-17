package com.virtualbanking.dto;

import com.virtualbanking.entity.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TransactionResponse {
    private Long id;
    private String transactionRef;
    private String username;
    private String description;
    private BigDecimal amount;
    private BigDecimal balance;
    private TransactionType type;
    private LocalDateTime createdAt;

    public TransactionResponse() {}

    public TransactionResponse(Long id, String transactionRef, String username, String description, BigDecimal amount, BigDecimal balance, TransactionType type, LocalDateTime createdAt) {
        this.id = id;
        this.transactionRef = transactionRef;
        this.username = username;
        this.description = description;
        this.amount = amount;
        this.balance = balance;
        this.type = type;
        this.createdAt = createdAt;
    }

    public static TransactionResponseBuilder builder() {
        return new TransactionResponseBuilder();
    }

    public static class TransactionResponseBuilder {
        private Long id;
        private String transactionRef;
        private String username;
        private String description;
        private BigDecimal amount;
        private BigDecimal balance;
        private TransactionType type;
        private LocalDateTime createdAt;

        public TransactionResponseBuilder id(Long id) { this.id = id; return this; }
        public TransactionResponseBuilder transactionRef(String transactionRef) { this.transactionRef = transactionRef; return this; }
        public TransactionResponseBuilder username(String username) { this.username = username; return this; }
        public TransactionResponseBuilder description(String description) { this.description = description; return this; }
        public TransactionResponseBuilder amount(BigDecimal amount) { this.amount = amount; return this; }
        public TransactionResponseBuilder balance(BigDecimal balance) { this.balance = balance; return this; }
        public TransactionResponseBuilder type(TransactionType type) { this.type = type; return this; }
        public TransactionResponseBuilder createdAt(LocalDateTime createdAt) { this.createdAt = createdAt; return this; }

        public TransactionResponse build() {
            return new TransactionResponse(id, transactionRef, username, description, amount, balance, type, createdAt);
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTransactionRef() { return transactionRef; }
    public void setTransactionRef(String transactionRef) { this.transactionRef = transactionRef; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }

    public TransactionType getType() { return type; }
    public void setType(TransactionType type) { this.type = type; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
