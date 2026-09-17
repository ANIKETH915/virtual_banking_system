package com.virtualbanking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class CardPaymentRequest {

    @NotNull(message = "Payment amount is required")
    @DecimalMin(value = "1.00", message = "Minimum payment amount is 1.00")
    private BigDecimal amount;

    private String merchant;
    private String description;
    private String pin;

    public CardPaymentRequest() {}

    public CardPaymentRequest(BigDecimal amount) {
        this.amount = amount;
    }

    public CardPaymentRequest(BigDecimal amount, String merchant) {
        this.amount = amount;
        this.merchant = merchant;
    }

    public CardPaymentRequest(BigDecimal amount, String merchant, String pin) {
        this.amount = amount;
        this.merchant = merchant;
        this.pin = pin;
    }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getMerchant() { return merchant; }
    public void setMerchant(String merchant) { this.merchant = merchant; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getPin() { return pin; }
    public void setPin(String pin) { this.pin = pin; }
}
