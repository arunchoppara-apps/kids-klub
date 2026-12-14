package com.kidsklub.shared.exception;

public class KidsKlubException extends RuntimeException {

    public KidsKlubException(String message) {
        super(message);
    }

    public KidsKlubException(String message, Throwable cause) {
        super(message, cause);
    }
}