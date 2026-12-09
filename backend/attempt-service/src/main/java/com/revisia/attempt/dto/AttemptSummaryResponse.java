package com.revisia.attempt.dto;

import com.revisia.attempt.entity.Attempt;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AttemptSummaryResponse(
        UUID id,
        UUID quizId,
        String quizTitle,
        int totalQuestions,
        int correctAnswers,
        BigDecimal score,
        Instant submittedAt
) {

    public static AttemptSummaryResponse from(Attempt attempt) {
        return new AttemptSummaryResponse(
                attempt.getId(),
                attempt.getQuizId(),
                attempt.getQuizTitle(),
                attempt.getTotalQuestions(),
                attempt.getCorrectAnswers(),
                attempt.getScore(),
                attempt.getSubmittedAt()
        );
    }
}
