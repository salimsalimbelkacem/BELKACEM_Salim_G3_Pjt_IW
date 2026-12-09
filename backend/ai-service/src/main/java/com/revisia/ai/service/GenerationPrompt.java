package com.revisia.ai.service;

import java.util.UUID;

public record GenerationPrompt(
        UUID jobId,
        UUID quizId,
        UUID courseId,
        String courseTitle,
        String courseText,
        String difficulty,
        int questionCount
) {
}
