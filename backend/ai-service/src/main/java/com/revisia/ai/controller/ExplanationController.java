package com.revisia.ai.controller;

import com.revisia.ai.security.AuthenticatedUser;
import com.revisia.ai.service.ExplanationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

@RestController
@RequestMapping("/api/ai/attempts")
@Tag(name = "AI explanations")
public class ExplanationController {

    private final ExplanationService explanationService;

    public ExplanationController(ExplanationService explanationService) {
        this.explanationService = explanationService;
    }

    @GetMapping(
            path = "/{attemptId}/questions/{questionId}/explanation",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Stream an AI explanation for a failed question of an owned attempt")
    public SseEmitter explain(
            @PathVariable UUID attemptId,
            @PathVariable UUID questionId,
            @AuthenticationPrincipal AuthenticatedUser student
    ) {
        return explanationService.start(attemptId, questionId, student);
    }
}
