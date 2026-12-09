package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Answer;

import java.util.UUID;

public record AnswerKeyAnswerResponse(
        UUID answerId,
        String text,
        boolean correct,
        int position
) {

    public static AnswerKeyAnswerResponse from(Answer answer) {
        return new AnswerKeyAnswerResponse(
                answer.getId(),
                answer.getText(),
                answer.isCorrect(),
                answer.getPosition()
        );
    }
}
