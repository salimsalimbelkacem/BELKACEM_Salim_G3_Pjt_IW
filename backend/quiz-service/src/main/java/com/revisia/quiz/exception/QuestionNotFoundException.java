package com.revisia.quiz.exception;

import java.util.UUID;

public class QuestionNotFoundException extends RuntimeException {

    public QuestionNotFoundException(UUID id) {
        super("Question " + id + " was not found");
    }
}
