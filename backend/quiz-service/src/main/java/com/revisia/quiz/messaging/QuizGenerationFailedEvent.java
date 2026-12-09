package com.revisia.quiz.messaging;

import java.util.UUID;

public record QuizGenerationFailedEvent(
        UUID jobId,
        UUID quizId,
        String reason
) {
}
