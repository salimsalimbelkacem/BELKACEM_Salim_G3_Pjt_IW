package com.revisia.quiz.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateQuizRequest(
        @NotBlank(message = "Quiz title must not be blank")
        @Size(max = 200, message = "Quiz title must be at most 200 characters")
        String title,

        @Size(max = 2000, message = "Quiz description must be at most 2000 characters")
        String description
) {
}
