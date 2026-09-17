package com.virtualbanking.dto;

public class PinVerifyResponse {

    private boolean verified;

    public PinVerifyResponse() {}

    public PinVerifyResponse(boolean verified) {
        this.verified = verified;
    }

    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }
}
