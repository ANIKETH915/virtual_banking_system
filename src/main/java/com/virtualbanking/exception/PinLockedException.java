package com.virtualbanking.exception;

public class PinLockedException extends RuntimeException {

    private final long retryAfterSeconds;

    public PinLockedException(long retryAfterSeconds) {
        super("Too many incorrect attempts. Please wait before trying again.");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
