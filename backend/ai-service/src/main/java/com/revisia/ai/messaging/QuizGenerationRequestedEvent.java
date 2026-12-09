package com.revisia.ai.messaging;

import java.time.Instant;
import java.util.UUID;

public record QuizGenerationRequestedEvent(
        UUID jobId,
        UUID quizId,
        UUID courseId,
        UUID ownerId,
        String difficulty,
        int questionCount,
        Instant requestedAt
) {
}
