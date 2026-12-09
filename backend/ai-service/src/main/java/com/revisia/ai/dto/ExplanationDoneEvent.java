package com.revisia.ai.dto;

public record ExplanationDoneEvent(
        String provider,
        String model,
        int tokenCount,
        boolean fallback
) {
}
