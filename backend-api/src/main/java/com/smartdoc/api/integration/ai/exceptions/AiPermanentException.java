package com.smartdoc.api.integration.ai.exceptions;

/**
 * The AI service cannot process this file (HTTP 422), so retrying will not help.
 */
public class AiPermanentException extends RuntimeException {
    public AiPermanentException(String message) {
        super(message);
    }

    public AiPermanentException(String message, Throwable cause) {
        super(message, cause);
    }
}
