package com.revisia.quiz.controller;

import com.revisia.quiz.dto.QuizAnswerKeyResponse;
import com.revisia.quiz.service.QuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/quizzes")
@PreAuthorize("hasRole('INTERNAL')")
@Tag(name = "Internal quizzes")
public class InternalQuizController {

    private final QuizService quizService;

    public InternalQuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    @GetMapping("/{quizId}/answer-key")
    @Operation(summary = "Get the answer key for a published quiz")
    public QuizAnswerKeyResponse answerKey(@PathVariable UUID quizId) {
        return quizService.findAnswerKey(quizId);
    }
}
