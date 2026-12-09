package com.revisia.attempt.exception;

import java.util.UUID;

public class QuestionContextNotFoundException extends RuntimeException {

    public QuestionContextNotFoundException(UUID questionId) {
        super("Question " + questionId + " was not found in this attempt");
    }
}
