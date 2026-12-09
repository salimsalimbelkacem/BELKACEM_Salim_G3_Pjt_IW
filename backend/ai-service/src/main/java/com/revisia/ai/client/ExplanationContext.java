package com.revisia.ai.client;

import java.util.UUID;

public record ExplanationContext(
        UUID attemptId,
        UUID quizId,
        UUID courseId,
        UUID studentId,
        String quizTitle,
        UUID questionId,
        String prompt,
        String selectedAnswerText,
        String correctAnswerText,
        String explanation,
        boolean correct
) {
}
