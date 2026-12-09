package com.revisia.quiz.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AnswerRequest(
        @NotBlank(message = "Answer text must not be blank")
        @Size(max = 1000, message = "Answer text must be at most 1000 characters")
        String text,

        boolean correct
) {
}
