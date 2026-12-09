package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Difficulty;
import com.revisia.quiz.entity.GenerationStatus;
import com.revisia.quiz.entity.QuizGenerationJob;

import java.util.UUID;

public record GenerationJobResponse(
        UUID id,
        UUID quizId,
        UUID courseId,
        GenerationStatus status,
        Difficulty difficulty,
        int questionCount,
        String error,
        String createdAt,
        String updatedAt
) {

    public static GenerationJobResponse from(QuizGenerationJob job) {
        return new GenerationJobResponse(
                job.getId(),
                job.getQuizId(),
                job.getCourseId(),
                job.getStatus(),
                job.getDifficulty(),
                job.getQuestionCount(),
                job.getError(),
                job.getCreatedAt().toString(),
                job.getUpdatedAt().toString()
        );
    }
}
