package com.revisia.ai.service;

import com.revisia.ai.config.AiProperties;
import com.revisia.ai.exception.AiProviderException;
import com.revisia.ai.provider.MockAiProvider;
import com.revisia.ai.provider.OpenAiProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;

@Service
public class AiProviderRouter {

    private static final Logger log = LoggerFactory.getLogger(AiProviderRouter.class);

    private final AiProperties properties;
    private final OpenAiProvider openAiProvider;
    private final MockAiProvider mockAiProvider;
    private final ProviderSettingsService settingsService;

    public AiProviderRouter(
            AiProperties properties,
            OpenAiProvider openAiProvider,
            MockAiProvider mockAiProvider,
            ProviderSettingsService settingsService
    ) {
        this.properties = properties;
        this.openAiProvider = openAiProvider;
        this.mockAiProvider = mockAiProvider;
        this.settingsService = settingsService;
    }

    public AiGenerationResult generate(GenerationPrompt prompt) {
        EffectiveProviderConfig config = settingsService.current();
        if (config.mode() == ProviderMode.MOCK) {
            return new AiGenerationResult(
                    mockQuestions(prompt),
                    mockAiProvider.name(),
                    mockAiProvider.model(),
                    false,
                    null
            );
        }
        AiProviderException lastFailure = null;
        int attempts = Math.max(1, properties.getRetry().getMaxAttempts());
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                List<AiQuestion> questions = openAiProvider.generateQuiz(prompt);
                return new AiGenerationResult(
                        questions,
                        config.displayName(),
                        config.model(),
                        false,
                        null
                );
            } catch (AiProviderException ex) {
                lastFailure = ex;
                log.warn("OpenAI generation attempt {}/{} failed: {}", attempt, attempts, ex.getMessage());
                if (!ex.isRetryable() || attempt == attempts) {
                    break;
                }
                sleepBeforeRetry(attempt);
            }
        }
        if (properties.isFallbackToMock()) {
            String reason = lastFailure == null ? "OpenAI provider unavailable" : lastFailure.getMessage();
            log.warn("Falling back to mock AI provider for generation: {}", reason);
            return new AiGenerationResult(
                    mockQuestions(prompt),
                    mockAiProvider.name(),
                    mockAiProvider.model(),
                    true,
                    reason
            );
        }
        throw lastFailure == null
                ? new AiProviderException("No AI provider available", false)
                : lastFailure;
    }

    public AiExplanationResult streamExplanation(ExplanationPrompt prompt, TokenConsumer consumer) throws Exception {
        EffectiveProviderConfig config = settingsService.current();
        if (config.mode() == ProviderMode.MOCK) {
            TrackingTokenConsumer tracking = new TrackingTokenConsumer(consumer);
            try {
                mockAiProvider.streamExplanation(prompt, tracking);
            } catch (RuntimeException | IOException ex) {
                throw new AiProviderException("Mock explanation failed", false, ex);
            }
            return new AiExplanationResult(
                    mockAiProvider.name(),
                    mockAiProvider.model(),
                    tracking.count(),
                    false,
                    null
            );
        }
        AiProviderException lastFailure = null;
        int attempts = Math.max(1, properties.getRetry().getMaxAttempts());
        for (int attempt = 1; attempt <= attempts; attempt++) {
            TrackingTokenConsumer tracking = new TrackingTokenConsumer(consumer);
            try {
                openAiProvider.streamExplanation(prompt, tracking);
                return new AiExplanationResult(
                        config.displayName(),
                        config.model(),
                        tracking.count(),
                        false,
                        null
                );
            } catch (AiProviderException ex) {
                lastFailure = ex;
                log.warn("OpenAI explanation attempt {}/{} failed: {}", attempt, attempts, ex.getMessage());
                if (tracking.count() > 0 || !ex.isRetryable() || attempt == attempts) {
                    if (tracking.count() > 0) {
                        throw ex;
                    }
                    break;
                }
                sleepBeforeRetry(attempt);
            } catch (IOException ex) {
                throw new AiProviderException("Explanation stream consumer failed", false, ex);
            }
        }
        if (properties.isFallbackToMock()) {
            String reason = lastFailure == null ? "OpenAI provider unavailable" : lastFailure.getMessage();
            log.warn("Falling back to mock AI provider for explanation: {}", reason);
            TrackingTokenConsumer tracking = new TrackingTokenConsumer(consumer);
            try {
                mockAiProvider.streamExplanation(prompt, tracking);
            } catch (RuntimeException | IOException ex) {
                throw new AiProviderException("Mock explanation failed", false, ex);
            }
            return new AiExplanationResult(
                    mockAiProvider.name(),
                    mockAiProvider.model(),
                    tracking.count(),
                    true,
                    reason
            );
        }
        throw lastFailure == null
                ? new AiProviderException("No AI provider available", false)
                : lastFailure;
    }

    private List<AiQuestion> mockQuestions(GenerationPrompt prompt) {
        try {
            return mockAiProvider.generateQuiz(prompt);
        } catch (RuntimeException ex) {
            throw new AiProviderException("Mock AI generation failed", false, ex);
        }
    }

    private void sleepBeforeRetry(int attempt) {
        try {
            Thread.sleep(properties.getRetry().getInitialDelayMs() * attempt);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiProviderException("AI retry interrupted", true, ex);
        }
    }

    private static final class TrackingTokenConsumer implements TokenConsumer {

        private final TokenConsumer delegate;
        private int count;

        private TrackingTokenConsumer(TokenConsumer delegate) {
            this.delegate = delegate;
        }

        @Override
        public void accept(String token) throws IOException {
            delegate.accept(token);
            count++;
        }

        private int count() {
            return count;
        }
    }
}
