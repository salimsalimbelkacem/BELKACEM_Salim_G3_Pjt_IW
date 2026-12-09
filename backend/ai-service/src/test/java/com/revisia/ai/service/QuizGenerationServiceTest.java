package com.revisia.ai.service;

import com.revisia.ai.client.CourseClient;
import com.revisia.ai.client.CourseText;
import com.revisia.ai.config.AiProperties;
import com.revisia.ai.exception.AiProviderException;
import com.revisia.ai.exception.CourseServiceUnavailableException;
import com.revisia.ai.messaging.AiEventPublisher;
import com.revisia.ai.messaging.GeneratedQuestionPayload;
import com.revisia.ai.messaging.QuizGenerationRequestedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuizGenerationServiceTest {

    private CourseClient courseClient;
    private AiProviderRouter router;
    private AiAuditService auditService;
    private AiEventPublisher eventPublisher;
    private QuizGenerationService service;

    private final UUID jobId = UUID.randomUUID();
    private final UUID quizId = UUID.randomUUID();
    private final UUID courseId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        courseClient = mock(CourseClient.class);
        router = mock(AiProviderRouter.class);
        auditService = mock(AiAuditService.class);
        eventPublisher = mock(AiEventPublisher.class);
        ProviderSettingsService settingsService = mock(ProviderSettingsService.class);
        when(settingsService.current()).thenReturn(new EffectiveProviderConfig(
                ProviderMode.CLOUD, "https://api.openai.com/v1", "gpt-test", "test-key", "openai", 120000, "environment"));
        service = new QuizGenerationService(
                courseClient,
                router,
                auditService,
                eventPublisher,
                new AiProperties(),
                settingsService
        );
        when(courseClient.fetchText(courseId)).thenReturn(new CourseText(
                courseId,
                UUID.randomUUID(),
                "Réseaux",
                3,
                "Un contenu de cours suffisamment long pour être utilisé par le générateur."
        ));
    }

    @Test
    void publishesGeneratedQuestionsAndAuditsSuccess() {
        AiQuestion question = new AiQuestion(
                "Question ?",
                "Explication",
                List.of(
                        new AiAnswer("Bonne", true, 0),
                        new AiAnswer("Mauvaise", false, 1)
                )
        );
        when(router.generate(any())).thenReturn(new AiGenerationResult(
                List.of(question),
                "openai",
                "gpt-test",
                false,
                null
        ));

        service.processRequested(request());

        ArgumentCaptor<List<GeneratedQuestionPayload>> captor = ArgumentCaptor.forClass(List.class);
        verify(eventPublisher).publishCompleted(eq(jobId), eq(quizId), captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().get(0).answers()).hasSize(2);
        assertThat(captor.getValue().get(0).answers().get(0).correct()).isTrue();
        verify(auditService).generationSuccess(eq(jobId), eq(quizId), eq("openai"), eq("gpt-test"), eq(1), anyLong());
        verify(eventPublisher, never()).publishFailed(any(), any(), any());
    }

    @Test
    void publishesFailureWhenProviderFails() {
        when(router.generate(any())).thenThrow(new AiProviderException("secret failure", false));

        service.processRequested(request());

        verify(eventPublisher).publishFailed(jobId, quizId, "La génération IA a échoué");
        verify(auditService).generationFailure(eq(jobId), eq(quizId), eq("secret failure"), anyLong());
        verify(eventPublisher, never()).publishCompleted(any(), any(), any());
    }

    @Test
    void publishesFailureWhenCourseServiceIsUnavailable() {
        when(courseClient.fetchText(courseId)).thenThrow(
                new CourseServiceUnavailableException("course down", null)
        );

        service.processRequested(request());

        verify(eventPublisher).publishFailed(jobId, quizId, "Le service de cours est temporairement indisponible");
        verify(auditService).generationFailure(eq(jobId), eq(quizId), eq("course down"), anyLong());
    }

    private QuizGenerationRequestedEvent request() {
        return new QuizGenerationRequestedEvent(
                jobId,
                quizId,
                courseId,
                UUID.randomUUID(),
                "EASY",
                5,
                Instant.now()
        );
    }
}
