package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Difficulty;
import com.revisia.quiz.entity.Question;
import com.revisia.quiz.entity.Quiz;

import java.util.List;
import java.util.UUID;

public record StudentQuizResponse(
        UUID id,
        UUID courseId,
        String title,
        String description,
        Difficulty difficulty,
        int questionCount,
        List<StudentQuestionResponse> questions
) {

    public static StudentQuizResponse from(Quiz quiz, List<Question> questions) {
        return new StudentQuizResponse(
                quiz.getId(),
                quiz.getCourseId(),
                quiz.getTitle(),
                quiz.getDescription(),
                quiz.getDifficulty(),
                quiz.getQuestionCount(),
                questions.stream().map(StudentQuestionResponse::from).toList()
        );
    }
}
