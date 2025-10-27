package com.example.rms.exception;

/**
 * Exception thrown for tenant-related errors
 */
public class TenantException extends RuntimeException {

    public TenantException(String message) {
        super(message);
    }

    public TenantException(String message, Throwable cause) {
        super(message, cause);
    }
}
