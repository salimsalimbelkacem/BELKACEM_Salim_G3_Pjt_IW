package com.revisia.ai.messaging;

import java.util.List;

public record GeneratedQuestionPayload(
        String prompt,
        String explanation,
        List<GeneratedAnswerPayload> answers
) {
}
