package com.revisia.quiz.messaging;

import com.revisia.quiz.entity.Difficulty;

import java.time.Instant;
import java.util.UUID;

public record QuizGenerationRequestedEvent(
        UUID jobId,
        UUID quizId,
        UUID courseId,
        UUID ownerId,
        Difficulty difficulty,
        int questionCount,
        Instant requestedAt
) {
}
