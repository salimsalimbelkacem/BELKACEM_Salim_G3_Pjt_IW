package com.revisia.quiz.exception;

public class InvalidQuizRequestException extends RuntimeException {

    public InvalidQuizRequestException(String message) {
        super(message);
    }
}
