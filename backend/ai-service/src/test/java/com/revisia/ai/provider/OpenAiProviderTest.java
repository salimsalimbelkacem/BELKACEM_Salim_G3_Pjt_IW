package com.revisia.ai.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.revisia.ai.config.AiProperties;
import com.revisia.ai.exception.AiProviderException;
import com.revisia.ai.service.AiQuestion;
import com.revisia.ai.service.ExplanationPrompt;
import com.revisia.ai.service.GenerationPrompt;
import com.revisia.ai.service.PromptFactory;
import com.revisia.ai.service.QuestionOutputParser;
import com.revisia.ai.repository.AiProviderSettingsRepository;
import com.revisia.ai.service.ApiKeyCipher;
import com.revisia.ai.service.ProviderSettingsService;
import com.revisia.ai.service.QuestionOutputValidator;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiProviderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void generatesQuestionsThroughChatCompletions() throws Exception {
        AtomicReference<String> capturedBody = new AtomicReference<>();
        server = server(exchange -> {
            capturedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String content = questionsJson(5);
            String response = objectMapper.writeValueAsString(objectMapper.createObjectNode()
                    .set("choices", objectMapper.createArrayNode().add(
                            objectMapper.createObjectNode().set("message",
                                    objectMapper.createObjectNode().put("content", content))
                    )));
            respond(exchange, 200, response);
        });

        List<AiQuestion> questions = provider().generateQuiz(generationPrompt());

        assertThat(questions).hasSize(5);
        JsonNode body = objectMapper.readTree(capturedBody.get());
        assertThat(body.path("model").asText()).isEqualTo("gpt-test");
        assertThat(body.path("response_format").path("type").asText()).isEqualTo("json_object");
        assertThat(body.path("messages")).hasSize(2);
    }

    @Test
    void streamsExplanationDeltas() throws Exception {
        server = server(exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "text/event-stream");
            exchange.sendResponseHeaders(200, 0);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(("data: " + objectMapper.writeValueAsString(delta("Bonjour ")) + "\n\n")
                        .getBytes(StandardCharsets.UTF_8));
                output.write(("data: " + objectMapper.writeValueAsString(delta("étudiant")) + "\n\n")
                        .getBytes(StandardCharsets.UTF_8));
                output.write("data: [DONE]\n\n".getBytes(StandardCharsets.UTF_8));
            }
        });
        StringBuilder text = new StringBuilder();

        provider().streamExplanation(explanationPrompt(), text::append);

        assertThat(text.toString()).isEqualTo("Bonjour étudiant");
    }

    @Test
    void mapsServerErrorsAsRetryable() throws Exception {
        server = server(exchange -> respond(
                exchange,
                500,
                "{\"error\":{\"message\":\"temporary outage\"}}"
        ));

        assertThatThrownBy(() -> provider().generateQuiz(generationPrompt()))
                .isInstanceOf(AiProviderException.class)
                .satisfies(ex -> assertThat(((AiProviderException) ex).isRetryable()).isTrue())
                .hasMessageContaining("HTTP 500");
    }

    private OpenAiProvider provider() {
        return provider("openai", "test-key");
    }

    private OpenAiProvider provider(String providerMode, String apiKey) {
        AiProperties properties = new AiProperties();
        properties.setProvider(providerMode);
        properties.getOpenai().setApiKey(apiKey);
        properties.getOpenai().setBaseUrl("http://localhost:" + server.getAddress().getPort() + "/v1");
        properties.getOpenai().setModel("gpt-test");
        properties.getOpenai().setTimeoutSeconds(5);
        QuestionOutputParser parser = new QuestionOutputParser(objectMapper, new QuestionOutputValidator());
        AiProviderSettingsRepository repository = mock(AiProviderSettingsRepository.class);
        when(repository.findById(1)).thenReturn(Optional.empty());
        ProviderSettingsService settings = new ProviderSettingsService(
                repository,
                new ApiKeyCipher(properties, "internal-test-secret"),
                properties,
                objectMapper
        );
        return new OpenAiProvider(properties, new PromptFactory(), parser, objectMapper, settings);
    }

    @Test
    void generatesWithoutApiKeyInLocalMode() throws Exception {
        server = server(exchange -> {
            String content = questionsJson(5);
            String response = objectMapper.writeValueAsString(objectMapper.createObjectNode()
                    .set("choices", objectMapper.createArrayNode().add(
                            objectMapper.createObjectNode().set("message",
                                    objectMapper.createObjectNode().put("content", content))
                    )));
            respond(exchange, 200, response);
        });

        List<AiQuestion> questions = provider("local", "").generateQuiz(generationPrompt());

        assertThat(questions).hasSize(5);
    }

    private HttpServer server(com.sun.net.httpserver.HttpHandler handler) throws IOException {
        HttpServer httpServer = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        httpServer.createContext("/v1/chat/completions", handler);
        httpServer.start();
        return httpServer;
    }

    private void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private ObjectNode delta(String content) {
        ObjectNode chunk = objectMapper.createObjectNode();
        chunk.putArray("choices")
                .addObject()
                .putObject("delta")
                .put("content", content);
        return chunk;
    }

    private GenerationPrompt generationPrompt() {
        return new GenerationPrompt(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Réseaux",
                "Le protocole HTTP permet de transférer des documents.",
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
                "Question ?",
                "Mauvaise",
                "Bonne",
                "Explication"
        );
    }

    private String questionsJson(int count) throws IOException {
        ObjectNode root = objectMapper.createObjectNode();
        ArrayNode questions = root.putArray("questions");
        for (int index = 0; index < count; index++) {
            ObjectNode question = questions.addObject();
            question.put("prompt", "Question " + index);
            question.put("explanation", "Explication " + index);
            ArrayNode answers = question.putArray("answers");
            for (int answerIndex = 0; answerIndex < 2; answerIndex++) {
                ObjectNode answer = answers.addObject();
                answer.put("text", "Réponse " + index + "-" + answerIndex);
                answer.put("correct", answerIndex == 0);
                answer.put("position", answerIndex);
            }
        }
        return objectMapper.writeValueAsString(root);
    }
}
