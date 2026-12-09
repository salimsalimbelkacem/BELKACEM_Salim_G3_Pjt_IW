package com.revisia.attempt.dto;

import com.revisia.attempt.entity.AttemptAnswer;

import java.util.UUID;

public record AttemptAnswerResponse(
        UUID questionId,
        String prompt,
        int position,
        UUID selectedAnswerId,
        String selectedAnswerText,
        UUID correctAnswerId,
        String correctAnswerText,
        String explanation,
        boolean correct
) {

    public static AttemptAnswerResponse from(AttemptAnswer answer) {
        return new AttemptAnswerResponse(
                answer.getQuestionId(),
                answer.getPrompt(),
                answer.getPosition(),
                answer.getSelectedAnswerId(),
                answer.getSelectedAnswerText(),
                answer.getCorrectAnswerId(),
                answer.getCorrectAnswerText(),
                answer.getExplanation(),
                answer.isCorrect()
        );
    }
}
