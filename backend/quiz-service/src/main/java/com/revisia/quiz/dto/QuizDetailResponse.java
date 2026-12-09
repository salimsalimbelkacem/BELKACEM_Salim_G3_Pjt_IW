package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Difficulty;
import com.revisia.quiz.entity.Question;
import com.revisia.quiz.entity.Quiz;
import com.revisia.quiz.entity.QuizStatus;

import java.util.List;
import java.util.UUID;

public record QuizDetailResponse(
        UUID id,
        UUID courseId,
        UUID ownerId,
        String title,
        String description,
        Difficulty difficulty,
        QuizStatus status,
        int questionCount,
        String createdAt,
        String publishedAt,
        List<QuestionResponse> questions
) {

    public static QuizDetailResponse from(Quiz quiz, List<Question> questions) {
        return new QuizDetailResponse(
                quiz.getId(),
                quiz.getCourseId(),
                quiz.getOwnerId(),
                quiz.getTitle(),
                quiz.getDescription(),
                quiz.getDifficulty(),
                quiz.getStatus(),
                quiz.getQuestionCount(),
                quiz.getCreatedAt().toString(),
                quiz.getPublishedAt() == null ? null : quiz.getPublishedAt().toString(),
                questions.stream().map(QuestionResponse::from).toList()
        );
    }
}
