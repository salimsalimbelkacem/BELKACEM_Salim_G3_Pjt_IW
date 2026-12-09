package com.revisia.ai.provider;

import com.revisia.ai.config.AiProperties;
import com.revisia.ai.service.AiAnswer;
import com.revisia.ai.service.AiProvider;
import com.revisia.ai.service.AiQuestion;
import com.revisia.ai.service.ExplanationPrompt;
import com.revisia.ai.service.GenerationPrompt;
import com.revisia.ai.service.TokenConsumer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MockAiProvider implements AiProvider {

    private static final Pattern TERM_PATTERN = Pattern.compile("[\\p{L}][\\p{L}-]{4,}");
    private static final List<String> FALLBACK_DISTRACTORS = List.of(
            "Aucune de ces réponses",
            "Toutes ces réponses",
            "Notion absente du cours"
    );

    private final AiProperties properties;

    public MockAiProvider(AiProperties properties) {
        this.properties = properties;
    }

    @Override
    public String name() {
        return "mock";
    }

    @Override
    public String model() {
        return "revisia-mock-v1";
    }

    @Override
    public List<AiQuestion> generateQuiz(GenerationPrompt prompt) {
        List<String> sentences = extractSentences(prompt.courseText());
        if (sentences.isEmpty()) {
            throw new IllegalStateException("Le cours ne contient pas assez de texte pour générer un quiz");
        }
        List<String> terms = collectTerms(sentences);
        Set<String> usedTerms = new LinkedHashSet<>();
        List<AiQuestion> questions = new ArrayList<>(prompt.questionCount());
        int sentenceIndex = 0;
        while (questions.size() < prompt.questionCount()) {
            String sentence = sentences.get(sentenceIndex % sentences.size());
            String term = pickTerm(sentence, terms, usedTerms);
            if (term == null) {
                sentenceIndex++;
                if (sentenceIndex > sentences.size() * 4) {
                    break;
                }
                continue;
            }
            usedTerms.add(term.toLowerCase(Locale.ROOT));
            questions.add(buildQuestion(sentence, term, terms, questions.size()));
            sentenceIndex++;
        }
        if (questions.size() < prompt.questionCount()) {
            throw new IllegalStateException("Le cours ne contient pas assez de notions distinctes pour générer un quiz");
        }
        return questions;
    }

    @Override
    public void streamExplanation(ExplanationPrompt prompt, TokenConsumer consumer) throws Exception {
        StringBuilder explanation = new StringBuilder();
        explanation.append("La réponse correcte est « ").append(prompt.correctAnswer()).append(" ». ");
        if (prompt.explanation() != null && !prompt.explanation().isBlank()) {
            explanation.append(prompt.explanation()).append(' ');
        }
        explanation.append("Votre réponse « ").append(prompt.selectedAnswer()).append(" » ne correspond pas à cette notion. ");
        explanation.append("Relisez la question et comparez votre choix avec la réponse attendue pour retenir la bonne notion.");
        String text = explanation.toString();
        for (String token : text.split("(?<= )")) {
            consumer.accept(token);
            if (properties.getMock().getStreamDelayMs() > 0) {
                Thread.sleep(properties.getMock().getStreamDelayMs());
            }
        }
    }

    private AiQuestion buildQuestion(String sentence, String term, List<String> terms, int questionIndex) {
        String blanked = sentence.replaceFirst(
                "(?i)\\b" + Pattern.quote(term) + "\\b",
                "________"
        );
        String prompt = "Complétez la phrase issue du cours : « " + trim(blanked, 300) + " »";
        String explanation = "D'après le cours, le terme attendu est « " + term + " ».";
        List<String> distractors = pickDistractors(term, terms, questionIndex);
        int correctPosition = (questionIndex + 1) % 4;
        List<AiAnswer> answers = new ArrayList<>(4);
        int distractorIndex = 0;
        for (int position = 0; position < 4; position++) {
            if (position == correctPosition) {
                answers.add(new AiAnswer(term, true, position));
            } else {
                answers.add(new AiAnswer(distractors.get(distractorIndex), false, position));
                distractorIndex++;
            }
        }
        return new AiQuestion(prompt, explanation, answers);
    }

    private List<String> pickDistractors(String correct, List<String> terms, int questionIndex) {
        List<String> distractors = new ArrayList<>(3);
        Set<String> seen = new LinkedHashSet<>();
        seen.add(correct.toLowerCase(Locale.ROOT));
        int start = terms.isEmpty() ? 0 : Math.abs((questionIndex * 7) % terms.size());
        for (int offset = 0; offset < terms.size() && distractors.size() < 3; offset++) {
            String candidate = terms.get((start + offset) % terms.size());
            if (seen.add(candidate.toLowerCase(Locale.ROOT))) {
                distractors.add(candidate);
            }
        }
        int fallbackIndex = 0;
        while (distractors.size() < 3 && fallbackIndex < FALLBACK_DISTRACTORS.size()) {
            String candidate = FALLBACK_DISTRACTORS.get(fallbackIndex++);
            if (seen.add(candidate.toLowerCase(Locale.ROOT))) {
                distractors.add(candidate);
            }
        }
        return distractors;
    }

    private String pickTerm(String sentence, List<String> terms, Set<String> usedTerms) {
        Matcher matcher = TERM_PATTERN.matcher(sentence);
        String firstCandidate = null;
        while (matcher.find()) {
            String candidate = matcher.group();
            String key = candidate.toLowerCase(Locale.ROOT);
            if (usedTerms.contains(key)) {
                continue;
            }
            if (firstCandidate == null) {
                firstCandidate = candidate;
            }
            if (sentence.indexOf(candidate) == sentence.lastIndexOf(candidate)) {
                return candidate;
            }
        }
        if (firstCandidate != null) {
            return firstCandidate;
        }
        return terms.stream()
                .filter(term -> !usedTerms.contains(term.toLowerCase(Locale.ROOT)))
                .findFirst()
                .orElse(null);
    }

    private List<String> extractSentences(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        List<String> sentences = new ArrayList<>();
        for (String candidate : normalized.split("(?<=[.!?])\\s+")) {
            String sentence = candidate.trim();
            if (sentence.length() >= 20 && sentence.length() <= 500) {
                sentences.add(sentence);
            }
        }
        if (sentences.size() < 4 && normalized.length() > 20) {
            String[] words = normalized.split(" ");
            for (int start = 0; start + 25 <= words.length; start += 25) {
                StringBuilder chunk = new StringBuilder();
                for (int index = start; index < Math.min(start + 50, words.length); index++) {
                    if (chunk.length() > 0) {
                        chunk.append(' ');
                    }
                    chunk.append(words[index]);
                }
                if (chunk.length() > 0) {
                    sentences.add(trim(chunk.toString(), 500));
                }
            }
        }
        return sentences.stream().distinct().toList();
    }

    private List<String> collectTerms(List<String> sentences) {
        Set<String> terms = new LinkedHashSet<>();
        for (String sentence : sentences) {
            Matcher matcher = TERM_PATTERN.matcher(sentence);
            while (matcher.find()) {
                terms.add(matcher.group());
            }
        }
        return new ArrayList<>(terms);
    }

    private String trim(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
