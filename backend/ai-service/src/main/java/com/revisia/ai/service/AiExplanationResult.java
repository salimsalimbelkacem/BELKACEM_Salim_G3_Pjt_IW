package com.revisia.ai.service;

public record AiExplanationResult(
        String provider,
        String model,
        int tokenCount,
        boolean fallback,
        String fallbackReason
) {
}
