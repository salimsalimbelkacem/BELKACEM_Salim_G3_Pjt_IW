package com.revisia.quiz.service;

import com.revisia.quiz.dto.AnswerRequest;
import com.revisia.quiz.entity.Answer;
import com.revisia.quiz.entity.Question;
import com.revisia.quiz.exception.InvalidQuizRequestException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class QuizQuestionValidator {

    public void validateQuestionPayload(String prompt, String explanation, List<AnswerRequest> answers) {
        validatePromptAndExplanation(prompt, explanation);
        validateAnswers(answers);
    }

    public List<AnswerDraft> normalizeAnswers(List<AnswerRequest> answers) {
        validateAnswers(answers);
        List<AnswerDraft> drafts = new ArrayList<>(answers.size());
        for (int index = 0; index < answers.size(); index++) {
            AnswerRequest answer = answers.get(index);
            drafts.add(new AnswerDraft(answer.text().trim(), answer.correct(), index));
        }
        return drafts;
    }

    public void validateForPublish(List<Question> questions, int expectedCount) {
        if (questions.size() < 5 || questions.size() > 20) {
            throw new InvalidQuizRequestException("A quiz must contain between 5 and 20 questions before publication");
        }
        if (questions.size() != expectedCount) {
            throw new InvalidQuizRequestException(
                    "A quiz must contain exactly " + expectedCount + " questions before publication"
            );
        }
        Set<Integer> positions = new HashSet<>();
        for (Question question : questions) {
            if (!positions.add(question.getPosition())) {
                throw new InvalidQuizRequestException("Question positions must be unique");
            }
            validateStoredQuestion(question);
        }
    }

    private void validateStoredQuestion(Question question) {
        String prompt = question.getPrompt();
        if (prompt == null || prompt.isBlank()) {
            throw new InvalidQuizRequestException("Every question must have a prompt before publication");
        }
        if (prompt.length() > 2000) {
            throw new InvalidQuizRequestException("Question prompts must be at most 2000 characters");
        }
        List<Answer> answers = question.getAnswers();
        if (answers.size() < 2 || answers.size() > 6) {
            throw new InvalidQuizRequestException("Every question must have between 2 and 6 answers");
        }
        long correctCount = answers.stream().filter(Answer::isCorrect).count();
        if (correctCount != 1) {
            throw new InvalidQuizRequestException("Every question must have exactly one correct answer");
        }
        Set<String> normalized = new HashSet<>();
        for (Answer answer : answers) {
            if (answer.getText() == null || answer.getText().isBlank()) {
                throw new InvalidQuizRequestException("Answer text must not be blank");
            }
            String key = answer.getText().trim().toLowerCase(Locale.ROOT);
            if (!normalized.add(key)) {
                throw new InvalidQuizRequestException("Answers within a question must be unique");
            }
        }
    }

    private void validatePromptAndExplanation(String prompt, String explanation) {
        if (prompt == null || prompt.isBlank()) {
            throw new InvalidQuizRequestException("Question prompt must not be blank");
        }
        if (prompt.trim().length() > 2000) {
            throw new InvalidQuizRequestException("Question prompt must be at most 2000 characters");
        }
        if (explanation != null && explanation.trim().length() > 4000) {
            throw new InvalidQuizRequestException("Explanation must be at most 4000 characters");
        }
    }

    private void validateAnswers(List<AnswerRequest> answers) {
        if (answers == null || answers.size() < 2 || answers.size() > 6) {
            throw new InvalidQuizRequestException("A question must have between 2 and 6 answers");
        }
        long correctCount = answers.stream().filter(AnswerRequest::correct).count();
        if (correctCount != 1) {
            throw new InvalidQuizRequestException("A question must have exactly one correct answer");
        }
        Set<String> normalized = new HashSet<>();
        for (AnswerRequest answer : answers) {
            if (answer == null || answer.text() == null || answer.text().isBlank()) {
                throw new InvalidQuizRequestException("Answer text must not be blank");
            }
            String text = answer.text().trim();
            if (text.length() > 1000) {
                throw new InvalidQuizRequestException("Answer text must be at most 1000 characters");
            }
            if (!normalized.add(text.toLowerCase(Locale.ROOT))) {
                throw new InvalidQuizRequestException("Answers within a question must be unique");
            }
        }
    }
}
