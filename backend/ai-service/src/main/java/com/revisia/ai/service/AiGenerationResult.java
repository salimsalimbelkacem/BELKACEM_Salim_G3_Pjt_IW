package com.revisia.ai.service;

import java.util.List;

public record AiGenerationResult(
        List<AiQuestion> questions,
        String provider,
        String model,
        boolean fallback,
        String fallbackReason
) {
}
