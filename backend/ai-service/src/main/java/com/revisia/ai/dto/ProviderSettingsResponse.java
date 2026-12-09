package com.revisia.ai.dto;

import com.revisia.ai.service.ProviderMode;

public record ProviderSettingsResponse(
        ProviderMode mode,
        String baseUrl,
        String model,
        boolean hasApiKey,
        String apiKeyLast4,
        String source,
        boolean fallbackToMock
) {
}
