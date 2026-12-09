package com.revisia.attempt.exception;

import java.util.UUID;

public class PublishedQuizNotFoundException extends RuntimeException {

    public PublishedQuizNotFoundException(UUID quizId) {
        super("Published quiz " + quizId + " was not found");
    }
}
