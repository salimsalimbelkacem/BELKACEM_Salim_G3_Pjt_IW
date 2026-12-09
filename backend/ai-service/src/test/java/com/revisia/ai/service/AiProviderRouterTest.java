package com.revisia.ai.service;

import com.revisia.ai.config.AiProperties;
import com.revisia.ai.exception.AiProviderException;
import com.revisia.ai.provider.MockAiProvider;
import com.revisia.ai.provider.OpenAiProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiProviderRouterTest {

    private AiProperties properties;
    private OpenAiProvider openAiProvider;
    private MockAiProvider mockAiProvider;
    private ProviderSettingsService settingsService;
    private AiProviderRouter router;

    @BeforeEach
    void setUp() {
        properties = new AiProperties();
        properties.setProvider("openai");
        properties.setFallbackToMock(true);
        properties.getRetry().setMaxAttempts(1);
        properties.getRetry().setInitialDelayMs(0);
        openAiProvider = mock(OpenAiProvider.class);
        mockAiProvider = mock(MockAiProvider.class);
        settingsService = mock(ProviderSettingsService.class);
        when(settingsService.current()).thenReturn(new EffectiveProviderConfig(
                ProviderMode.CLOUD, "https://api.openai.com/v1", "gpt-test", "test-key", "openai", 120000, "environment"));
        when(mockAiProvider.name()).thenReturn("mock");
        when(mockAiProvider.model()).thenReturn("mock-test");
        router = new AiProviderRouter(properties, openAiProvider, mockAiProvider, settingsService);
    }

    @Test
    void fallsBackToMockWhenOpenAiFails() {
        when(openAiProvider.generateQuiz(any())).thenThrow(new AiProviderException("down", true));
        when(mockAiProvider.generateQuiz(any())).thenReturn(List.of());

        AiGenerationResult result = router.generate(generationPrompt());

        assertThat(result.fallback()).isTrue();
        assertThat(result.provider()).isEqualTo("mock");
        assertThat(result.fallbackReason()).isEqualTo("down");
        verify(mockAiProvider).generateQuiz(any());
    }

    @Test
    void throwsWhenFallbackDisabled() {
        properties.setFallbackToMock(false);
        when(openAiProvider.generateQuiz(any())).thenThrow(new AiProviderException("down", true));

        assertThatThrownBy(() -> router.generate(generationPrompt()))
                .isInstanceOf(AiProviderException.class)
                .hasMessage("down");
        verify(mockAiProvider, never()).generateQuiz(any());
    }

    @Test
    void forcedMockDoesNotCallOpenAi() {
        when(settingsService.current()).thenReturn(new EffectiveProviderConfig(
                ProviderMode.MOCK, "", "mock-test", "", "mock", 16000, "environment"));
        when(mockAiProvider.generateQuiz(any())).thenReturn(List.of());

        AiGenerationResult result = router.generate(generationPrompt());

        assertThat(result.fallback()).isFalse();
        assertThat(result.provider()).isEqualTo("mock");
        verify(openAiProvider, never()).generateQuiz(any());
    }

    @Test
    void fallsBackToMockExplanationBeforeAnyToken() throws Exception {
        doThrow(new AiProviderException("down", true))
                .when(openAiProvider).streamExplanation(any(), any());
        doAnswer(invocation -> {
            TokenConsumer consumer = invocation.getArgument(1);
            consumer.accept("bonjour ");
            consumer.accept("étudiant");
            return null;
        }).when(mockAiProvider).streamExplanation(any(), any());

        AiExplanationResult result = router.streamExplanation(explanationPrompt(), token -> {
        });

        assertThat(result.fallback()).isTrue();
        assertThat(result.tokenCount()).isEqualTo(2);
        assertThat(result.provider()).isEqualTo("mock");
    }

    @Test
    void doesNotFallbackAfterTokensWereStreamed() throws Exception {
        doAnswer(invocation -> {
            TokenConsumer consumer = invocation.getArgument(1);
            consumer.accept("premier ");
            throw new AiProviderException("connection lost", true);
        }).when(openAiProvider).streamExplanation(any(), any());

        assertThatThrownBy(() -> router.streamExplanation(explanationPrompt(), token -> {
        })).isInstanceOf(AiProviderException.class)
                .hasMessage("connection lost");
        verify(mockAiProvider, never()).streamExplanation(any(), any());
    }

    private GenerationPrompt generationPrompt() {
        return new GenerationPrompt(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Cours",
                "Contenu du cours",
                "EASY",
                5
        );
    }

    private ExplanationPrompt explanationPrompt() {
        return new ExplanationPrompt(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Quiz",
                "Question",
                "Mauvaise",
                "Bonne",
                "Explication"
        );
    }
}
