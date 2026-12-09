package com.revisia.ai.service;

import java.util.List;

public interface AiProvider {

    String name();

    String model();

    List<AiQuestion> generateQuiz(GenerationPrompt prompt);

    void streamExplanation(ExplanationPrompt prompt, TokenConsumer consumer) throws Exception;
}
