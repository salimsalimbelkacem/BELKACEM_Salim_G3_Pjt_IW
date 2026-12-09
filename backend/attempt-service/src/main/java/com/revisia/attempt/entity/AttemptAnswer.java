package com.revisia.attempt.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.UUID;

@Entity
@Table(
        name = "attempt_answers",
        schema = "attempt",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_attempt_answers_attempt_question",
                columnNames = {"attempt_id", "question_id"}
        )
)
public class AttemptAnswer {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id", nullable = false)
    private Attempt attempt;

    @Column(name = "question_id", nullable = false)
    private UUID questionId;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, columnDefinition = "text")
    private String prompt;

    @Column(name = "selected_answer_id", nullable = false)
    private UUID selectedAnswerId;

    @Column(name = "selected_answer_text", nullable = false, columnDefinition = "text")
    private String selectedAnswerText;

    @Column(name = "correct_answer_id", nullable = false)
    private UUID correctAnswerId;

    @Column(name = "correct_answer_text", nullable = false, columnDefinition = "text")
    private String correctAnswerText;

    @Column(columnDefinition = "text")
    private String explanation;

    @Column(nullable = false)
    private boolean correct;

    protected AttemptAnswer() {
    }

    public AttemptAnswer(
            UUID id,
            Attempt attempt,
            UUID questionId,
            int position,
            String prompt,
            UUID selectedAnswerId,
            String selectedAnswerText,
            UUID correctAnswerId,
            String correctAnswerText,
            String explanation,
            boolean correct
    ) {
        this.id = id;
        this.attempt = attempt;
        this.questionId = questionId;
        this.position = position;
        this.prompt = prompt;
        this.selectedAnswerId = selectedAnswerId;
        this.selectedAnswerText = selectedAnswerText;
        this.correctAnswerId = correctAnswerId;
        this.correctAnswerText = correctAnswerText;
        this.explanation = explanation;
        this.correct = correct;
    }

    public UUID getId() {
        return id;
    }

    public Attempt getAttempt() {
        return attempt;
    }

    public UUID getQuestionId() {
        return questionId;
    }

    public int getPosition() {
        return position;
    }

    public String getPrompt() {
        return prompt;
    }

    public UUID getSelectedAnswerId() {
        return selectedAnswerId;
    }

    public String getSelectedAnswerText() {
        return selectedAnswerText;
    }

    public UUID getCorrectAnswerId() {
        return correctAnswerId;
    }

    public String getCorrectAnswerText() {
        return correctAnswerText;
    }

    public String getExplanation() {
        return explanation;
    }

    public boolean isCorrect() {
        return correct;
    }
}
