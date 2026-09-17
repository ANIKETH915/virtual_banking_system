package com.virtualbanking.dto;

public class PinStatusResponse {

    private boolean pinSet;
    private boolean locked;
    private long retryAfterSeconds;

    public PinStatusResponse() {}

    public PinStatusResponse(boolean pinSet, boolean locked, long retryAfterSeconds) {
        this.pinSet = pinSet;
        this.locked = locked;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public boolean isPinSet() { return pinSet; }
    public void setPinSet(boolean pinSet) { this.pinSet = pinSet; }

    public boolean isLocked() { return locked; }
    public void setLocked(boolean locked) { this.locked = locked; }

    public long getRetryAfterSeconds() { return retryAfterSeconds; }
    public void setRetryAfterSeconds(long retryAfterSeconds) { this.retryAfterSeconds = retryAfterSeconds; }
}
