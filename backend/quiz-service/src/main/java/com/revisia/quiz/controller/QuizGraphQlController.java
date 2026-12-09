package com.revisia.quiz.controller;

import com.revisia.quiz.dto.GenerationJobResponse;
import com.revisia.quiz.dto.QuizDetailResponse;
import com.revisia.quiz.dto.QuizPageResponse;
import com.revisia.quiz.dto.StudentQuizResponse;
import com.revisia.quiz.entity.Difficulty;
import com.revisia.quiz.entity.QuizStatus;
import com.revisia.quiz.exception.InvalidQuizRequestException;
import com.revisia.quiz.security.AuthenticatedUser;
import com.revisia.quiz.service.QuizService;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;

import java.util.UUID;

@Controller
public class QuizGraphQlController {

    private final QuizService quizService;

    public QuizGraphQlController(QuizService quizService) {
        this.quizService = quizService;
    }

    @QueryMapping
    public QuizPageResponse publishedQuizzes(
            @Argument int page,
            @Argument int size,
            @Argument String search,
            @Argument Difficulty difficulty
    ) {
        return quizService.findPublishedQuizzes(page, size, search, difficulty);
    }

    @QueryMapping
    @PreAuthorize("hasRole('TEACHER')")
    public QuizPageResponse myQuizzes(
            @Argument int page,
            @Argument int size,
            @Argument QuizStatus status
    ) {
        return quizService.findMyQuizzes(requireTeacher(), page, size, status);
    }

    @QueryMapping
    public StudentQuizResponse publishedQuiz(@Argument String id) {
        return quizService.findPublishedQuiz(parseId(id));
    }

    @QueryMapping
    @PreAuthorize("hasRole('TEACHER')")
    public QuizDetailResponse myQuiz(@Argument String id) {
        return quizService.findMyQuiz(parseId(id), requireTeacher());
    }

    @QueryMapping
    @PreAuthorize("hasRole('TEACHER')")
    public GenerationJobResponse generationJob(@Argument String id) {
        return quizService.findGenerationJob(parseId(id), requireTeacher());
    }

    private UUID parseId(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException ex) {
            throw new InvalidQuizRequestException("The supplied id is invalid");
        }
    }

    private AuthenticatedUser requireTeacher() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authentication is required");
        }
        return user;
    }
}
