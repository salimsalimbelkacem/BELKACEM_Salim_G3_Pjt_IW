package com.revisia.ai.dto;

import com.revisia.ai.service.ProviderMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProviderSettingsRequest(
        @NotNull ProviderMode mode,
        @Size(max = 512) String baseUrl,
        @Size(max = 128) String model,
        @Size(max = 512) String apiKey,
        Boolean clearApiKey
) {
}
