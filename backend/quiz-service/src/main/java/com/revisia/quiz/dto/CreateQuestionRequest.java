package com.revisia.quiz.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateQuestionRequest(
        @NotBlank(message = "Question prompt must not be blank")
        @Size(max = 2000, message = "Question prompt must be at most 2000 characters")
        String prompt,

        @Size(max = 4000, message = "Explanation must be at most 4000 characters")
        String explanation,

        @NotNull(message = "Answers are required")
        @Size(min = 2, max = 6, message = "A question must have between 2 and 6 answers")
        @Valid
        List<AnswerRequest> answers
) {
}
