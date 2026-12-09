package com.revisia.ai.service;

import java.util.UUID;

public record ExplanationPrompt(
        UUID attemptId,
        UUID quizId,
        UUID questionId,
        String quizTitle,
        String prompt,
        String selectedAnswer,
        String correctAnswer,
        String explanation
) {
}
