package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Question;

import java.util.List;
import java.util.UUID;

public record QuestionResponse(
        UUID id,
        String prompt,
        String explanation,
        int position,
        List<AnswerResponse> answers
) {

    public static QuestionResponse from(Question question) {
        return new QuestionResponse(
                question.getId(),
                question.getPrompt(),
                question.getExplanation(),
                question.getPosition(),
                question.getAnswers().stream().map(AnswerResponse::from).toList()
        );
    }
}
