package com.revisia.quiz.messaging;

import java.util.List;
import java.util.UUID;

public record QuizGenerationCompletedEvent(
        UUID jobId,
        UUID quizId,
        List<GeneratedQuestionPayload> questions
) {
}
