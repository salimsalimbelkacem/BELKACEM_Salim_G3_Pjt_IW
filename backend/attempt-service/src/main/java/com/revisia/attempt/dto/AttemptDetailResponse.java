package com.revisia.attempt.dto;

import com.revisia.attempt.entity.Attempt;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AttemptDetailResponse(
        UUID id,
        UUID quizId,
        UUID courseId,
        UUID quizOwnerId,
        UUID studentId,
        String quizTitle,
        int totalQuestions,
        int correctAnswers,
        BigDecimal score,
        Instant submittedAt,
        List<AttemptAnswerResponse> answers
) {

    public static AttemptDetailResponse from(Attempt attempt) {
        return new AttemptDetailResponse(
                attempt.getId(),
                attempt.getQuizId(),
                attempt.getCourseId(),
                attempt.getQuizOwnerId(),
                attempt.getStudentId(),
                attempt.getQuizTitle(),
                attempt.getTotalQuestions(),
                attempt.getCorrectAnswers(),
                attempt.getScore(),
                attempt.getSubmittedAt(),
                attempt.getAnswers().stream().map(AttemptAnswerResponse::from).toList()
        );
    }
}
