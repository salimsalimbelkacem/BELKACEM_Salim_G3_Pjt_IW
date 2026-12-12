package com.revisia.ai.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.revisia.ai.config.AiProperties;
import com.revisia.ai.exception.AiOutputException;
import com.revisia.ai.exception.AiProviderException;
import com.revisia.ai.service.AiProvider;
import com.revisia.ai.service.AiQuestion;
import com.revisia.ai.service.ExplanationPrompt;
import com.revisia.ai.service.GenerationPrompt;
import com.revisia.ai.service.PromptFactory;
import com.revisia.ai.service.QuestionOutputParser;
import com.revisia.ai.service.EffectiveProviderConfig;
import com.revisia.ai.service.ProviderMode;
import com.revisia.ai.service.ProviderSettingsService;
import com.revisia.ai.service.TokenConsumer;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

@Component
public class OpenAiProvider implements AiProvider {

    private final AiProperties properties;
    private final ProviderSettingsService settingsService;
    private final PromptFactory promptFactory;
    private final QuestionOutputParser outputParser;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenAiProvider(
            AiProperties properties,
            PromptFactory promptFactory,
            QuestionOutputParser outputParser,
            ObjectMapper objectMapper,
            ProviderSettingsService settingsService
    ) {
        this.properties = properties;
        this.settingsService = settingsService;
        this.promptFactory = promptFactory;
        this.outputParser = outputParser;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(properties.getOpenai().getTimeoutSeconds()))
                .build();
    }

    public EffectiveProviderConfig effectiveConfig() {
        return settingsService.current();
    }

    @Override
    public String name() {
        return effectiveConfig().displayName();
    }

    @Override
    public String model() {
        return effectiveConfig().model();
    }

    @Override
    public List<AiQuestion> generateQuiz(GenerationPrompt prompt) {
        EffectiveProviderConfig config = effectiveConfig();
        requireApiKey(config);
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", config.model());
        body.put("temperature", properties.getOpenai().getTemperature());
        body.put("max_tokens", properties.getOpenai().getMaxTokens());
        // Gemini's OpenAI-compatible endpoint may reject response_format; the prompt already demands strict JSON.
        if (!isGeminiCompatible(config)) {
            body.putObject("response_format").put("type", "json_object");
        }
        ArrayNode messages = body.putArray("messages");
        addMessage(messages, "system", promptFactory.generationSystemPrompt(prompt.questionCount()));
        addMessage(messages, "user", promptFactory.generationUserPrompt(prompt));

        JsonNode response = execute(body, false, config);
        JsonNode contentNode = response.path("choices").path(0).path("message").path("content");
        if (contentNode.isMissingNode() || contentNode.isNull()) {
            throw new AiOutputException("La réponse OpenAI ne contient pas de contenu");
        }
        return outputParser.parse(contentNode.asText(), prompt.questionCount());
    }

    @Override
    public void streamExplanation(ExplanationPrompt prompt, TokenConsumer consumer) throws Exception {
        EffectiveProviderConfig config = effectiveConfig();
        requireApiKey(config);
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", config.model());
        body.put("temperature", properties.getOpenai().getTemperature());
        body.put("max_tokens", properties.getOpenai().getMaxTokens());
        body.put("stream", true);
        if (!isGeminiCompatible(config)) {
            body.putObject("stream_options").put("include_usage", true);
        }
        ArrayNode messages = body.putArray("messages");
        addMessage(messages, "system", promptFactory.explanationSystemPrompt());
        addMessage(messages, "user", promptFactory.explanationUserPrompt(prompt));

        HttpRequest request = buildRequest(body, config);
        HttpResponse<java.io.InputStream> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException ex) {
            throw new AiProviderException("OpenAI streaming request failed", true, ex);
        }
        if (response.statusCode() / 100 != 2) {
            String errorBody = readLimited(response.body());
            throw providerFailure(response.statusCode(), errorBody);
        }
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if (data.isEmpty()) {
                    continue;
                }
                if ("[DONE]".equals(data)) {
                    break;
                }
                JsonNode chunk = objectMapper.readTree(data);
                JsonNode content = chunk.path("choices").path(0).path("delta").path("content");
                if (!content.isMissingNode() && !content.isNull()) {
                    String token = content.asText();
                    if (!token.isEmpty()) {
                        consumer.accept(token);
                    }
                }
            }
        } catch (AiProviderException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new AiProviderException("OpenAI streaming response failed", true, ex);
        }
    }

    private JsonNode execute(ObjectNode body, boolean stream, EffectiveProviderConfig config) {
        HttpRequest request = buildRequest(body, config);
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException ex) {
            throw new AiProviderException("OpenAI request failed", true, ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiProviderException("OpenAI request interrupted", true, ex);
        }
        if (response.statusCode() / 100 != 2) {
            throw providerFailure(response.statusCode(), response.body());
        }
        try {
            return objectMapper.readTree(response.body());
        } catch (IOException ex) {
            throw new AiOutputException("La réponse OpenAI n'est pas un JSON valide", ex);
        }
    }

    private HttpRequest buildRequest(ObjectNode body, EffectiveProviderConfig config) {
        String baseUrl = config.baseUrl();
        while (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofSeconds(properties.getOpenai().getTimeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(body),
                            StandardCharsets.UTF_8
                    ));
            if (config.apiKey() != null && !config.apiKey().isBlank()) {
                builder.header("Authorization", "Bearer " + config.apiKey());
            }
            return builder.build();
        } catch (IOException ex) {
            throw new AiProviderException("Could not serialize OpenAI request", false, ex);
        }
    }

    private void addMessage(ArrayNode messages, String role, String content) {
        ObjectNode message = messages.addObject();
        message.put("role", role);
        message.put("content", content);
    }

    private AiProviderException providerFailure(int status, String body) {
        String reason = extractError(body);
        String message = "OpenAI returned HTTP " + status + (reason == null ? "" : ": " + reason);
        boolean retryable = status == 429 || status >= 500;
        return new AiProviderException(message, retryable);
    }

    private String extractError(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode error = objectMapper.readTree(body).path("error").path("message");
            if (!error.isMissingNode() && !error.isNull()) {
                return limit(error.asText(), 300);
            }
        } catch (IOException ignored) {
        }
        return limit(body, 300);
    }

    private String readLimited(java.io.InputStream stream) {
        try (stream) {
            return limit(new String(stream.readAllBytes(), StandardCharsets.UTF_8), 300);
        } catch (IOException ex) {
            return null;
        }
    }

    private String limit(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private boolean isGeminiCompatible(EffectiveProviderConfig config) {
        return config.baseUrl() != null && config.baseUrl().contains("generativelanguage.googleapis.com");
    }

    private void requireApiKey(EffectiveProviderConfig config) {
        if (config.apiKey() == null || config.apiKey().isBlank()) {
            throw new AiProviderException("API key is not configured", false);
        }
    }
}
