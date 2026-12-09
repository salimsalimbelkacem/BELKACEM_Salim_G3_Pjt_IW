package com.revisia.attempt.service;

import java.util.UUID;

public record QuizAnswerKeyAnswer(
        UUID answerId,
        String text,
        boolean correct,
        int position
) {
}
