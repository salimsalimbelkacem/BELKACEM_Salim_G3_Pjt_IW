package com.revisia.ai.service;

public record EffectiveProviderConfig(
        ProviderMode mode,
        String baseUrl,
        String model,
        String apiKey,
        String displayName,
        int maxCourseChars,
        String source
) {
}
