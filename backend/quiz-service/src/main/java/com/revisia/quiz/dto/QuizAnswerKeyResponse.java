package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Question;
import com.revisia.quiz.entity.Quiz;

import java.util.List;
import java.util.UUID;

public record QuizAnswerKeyResponse(
        UUID quizId,
        UUID courseId,
        UUID ownerId,
        String title,
        int questionCount,
        List<AnswerKeyQuestionResponse> questions
) {

    public static QuizAnswerKeyResponse from(Quiz quiz, List<Question> questions) {
        return new QuizAnswerKeyResponse(
                quiz.getId(),
                quiz.getCourseId(),
                quiz.getOwnerId(),
                quiz.getTitle(),
                quiz.getQuestionCount(),
                questions.stream().map(AnswerKeyQuestionResponse::from).toList()
        );
    }
}
