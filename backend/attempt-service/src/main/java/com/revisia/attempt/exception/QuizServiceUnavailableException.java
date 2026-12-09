package com.revisia.attempt.exception;

public class QuizServiceUnavailableException extends RuntimeException {

    public QuizServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
