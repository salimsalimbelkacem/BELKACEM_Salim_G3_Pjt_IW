package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Answer;

import java.util.UUID;

public record AnswerResponse(
        UUID id,
        String text,
        boolean correct,
        int position
) {

    public static AnswerResponse from(Answer answer) {
        return new AnswerResponse(
                answer.getId(),
                answer.getText(),
                answer.isCorrect(),
                answer.getPosition()
        );
    }
}
