package com.revisia.attempt.service;

import java.util.List;
import java.util.UUID;

public record QuizAnswerKey(
        UUID quizId,
        UUID courseId,
        UUID ownerId,
        String title,
        int questionCount,
        List<QuizAnswerKeyQuestion> questions
) {
}
