package com.revisia.attempt.controller;

import com.revisia.attempt.dto.ExplanationContextResponse;
import com.revisia.attempt.service.AttemptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/attempts")
@PreAuthorize("hasRole('INTERNAL')")
@Tag(name = "Internal attempts")
public class InternalAttemptController {

    private final AttemptService attemptService;

    public InternalAttemptController(AttemptService attemptService) {
        this.attemptService = attemptService;
    }

    @GetMapping("/{attemptId}/questions/{questionId}/context")
    @Operation(summary = "Get the failed-question context for an AI explanation request")
    public ExplanationContextResponse explanationContext(
            @PathVariable UUID attemptId,
            @PathVariable UUID questionId,
            @RequestParam UUID studentId
    ) {
        return attemptService.explanationContext(attemptId, questionId, studentId);
    }
}
