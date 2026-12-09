package com.revisia.attempt.controller;

import com.revisia.attempt.dto.AttemptDetailResponse;
import com.revisia.attempt.dto.AttemptPageResponse;
import com.revisia.attempt.dto.QuizStatisticsResponse;
import com.revisia.attempt.exception.InvalidAttemptRequestException;
import com.revisia.attempt.security.AuthenticatedUser;
import com.revisia.attempt.service.AttemptService;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;

import java.util.UUID;

@Controller
public class AttemptGraphQlController {

    private final AttemptService attemptService;

    public AttemptGraphQlController(AttemptService attemptService) {
        this.attemptService = attemptService;
    }

    @QueryMapping
    @PreAuthorize("hasRole('STUDENT')")
    public AttemptPageResponse myAttempts(
            @Argument int page,
            @Argument int size,
            @Argument String quizId
    ) {
        return attemptService.findMyAttempts(requireUser(), page, size, parseOptionalId(quizId));
    }

    @QueryMapping
    public AttemptDetailResponse attempt(@Argument String id) {
        return attemptService.findAttempt(parseId(id), requireUser());
    }

    @QueryMapping
    @PreAuthorize("hasRole('TEACHER')")
    public AttemptPageResponse quizAttempts(
            @Argument String quizId,
            @Argument int page,
            @Argument int size
    ) {
        return attemptService.findQuizAttempts(requireUser(), parseId(quizId), page, size);
    }

    @QueryMapping
    @PreAuthorize("hasRole('TEACHER')")
    public QuizStatisticsResponse quizStatistics(@Argument String quizId) {
        return attemptService.statistics(requireUser(), parseId(quizId));
    }

    private AuthenticatedUser requireUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authentication is required");
        }
        return user;
    }

    private UUID parseId(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new InvalidAttemptRequestException("The supplied id is invalid");
        }
    }

    private UUID parseOptionalId(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return parseId(id);
    }
}
