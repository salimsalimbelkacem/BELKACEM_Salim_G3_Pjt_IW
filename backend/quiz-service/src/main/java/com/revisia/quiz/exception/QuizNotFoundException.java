package com.revisia.quiz.exception;

import java.util.UUID;

public class QuizNotFoundException extends RuntimeException {

    public QuizNotFoundException(UUID id) {
        super("Quiz " + id + " was not found");
    }
}
