package com.revisia.quiz.service;

import com.revisia.quiz.dto.AnswerRequest;
import com.revisia.quiz.entity.Answer;
import com.revisia.quiz.entity.Difficulty;
import com.revisia.quiz.entity.Question;
import com.revisia.quiz.entity.Quiz;
import com.revisia.quiz.entity.QuizStatus;
import com.revisia.quiz.exception.InvalidQuizRequestException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuizQuestionValidatorTest {

    private final QuizQuestionValidator validator = new QuizQuestionValidator();

    @Test
    void normalizesAnswersAndAssignsPositions() {
        List<AnswerDraft> result = validator.normalizeAnswers(List.of(
                new AnswerRequest("  Paris  ", true),
                new AnswerRequest("Lyon", false)
        ));

        assertThat(result).containsExactly(
                new AnswerDraft("Paris", true, 0),
                new AnswerDraft("Lyon", false, 1)
        );
    }

    @Test
    void rejectsMultipleCorrectAnswers() {
        List<AnswerRequest> answers = List.of(
                new AnswerRequest("Paris", true),
                new AnswerRequest("Lyon", true)
        );

        assertThatThrownBy(() -> validator.normalizeAnswers(answers))
                .isInstanceOf(InvalidQuizRequestException.class)
                .hasMessageContaining("exactly one correct answer");
    }

    @Test
    void rejectsDuplicateAnswers() {
        List<AnswerRequest> answers = List.of(
                new AnswerRequest("Paris", true),
                new AnswerRequest(" paris ", false)
        );

        assertThatThrownBy(() -> validator.normalizeAnswers(answers))
                .isInstanceOf(InvalidQuizRequestException.class)
                .hasMessageContaining("unique");
    }

    @Test
    void publishRequiresExactQuestionCount() {
        List<Question> questions = questions(5, true);

        validator.validateForPublish(questions, 5);

        assertThatThrownBy(() -> validator.validateForPublish(questions, 6))
                .isInstanceOf(InvalidQuizRequestException.class)
                .hasMessageContaining("exactly 6");
    }

    @Test
    void publishRejectsQuestionWithoutExactlyOneCorrectAnswer() {
        List<Question> questions = questions(5, false);

        assertThatThrownBy(() -> validator.validateForPublish(questions, 5))
                .isInstanceOf(InvalidQuizRequestException.class)
                .hasMessageContaining("exactly one correct answer");
    }

    private List<Question> questions(int count, boolean correct) {
        Quiz quiz = new Quiz(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Quiz",
                null,
                Difficulty.EASY,
                QuizStatus.DRAFT,
                count,
                Instant.now(),
                Instant.now(),
                null
        );
        List<Question> questions = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            Question question = new Question(
                    UUID.randomUUID(),
                    quiz,
                    "Question " + index,
                    null,
                    index,
                    Instant.now(),
                    Instant.now()
            );
            question.addAnswer(new Answer(UUID.randomUUID(), question, "A", correct, 0));
            question.addAnswer(new Answer(UUID.randomUUID(), question, "B", false, 1));
            questions.add(question);
        }
        return questions;
    }
}
