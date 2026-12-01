package com.nido.nido_backend.shared.exception;

public class AccountUnavailableException extends RuntimeException {
    public AccountUnavailableException() {
        super("User account not found or deleted");
    }
}
