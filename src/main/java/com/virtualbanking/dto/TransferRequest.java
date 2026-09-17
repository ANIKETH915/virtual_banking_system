package com.virtualbanking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

public class TransferRequest {

    @NotBlank(message = "Recipient username or account number is required")
    private String recipient;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "1.00", message = "Minimum transfer amount is 1.00")
    private BigDecimal amount;

    private String description;

    @NotBlank(message = "Enter your 4-digit transaction PIN to authorize this transaction.")
    @Pattern(regexp = "^\\d{4}$", message = "PIN must be exactly 4 digits.")
    private String pin;

    public TransferRequest() {}

    public TransferRequest(String recipient, BigDecimal amount, String description) {
        this.recipient = recipient;
        this.amount = amount;
        this.description = description;
    }

    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }

    public String getPayee() { return recipient; }
    public void setPayee(String payee) {
        if (this.recipient == null || this.recipient.isBlank()) {
            this.recipient = payee;
        }
    }

    public void setAccountNumber(String accountNumber) {
        if (this.recipient == null || this.recipient.isBlank()) {
            this.recipient = accountNumber;
        }
    }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getPin() { return pin; }
    public void setPin(String pin) { this.pin = pin; }

    private String idempotencyKey;
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
