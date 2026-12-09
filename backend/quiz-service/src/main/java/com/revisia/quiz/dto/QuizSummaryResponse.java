package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Difficulty;
import com.revisia.quiz.entity.Quiz;
import com.revisia.quiz.entity.QuizStatus;

import java.util.UUID;

public record QuizSummaryResponse(
        UUID id,
        UUID courseId,
        UUID ownerId,
        String title,
        String description,
        Difficulty difficulty,
        QuizStatus status,
        int questionCount,
        String createdAt,
        String publishedAt
) {

    public static QuizSummaryResponse from(Quiz quiz) {
        return new QuizSummaryResponse(
                quiz.getId(),
                quiz.getCourseId(),
                quiz.getOwnerId(),
                quiz.getTitle(),
                quiz.getDescription(),
                quiz.getDifficulty(),
                quiz.getStatus(),
                quiz.getQuestionCount(),
                quiz.getCreatedAt().toString(),
                quiz.getPublishedAt() == null ? null : quiz.getPublishedAt().toString()
        );
    }
}
