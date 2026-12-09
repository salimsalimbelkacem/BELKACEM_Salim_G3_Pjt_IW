package com.revisia.ai.service;

import com.revisia.ai.exception.AiOutputException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class QuestionOutputValidator {

    private static final int MIN_QUESTIONS = 5;
    private static final int MAX_QUESTIONS = 20;

    public List<AiQuestion> validate(List<AiQuestion> questions, int expectedCount) {
        if (expectedCount < MIN_QUESTIONS || expectedCount > MAX_QUESTIONS) {
            throw new AiOutputException("Le nombre de questions demandé est invalide");
        }
        if (questions == null || questions.size() != expectedCount) {
            throw new AiOutputException("La génération doit contenir exactement " + expectedCount + " questions");
        }
        List<AiQuestion> normalized = new ArrayList<>(questions.size());
        for (AiQuestion question : questions) {
            if (question == null) {
                throw new AiOutputException("Une question générée est nulle");
            }
            String prompt = normalizeRequired(question.prompt(), 2000, "L'intitulé d'une question est invalide");
            String explanation = normalizeOptional(question.explanation(), 4000);
            List<AiAnswer> answers = validateAnswers(question.answers());
            normalized.add(new AiQuestion(prompt, explanation, answers));
        }
        return normalized;
    }

    private List<AiAnswer> validateAnswers(List<AiAnswer> answers) {
        if (answers == null || answers.size() < 2 || answers.size() > 6) {
            throw new AiOutputException("Chaque question doit contenir entre 2 et 6 réponses");
        }
        long correctCount = answers.stream().filter(answer -> answer != null && answer.correct()).count();
        if (correctCount != 1) {
            throw new AiOutputException("Chaque question doit contenir exactement une réponse correcte");
        }
        Set<String> texts = new HashSet<>();
        List<AiAnswer> normalized = new ArrayList<>(answers.size());
        for (int index = 0; index < answers.size(); index++) {
            AiAnswer answer = answers.get(index);
            if (answer == null) {
                throw new AiOutputException("Une réponse générée est nulle");
            }
            String text = normalizeRequired(answer.text(), 1000, "Le texte d'une réponse est invalide");
            if (!texts.add(text.toLowerCase(Locale.ROOT))) {
                throw new AiOutputException("Les réponses d'une même question doivent être uniques");
            }
            normalized.add(new AiAnswer(text, answer.correct(), index));
        }
        return normalized;
    }

    private String normalizeRequired(String value, int maxLength, String message) {
        if (value == null || value.isBlank()) {
            throw new AiOutputException(message);
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new AiOutputException(message);
        }
        return normalized;
    }

    private String normalizeOptional(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw new AiOutputException("Une explication générée est trop longue");
        }
        return normalized;
    }
}
