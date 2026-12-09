package com.revisia.ai.service;

import com.revisia.ai.client.CourseClient;
import com.revisia.ai.client.CourseText;
import com.revisia.ai.config.AiProperties;
import com.revisia.ai.exception.CourseNotFoundException;
import com.revisia.ai.exception.CourseServiceUnavailableException;
import com.revisia.ai.exception.InvalidAiRequestException;
import com.revisia.ai.messaging.AiEventPublisher;
import com.revisia.ai.messaging.GeneratedAnswerPayload;
import com.revisia.ai.messaging.GeneratedQuestionPayload;
import com.revisia.ai.messaging.QuizGenerationRequestedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class QuizGenerationService {

    private static final Logger log = LoggerFactory.getLogger(QuizGenerationService.class);

    private final CourseClient courseClient;
    private final AiProviderRouter providerRouter;
    private final AiAuditService auditService;
    private final AiEventPublisher eventPublisher;
    private final AiProperties properties;
    private final ProviderSettingsService settingsService;

    public QuizGenerationService(
            CourseClient courseClient,
            AiProviderRouter providerRouter,
            AiAuditService auditService,
            AiEventPublisher eventPublisher,
            AiProperties properties,
            ProviderSettingsService settingsService
    ) {
        this.courseClient = courseClient;
        this.providerRouter = providerRouter;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
        this.settingsService = settingsService;
    }

    public void processRequested(QuizGenerationRequestedEvent event) {
        try {
            AiGenerationResult result = generate(
                    event.jobId(),
                    event.quizId(),
                    event.courseId(),
                    event.difficulty(),
                    event.questionCount()
            );
            eventPublisher.publishCompleted(
                    event.jobId(),
                    event.quizId(),
                    result.questions().stream().map(this::toPayload).toList()
            );
        } catch (RuntimeException ex) {
            log.warn("Quiz generation failed for job {}: {}", event.jobId(), ex.getMessage());
            try {
                eventPublisher.publishFailed(event.jobId(), event.quizId(), failureReason(ex));
            } catch (RuntimeException publishEx) {
                log.error("Could not publish generation failure for job {}", event.jobId(), publishEx);
            }
        }
    }

    public AiGenerationResult generate(
            UUID jobId,
            UUID quizId,
            UUID courseId,
            String difficulty,
            int questionCount
    ) {
        long startedAt = System.currentTimeMillis();
        if (questionCount < 5 || questionCount > 20) {
            throw new InvalidAiRequestException("Le nombre de questions doit être compris entre 5 et 20");
        }
        CourseText course;
        try {
            course = courseClient.fetchText(courseId);
        } catch (CourseNotFoundException | CourseServiceUnavailableException ex) {
            auditService.generationFailure(jobId, quizId, ex.getMessage(), elapsed(startedAt));
            throw ex;
        }
        String courseText = truncate(course.text(), settingsService.current().maxCourseChars());
        GenerationPrompt prompt = new GenerationPrompt(
                jobId,
                quizId,
                courseId,
                course.title(),
                courseText,
                difficulty,
                questionCount
        );
        try {
            AiGenerationResult result = providerRouter.generate(prompt);
            long latency = elapsed(startedAt);
            if (result.fallback()) {
                auditService.generationFallback(
                        jobId,
                        quizId,
                        result.provider(),
                        result.model(),
                        result.questions().size(),
                        latency,
                        result.fallbackReason()
                );
            } else {
                auditService.generationSuccess(
                        jobId,
                        quizId,
                        result.provider(),
                        result.model(),
                        result.questions().size(),
                        latency
                );
            }
            return result;
        } catch (RuntimeException ex) {
            auditService.generationFailure(jobId, quizId, ex.getMessage(), elapsed(startedAt));
            throw ex;
        }
    }

    private GeneratedQuestionPayload toPayload(AiQuestion question) {
        return new GeneratedQuestionPayload(
                question.prompt(),
                question.explanation(),
                question.answers().stream()
                        .map(answer -> new GeneratedAnswerPayload(answer.text(), answer.correct(), answer.position()))
                        .toList()
        );
    }

    private String failureReason(RuntimeException ex) {
        if (ex instanceof CourseNotFoundException) {
            return "Le cours associé n'existe plus";
        }
        if (ex instanceof CourseServiceUnavailableException) {
            return "Le service de cours est temporairement indisponible";
        }
        if (ex instanceof InvalidAiRequestException) {
            return ex.getMessage();
        }
        return "La génération IA a échoué";
    }

    private String truncate(String text, int maxChars) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxChars ? text : text.substring(0, maxChars);
    }

    private long elapsed(long startedAt) {
        return Math.max(0L, System.currentTimeMillis() - startedAt);
    }
}
