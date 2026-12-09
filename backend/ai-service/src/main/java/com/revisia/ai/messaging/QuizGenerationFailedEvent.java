package com.revisia.ai.messaging;

import java.util.UUID;

public record QuizGenerationFailedEvent(
        UUID jobId,
        UUID quizId,
        String reason
) {
}
