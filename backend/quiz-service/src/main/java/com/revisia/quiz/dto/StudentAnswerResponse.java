package com.revisia.quiz.dto;

import com.revisia.quiz.entity.Answer;

import java.util.UUID;

public record StudentAnswerResponse(
        UUID id,
        String text,
        int position
) {

    public static StudentAnswerResponse from(Answer answer) {
        return new StudentAnswerResponse(
                answer.getId(),
                answer.getText(),
                answer.getPosition()
        );
    }
}
