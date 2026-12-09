package com.revisia.ai.provider;

import com.revisia.ai.config.AiProperties;
import com.revisia.ai.service.AiAnswer;
import com.revisia.ai.service.AiQuestion;
import com.revisia.ai.service.ExplanationPrompt;
import com.revisia.ai.service.GenerationPrompt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MockAiProviderTest {

    private static final String COURSE_TEXT = """
            Le protocole HTTP permet de transférer des documents entre un client et un serveur.
            Une adresse IP identifie une machine sur le réseau informatique.
            Le routeur dirige les paquets vers leur destination finale.
            Le pare-feu filtre le trafic indésirable sur le réseau.
            Le serveur DNS traduit les noms de domaine en adresses.
            Le chiffrement protège les données sensibles pendant le transport.
            """;

    private MockAiProvider provider;

    @BeforeEach
    void setUp() {
        AiProperties properties = new AiProperties();
        properties.getMock().setStreamDelayMs(0);
        provider = new MockAiProvider(properties);
    }

    @Test
    void generatesDeterministicClozeQuestions() {
        GenerationPrompt prompt = new GenerationPrompt(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Réseaux",
                COURSE_TEXT,
                "EASY",
                5
        );

        List<AiQuestion> questions = provider.generateQuiz(prompt);

        assertThat(questions).hasSize(5);
        assertThat(questions).allSatisfy(question -> {
            assertThat(question.prompt()).contains("Complétez");
            assertThat(question.answers()).hasSize(4);
            assertThat(question.answers()).filteredOn(AiAnswer::correct).hasSize(1);
            assertThat(question.answers().stream().map(AiAnswer::text).distinct()).hasSize(4);
            assertThat(question.answers().get(0).position()).isZero();
            assertThat(question.answers().get(3).position()).isEqualTo(3);
        });
    }

    @Test
    void streamsExplanationInTokens() throws Exception {
        ExplanationPrompt prompt = new ExplanationPrompt(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Réseaux",
                "Quel protocole transporte les pages web ?",
                "FTP",
                "HTTP",
                "HTTP est le protocole du web."
        );
        StringBuilder text = new StringBuilder();

        provider.streamExplanation(prompt, text::append);

        assertThat(text.toString())
                .contains("HTTP")
                .contains("FTP")
                .contains("HTTP est le protocole du web.");
    }
}
