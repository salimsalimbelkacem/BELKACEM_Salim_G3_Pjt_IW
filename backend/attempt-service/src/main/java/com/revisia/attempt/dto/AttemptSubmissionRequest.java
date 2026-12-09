package com.revisia.attempt.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record AttemptSubmissionRequest(
        @NotNull UUID quizId,
        @NotEmpty @Size(max = 20) List<@Valid AttemptAnswerRequest> answers
) {
}
