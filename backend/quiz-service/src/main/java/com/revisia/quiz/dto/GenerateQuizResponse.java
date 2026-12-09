package com.revisia.quiz.dto;

import com.revisia.quiz.entity.GenerationStatus;

import java.util.UUID;

public record GenerateQuizResponse(
        UUID jobId,
        UUID quizId,
        GenerationStatus status
) {
}
