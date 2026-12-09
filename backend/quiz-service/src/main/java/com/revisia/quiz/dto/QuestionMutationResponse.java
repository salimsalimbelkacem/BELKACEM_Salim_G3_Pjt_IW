package com.revisia.quiz.dto;

import java.util.UUID;

public record QuestionMutationResponse(
        UUID questionId,
        UUID quizId,
        int questionCount
) {
}
