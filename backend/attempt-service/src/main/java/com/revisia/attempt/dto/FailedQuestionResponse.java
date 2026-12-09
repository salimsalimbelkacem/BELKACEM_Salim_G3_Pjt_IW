package com.revisia.attempt.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record FailedQuestionResponse(
        UUID questionId,
        String prompt,
        long failureCount,
        BigDecimal failureRate
) {
}
