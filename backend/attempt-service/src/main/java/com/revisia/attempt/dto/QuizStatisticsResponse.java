package com.revisia.attempt.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record QuizStatisticsResponse(
        UUID quizId,
        String quizTitle,
        long attemptCount,
        long studentCount,
        BigDecimal averageScore,
        List<FailedQuestionResponse> mostFailedQuestions
) {
}
