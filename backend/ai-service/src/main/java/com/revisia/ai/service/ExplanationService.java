package com.revisia.ai.service;

import com.revisia.ai.client.AttemptClient;
import com.revisia.ai.client.ExplanationContext;
import com.revisia.ai.config.AiProperties;
import com.revisia.ai.dto.ExplanationDoneEvent;
import com.revisia.ai.dto.ExplanationErrorEvent;
import com.revisia.ai.exception.AiOutputException;
import com.revisia.ai.exception.AiProviderException;
import com.revisia.ai.exception.ExplanationUnavailableException;
import com.revisia.ai.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.Executor;

@Service
public class ExplanationService {

    private static final Logger log = LoggerFactory.getLogger(ExplanationService.class);

    private final AttemptClient attemptClient;
    private final AiProviderRouter providerRouter;
    private final AiAuditService auditService;
    private final AiProperties properties;
    private final Executor explanationExecutor;

    public ExplanationService(
            AttemptClient attemptClient,
            AiProviderRouter providerRouter,
            AiAuditService auditService,
            AiProperties properties,
            @Qualifier("explanationExecutor") Executor explanationExecutor
    ) {
        this.attemptClient = attemptClient;
        this.providerRouter = providerRouter;
        this.auditService = auditService;
        this.properties = properties;
        this.explanationExecutor = explanationExecutor;
    }

    public SseEmitter start(UUID attemptId, UUID questionId, AuthenticatedUser student) {
        ExplanationContext context = loadContext(attemptId, questionId, student.id());
        SseEmitter emitter = new SseEmitter(properties.getSse().getTimeoutMs());
        explanationExecutor.execute(() -> stream(context, emitter));
        return emitter;
    }

    public ExplanationContext loadContext(UUID attemptId, UUID questionId, UUID studentId) {
        ExplanationContext context = attemptClient.fetchContext(attemptId, questionId, studentId);
        if (context.correct()) {
            throw new ExplanationUnavailableException("Only failed questions can be explained");
        }
        return context;
    }

    public AiExplanationResult explain(ExplanationContext context, TokenConsumer consumer) {
        long startedAt = System.currentTimeMillis();
        ExplanationPrompt prompt = new ExplanationPrompt(
                context.attemptId(),
                context.quizId(),
                context.questionId(),
                context.quizTitle(),
                context.prompt(),
                context.selectedAnswerText(),
                context.correctAnswerText(),
                context.explanation()
        );
        try {
            AiExplanationResult result = providerRouter.streamExplanation(prompt, consumer);
            auditSuccess(context, result, startedAt);
            return result;
        } catch (RuntimeException ex) {
            auditService.explanationFailure(
                    context.attemptId(),
                    context.quizId(),
                    ex.getMessage(),
                    elapsed(startedAt)
            );
            throw ex;
        } catch (Exception ex) {
            auditService.explanationFailure(
                    context.attemptId(),
                    context.quizId(),
                    ex.getMessage(),
                    elapsed(startedAt)
            );
            throw new AiProviderException("Explanation streaming failed", false, ex);
        }
    }

    private void stream(ExplanationContext context, SseEmitter emitter) {
        try {
            AiExplanationResult result = explain(context, token ->
                    emitter.send(SseEmitter.event().name("token").data(token)));
            sendDone(emitter, result);
            emitter.complete();
        } catch (Exception ex) {
            log.warn("Explanation stream failed for attempt {} question {}: {}",
                    context.attemptId(), context.questionId(), ex.getMessage());
            sendError(emitter, ex);
            emitter.complete();
        }
    }

    private void sendDone(SseEmitter emitter, AiExplanationResult result) throws IOException {
        emitter.send(SseEmitter.event()
                .name("done")
                .data(new ExplanationDoneEvent(
                        result.provider(),
                        result.model(),
                        result.tokenCount(),
                        result.fallback()
                )));
    }

    private void sendError(SseEmitter emitter, Exception ex) {
        String message;
        if (ex instanceof AiOutputException) {
            message = "La réponse de l'IA est invalide";
        } else if (ex instanceof AiProviderException) {
            message = "L'explication IA est temporairement indisponible";
        } else {
            message = "L'explication IA a échoué";
        }
        try {
            emitter.send(SseEmitter.event().name("error").data(new ExplanationErrorEvent(message)));
        } catch (Exception sendFailure) {
            log.debug("Could not send SSE error to client: {}", sendFailure.getMessage());
        }
    }

    private void auditSuccess(ExplanationContext context, AiExplanationResult result, long startedAt) {
        if (result.fallback()) {
            auditService.explanationFallback(
                    context.attemptId(),
                    context.quizId(),
                    result.provider(),
                    result.model(),
                    result.tokenCount(),
                    elapsed(startedAt),
                    result.fallbackReason()
            );
        } else {
            auditService.explanationSuccess(
                    context.attemptId(),
                    context.quizId(),
                    result.provider(),
                    result.model(),
                    result.tokenCount(),
                    elapsed(startedAt)
            );
        }
    }

    private long elapsed(long startedAt) {
        return Math.max(0L, System.currentTimeMillis() - startedAt);
    }
}
