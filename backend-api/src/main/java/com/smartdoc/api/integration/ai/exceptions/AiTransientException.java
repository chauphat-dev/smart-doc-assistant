package com.smartdoc.api.integration.ai.exceptions;

/**
 * The AI service is temporarily unavailable (HTTP 5xx, timeout, connection refused), so a retry may succeed.
 */
public class AiTransientException extends RuntimeException {
    public AiTransientException(String message) {
        super(message);
    }

    public AiTransientException(String message, Throwable cause) {
        super(message, cause);
    }
}
