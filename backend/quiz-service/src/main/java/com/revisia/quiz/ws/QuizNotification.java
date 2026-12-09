package com.revisia.quiz.ws;

import com.revisia.quiz.entity.GenerationStatus;

import java.time.Instant;
import java.util.UUID;

public record QuizNotification(
        String type,
        UUID jobId,
        UUID quizId,
        GenerationStatus status,
        String message,
        Instant timestamp
) {

    public static QuizNotification generationCompleted(UUID jobId, UUID quizId, String message) {
        return new QuizNotification(
                "QUIZ_GENERATION_COMPLETED",
                jobId,
                quizId,
                GenerationStatus.COMPLETED,
                message,
                Instant.now()
        );
    }

    public static QuizNotification generationFailed(UUID jobId, UUID quizId, String message) {
        return new QuizNotification(
                "QUIZ_GENERATION_FAILED",
                jobId,
                quizId,
                GenerationStatus.FAILED,
                message,
                Instant.now()
        );
    }
}
