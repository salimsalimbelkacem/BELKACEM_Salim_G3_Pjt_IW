package com.revisia.attempt.controller;

import com.revisia.attempt.dto.AttemptDetailResponse;
import com.revisia.attempt.dto.AttemptSubmissionRequest;
import com.revisia.attempt.dto.QuizStatisticsResponse;
import com.revisia.attempt.security.AuthenticatedUser;
import com.revisia.attempt.service.AttemptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/attempts")
@Tag(name = "Attempts")
public class AttemptController {

    private final AttemptService attemptService;

    public AttemptController(AttemptService attemptService) {
        this.attemptService = attemptService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "Submit a quiz attempt and receive the immediate scored result")
    public AttemptDetailResponse submit(
            @Valid @RequestBody AttemptSubmissionRequest request,
            @AuthenticationPrincipal AuthenticatedUser student
    ) {
        return attemptService.submit(request, student);
    }

    @GetMapping("/{attemptId}")
    @Operation(summary = "Get an attempt owned by the student or by the quiz teacher")
    public AttemptDetailResponse findAttempt(
            @PathVariable UUID attemptId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return attemptService.findAttempt(attemptId, user);
    }

    @GetMapping("/quizzes/{quizId}/statistics")
    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "Get attempt count, average score and most failed questions for a quiz")
    public QuizStatisticsResponse statistics(
            @PathVariable UUID quizId,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        return attemptService.statistics(teacher, quizId);
    }
}
