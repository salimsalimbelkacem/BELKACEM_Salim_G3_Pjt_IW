package com.revisia.quiz.controller;

import com.revisia.quiz.dto.CreateQuestionRequest;
import com.revisia.quiz.dto.GenerateQuizResponse;
import com.revisia.quiz.dto.GenerationJobResponse;
import com.revisia.quiz.dto.PublicationResponse;
import com.revisia.quiz.dto.QuestionMutationResponse;
import com.revisia.quiz.dto.QuestionRequest;
import com.revisia.quiz.dto.QuizDetailResponse;
import com.revisia.quiz.dto.QuizGenerationRequest;
import com.revisia.quiz.dto.QuizSummaryResponse;
import com.revisia.quiz.dto.UpdateQuizRequest;
import com.revisia.quiz.security.AuthenticatedUser;
import com.revisia.quiz.service.QuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('TEACHER')")
@Tag(name = "Quiz management")
public class QuizController {

    private final QuizService quizService;

    public QuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    @PostMapping("/courses/{courseId}/generate-quiz")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Queue AI quiz generation")
    public GenerateQuizResponse generateQuiz(
            @PathVariable UUID courseId,
            @Valid @RequestBody QuizGenerationRequest request,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        return quizService.requestGeneration(courseId, request, teacher);
    }

    @GetMapping("/quizzes/{quizId}")
    @Operation(summary = "Get a quiz draft or published quiz owned by the teacher")
    public QuizDetailResponse getQuiz(
            @PathVariable UUID quizId,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        return quizService.findMyQuiz(quizId, teacher);
    }

    @PatchMapping("/quizzes/{quizId}")
    @Operation(summary = "Update quiz title and description")
    public QuizSummaryResponse updateQuiz(
            @PathVariable UUID quizId,
            @Valid @RequestBody UpdateQuizRequest request,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        return quizService.updateQuiz(quizId, request, teacher);
    }

    @PostMapping("/quizzes/{quizId}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Append a question to a draft quiz")
    public QuestionMutationResponse addQuestion(
            @PathVariable UUID quizId,
            @Valid @RequestBody CreateQuestionRequest request,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        return quizService.addQuestion(quizId, request, teacher);
    }

    @PutMapping("/quizzes/{quizId}/questions/{questionId}")
    @Operation(summary = "Replace a question and its answers")
    public QuestionMutationResponse updateQuestion(
            @PathVariable UUID quizId,
            @PathVariable UUID questionId,
            @Valid @RequestBody QuestionRequest request,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        return quizService.updateQuestion(quizId, questionId, request, teacher);
    }

    @DeleteMapping("/quizzes/{quizId}/questions/{questionId}")
    @Operation(summary = "Delete a question from a draft quiz")
    public QuestionMutationResponse deleteQuestion(
            @PathVariable UUID quizId,
            @PathVariable UUID questionId,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        return quizService.deleteQuestion(quizId, questionId, teacher);
    }

    @PostMapping("/quizzes/{quizId}/publish")
    @Operation(summary = "Publish a completed quiz draft")
    public PublicationResponse publishQuiz(
            @PathVariable UUID quizId,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        return quizService.publishQuiz(quizId, teacher);
    }

    @DeleteMapping("/quizzes/{quizId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a draft quiz")
    public void deleteQuiz(
            @PathVariable UUID quizId,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        quizService.deleteQuiz(quizId, teacher);
    }

    @GetMapping("/quiz-jobs/{jobId}")
    @Operation(summary = "Get a quiz generation job")
    public GenerationJobResponse getGenerationJob(
            @PathVariable UUID jobId,
            @AuthenticationPrincipal AuthenticatedUser teacher
    ) {
        return quizService.findGenerationJob(jobId, teacher);
    }
}
