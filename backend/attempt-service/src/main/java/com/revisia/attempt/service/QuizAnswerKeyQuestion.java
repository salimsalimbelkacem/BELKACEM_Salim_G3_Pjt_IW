package com.revisia.attempt.service;

import java.util.List;
import java.util.UUID;

public record QuizAnswerKeyQuestion(
        UUID questionId,
        String prompt,
        String explanation,
        List<QuizAnswerKeyAnswer> answers
) {
}
