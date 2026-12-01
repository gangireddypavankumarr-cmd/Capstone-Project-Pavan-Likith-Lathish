package com.anootations.farmerseedadvisory.exception;

import org.springframework.http.HttpStatus;

/**
 * Domain exception for external LLM inference failures (timeouts, unreachable tunnel,
 * upstream HTTP errors, authentication errors, or invalid responses).
 * Never carries API keys or sensitive headers in its message.
 */
public class LlmServiceException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public LlmServiceException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public LlmServiceException(HttpStatus status, String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
