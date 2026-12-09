package com.revisia.attempt.repository;

import java.util.UUID;

public interface FailedQuestionProjection {

    UUID getQuestionId();

    String getPrompt();

    long getFailureCount();
}
