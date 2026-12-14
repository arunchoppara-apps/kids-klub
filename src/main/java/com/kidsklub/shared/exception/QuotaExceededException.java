package com.kidsklub.shared.exception;

import java.time.Instant;

public class QuotaExceededException extends KidsKlubException {

    private final Instant retryAfter;

    public QuotaExceededException(String message, Instant retryAfter) {
        super(message);
        this.retryAfter = retryAfter;
    }

    public Instant retryAfter() {
        return retryAfter;
    }
}