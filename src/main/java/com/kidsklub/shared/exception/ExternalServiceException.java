package com.kidsklub.shared.exception;

public class ExternalServiceException extends KidsKlubException {

    private final boolean retryable;

    public ExternalServiceException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public ExternalServiceException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean retryable() {
        return retryable;
    }
}