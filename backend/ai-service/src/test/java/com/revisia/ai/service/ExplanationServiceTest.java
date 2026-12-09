package com.revisia.ai.service;

import com.revisia.ai.client.AttemptClient;
import com.revisia.ai.client.ExplanationContext;
import com.revisia.ai.config.AiProperties;
import com.revisia.ai.exception.AiProviderException;
import com.revisia.ai.exception.ExplanationUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExplanationServiceTest {

    private AttemptClient attemptClient;
    private AiProviderRouter router;
    private AiAuditService auditService;
    private ExplanationService service;

    private final UUID attemptId = UUID.randomUUID();
    private final UUID quizId = UUID.randomUUID();
    private final UUID questionId = UUID.randomUUID();
    private final UUID studentId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        attemptClient = mock(AttemptClient.class);
        router = mock(AiProviderRouter.class);
        auditService = mock(AiAuditService.class);
        service = new ExplanationService(
                attemptClient,
                router,
                auditService,
                new AiProperties(),
                Runnable::run
        );
    }

    @Test
    void streamsExplanationAndAuditsSuccess() throws Exception {
        when(attemptClient.fetchContext(attemptId, questionId, studentId)).thenReturn(context(false));
        doAnswer(invocation -> {
            TokenConsumer consumer = invocation.getArgument(1);
            consumer.accept("bonjour ");
            consumer.accept("étudiant");
            return new AiExplanationResult("mock", "mock-test", 2, false, null);
        }).when(router).streamExplanation(any(), any());
        StringBuilder explanation = new StringBuilder();

        AiExplanationResult result = service.explain(
                service.loadContext(attemptId, questionId, studentId),
                explanation::append
        );

        assertThat(explanation.toString()).isEqualTo("bonjour étudiant");
        assertThat(result.tokenCount()).isEqualTo(2);
        verify(auditService).explanationSuccess(
                eq(attemptId),
                eq(quizId),
                eq("mock"),
                eq("mock-test"),
                eq(2),
                anyLong()
        );
    }

    @Test
    void rejectsCorrectQuestions() {
        when(attemptClient.fetchContext(attemptId, questionId, studentId)).thenReturn(context(true));

        assertThatThrownBy(() -> service.loadContext(attemptId, questionId, studentId))
                .isInstanceOf(ExplanationUnavailableException.class);
    }

    @Test
    void auditsFailure() throws Exception {
        when(attemptClient.fetchContext(attemptId, questionId, studentId)).thenReturn(context(false));
        doThrow(new AiProviderException("provider down", false))
                .when(router).streamExplanation(any(), any());

        assertThatThrownBy(() -> service.explain(
                service.loadContext(attemptId, questionId, studentId),
                token -> {
                }
        )).isInstanceOf(AiProviderException.class);

        verify(auditService).explanationFailure(eq(attemptId), eq(quizId), eq("provider down"), anyLong());
    }

    private ExplanationContext context(boolean correct) {
        return new ExplanationContext(
                attemptId,
                quizId,
                UUID.randomUUID(),
                studentId,
                "Quiz",
                questionId,
                "Question ?",
                "Mauvaise",
                "Bonne",
                "Explication",
                correct
        );
    }
}
