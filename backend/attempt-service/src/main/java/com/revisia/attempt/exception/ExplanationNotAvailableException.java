package com.revisia.attempt.exception;

public class ExplanationNotAvailableException extends RuntimeException {

    public ExplanationNotAvailableException() {
        super("An AI explanation is only available for a failed question");
    }
}
