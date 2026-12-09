package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Difficulty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record QuizGenerationRequest(
        @NotNull(message = "Difficulty is required")
        Difficulty difficulty,

        @NotNull(message = "Question count is required")
        @Min(value = 5, message = "Question count must be at least 5")
        @Max(value = 20, message = "Question count must be at most 20")
        Integer questionCount
) {
}
