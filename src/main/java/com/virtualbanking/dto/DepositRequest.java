package com.virtualbanking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

public class DepositRequest {

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "1.00", message = "Minimum deposit amount is 1.00")
    private BigDecimal amount;

    @NotBlank(message = "Enter your 4-digit transaction PIN to authorize this transaction.")
    @Pattern(regexp = "^\\d{4}$", message = "PIN must be exactly 4 digits.")
    private String pin;

    public DepositRequest() {}

    public DepositRequest(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getPin() { return pin; }
    public void setPin(String pin) { this.pin = pin; }
}
