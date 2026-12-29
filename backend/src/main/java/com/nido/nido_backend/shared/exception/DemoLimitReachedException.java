package com.nido.nido_backend.shared.exception;

public class DemoLimitReachedException extends RuntimeException {
    public DemoLimitReachedException(String message) {
        super(message);
    }
}
