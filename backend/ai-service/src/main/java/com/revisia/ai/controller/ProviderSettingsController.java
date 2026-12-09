package com.revisia.ai.controller;

import com.revisia.ai.dto.LocalModelsResponse;
import com.revisia.ai.dto.ProviderSettingsRequest;
import com.revisia.ai.dto.ProviderSettingsResponse;
import com.revisia.ai.dto.ProviderTestResponse;
import com.revisia.ai.security.AuthenticatedUser;
import com.revisia.ai.service.ProviderSettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
@PreAuthorize("hasRole('TEACHER')")
@Tag(name = "AI provider settings")
@SecurityRequirement(name = "bearerAuth")
public class ProviderSettingsController {

    private final ProviderSettingsService settingsService;

    public ProviderSettingsController(ProviderSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping("/settings")
    @Operation(summary = "Get the effective AI provider settings (API key masked)")
    public ProviderSettingsResponse settings() {
        return settingsService.response();
    }

    @PutMapping("/settings")
    @Operation(summary = "Update AI provider settings (teacher only)")
    public ProviderSettingsResponse update(
            @Valid @RequestBody ProviderSettingsRequest request,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        return settingsService.update(request, teacher.id());
    }

    @DeleteMapping("/settings/api-key")
    @Operation(summary = "Remove the stored cloud API key")
    public ProviderSettingsResponse clearApiKey(@AuthenticationPrincipal AuthenticatedUser teacher) {
        return settingsService.clearApiKey(teacher.id());
    }

    @PostMapping("/settings/test")
    @Operation(summary = "Test the submitted or saved provider configuration")
    public ProviderTestResponse test(@RequestBody(required = false) ProviderSettingsRequest request) {
        return settingsService.test(request);
    }

    @GetMapping("/local/models")
    @Operation(summary = "List models already downloaded on the local Ollama service")
    public LocalModelsResponse localModels() {
        return settingsService.listLocalModels();
    }
}
