package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Question;

import java.util.List;
import java.util.UUID;

public record AnswerKeyQuestionResponse(
        UUID questionId,
        String prompt,
        String explanation,
        List<AnswerKeyAnswerResponse> answers
) {

    public static AnswerKeyQuestionResponse from(Question question) {
        return new AnswerKeyQuestionResponse(
                question.getId(),
                question.getPrompt(),
                question.getExplanation(),
                question.getAnswers().stream().map(AnswerKeyAnswerResponse::from).toList()
        );
    }
}
