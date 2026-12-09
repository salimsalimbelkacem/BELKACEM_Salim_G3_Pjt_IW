package com.revisia.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.revisia.ai.exception.AiOutputException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class QuestionOutputParser {

    private final ObjectMapper objectMapper;
    private final QuestionOutputValidator validator;

    public QuestionOutputParser(ObjectMapper objectMapper, QuestionOutputValidator validator) {
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    public List<AiQuestion> parse(String content, int expectedCount) {
        if (content == null || content.isBlank()) {
            throw new AiOutputException("La réponse de l'IA est vide");
        }
        JsonNode root = readJson(content);
        JsonNode questionsNode = root.isArray() ? root : root.path("questions");
        if (!questionsNode.isArray()) {
            throw new AiOutputException("La réponse de l'IA ne contient pas de tableau questions");
        }
        List<AiQuestion> questions = new ArrayList<>(questionsNode.size());
        for (JsonNode questionNode : questionsNode) {
            String prompt = text(questionNode, "prompt");
            String explanation = text(questionNode, "explanation");
            JsonNode answersNode = questionNode.path("answers");
            if (!answersNode.isArray()) {
                throw new AiOutputException("Une question générée ne contient pas de tableau answers");
            }
            List<AiAnswer> answers = new ArrayList<>(answersNode.size());
            int index = 0;
            for (JsonNode answerNode : answersNode) {
                String answerText = text(answerNode, "text");
                boolean correct = answerNode.path("correct").asBoolean(false);
                int position = answerNode.path("position").asInt(index);
                answers.add(new AiAnswer(answerText, correct, position));
                index++;
            }
            questions.add(new AiQuestion(prompt, explanation, answers));
        }
        return validator.validate(questions, expectedCount);
    }

    private JsonNode readJson(String content) {
        String cleaned = stripCodeFences(content);
        try {
            return objectMapper.readTree(cleaned);
        } catch (Exception ex) {
            throw new AiOutputException("La réponse de l'IA n'est pas un JSON valide", ex);
        }
    }

    private String stripCodeFences(String content) {
        String cleaned = content.trim();
        if (cleaned.startsWith("```")) {
            int firstLineBreak = cleaned.indexOf('\n');
            if (firstLineBreak >= 0) {
                cleaned = cleaned.substring(firstLineBreak + 1);
            }
            int closingFence = cleaned.lastIndexOf("```");
            if (closingFence >= 0) {
                cleaned = cleaned.substring(0, closingFence);
            }
            cleaned = cleaned.trim();
        }
        int firstBrace = cleaned.indexOf('{');
        int lastBrace = cleaned.lastIndexOf('}');
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            cleaned = cleaned.substring(firstBrace, lastBrace + 1);
        }
        return cleaned;
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }
}
