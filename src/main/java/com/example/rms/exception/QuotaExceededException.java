package com.example.rms.exception;

/**
 * Exception thrown when a quota limit is exceeded
 */
public class QuotaExceededException extends RuntimeException {

    public QuotaExceededException(String message) {
        super(message);
    }

    public QuotaExceededException(String resourceType, int current, int maximum) {
        super(String.format("%s quota exceeded: current=%d, maximum=%d", resourceType, current, maximum));
    }

    public QuotaExceededException(String message, Throwable cause) {
        super(message, cause);
    }
}
