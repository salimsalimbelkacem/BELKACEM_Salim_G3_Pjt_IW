package com.revisia.ai.dto;

public record ProviderTestResponse(
        boolean ok,
        String message,
        long latencyMs,
        String provider,
        String model
) {
}
