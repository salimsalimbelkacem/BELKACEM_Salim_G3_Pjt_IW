package com.revisia.quiz.exception;

import java.util.UUID;

public class GenerationJobNotFoundException extends RuntimeException {

    public GenerationJobNotFoundException(UUID id) {
        super("Quiz generation job " + id + " was not found");
    }
}
