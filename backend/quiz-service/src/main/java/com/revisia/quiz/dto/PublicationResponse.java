package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Quiz;

import java.util.UUID;

public record PublicationResponse(
        UUID quizId,
        String status,
        int questionCount,
        String publishedAt
) {

    public static PublicationResponse from(Quiz quiz) {
        return new PublicationResponse(
                quiz.getId(),
                quiz.getStatus().name(),
                quiz.getQuestionCount(),
                quiz.getPublishedAt() == null ? null : quiz.getPublishedAt().toString()
        );
    }
}
