package com.virtualbanking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class PinVerifyRequest {

    @NotBlank(message = "PIN is required")
    @Pattern(regexp = "^\\d{4}$", message = "PIN must be exactly 4 digits")
    private String pin;

    public PinVerifyRequest() {}

    public String getPin() { return pin; }
    public void setPin(String pin) { this.pin = pin; }
}
