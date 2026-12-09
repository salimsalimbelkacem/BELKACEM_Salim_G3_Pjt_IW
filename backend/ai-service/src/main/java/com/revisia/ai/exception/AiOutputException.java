package com.revisia.ai.exception;

public class AiOutputException extends RuntimeException {

    public AiOutputException(String message) {
        super(message);
    }

    public AiOutputException(String message, Throwable cause) {
        super(message, cause);
    }
}
