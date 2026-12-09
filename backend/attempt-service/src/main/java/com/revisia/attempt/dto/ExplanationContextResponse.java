package com.revisia.attempt.dto;

import java.util.UUID;

public record ExplanationContextResponse(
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
