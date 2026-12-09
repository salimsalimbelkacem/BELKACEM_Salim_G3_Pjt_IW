package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Question;

import java.util.List;
import java.util.UUID;

public record StudentQuestionResponse(
        UUID id,
        String prompt,
        int position,
        List<StudentAnswerResponse> answers
) {

    public static StudentQuestionResponse from(Question question) {
        return new StudentQuestionResponse(
                question.getId(),
                question.getPrompt(),
                question.getPosition(),
                question.getAnswers().stream().map(StudentAnswerResponse::from).toList()
        );
    }
}
