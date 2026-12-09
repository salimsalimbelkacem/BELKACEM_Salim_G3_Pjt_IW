package com.revisia.attempt.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "attempts", schema = "attempt")
public class Attempt {

    @Id
    private UUID id;

    @Column(name = "quiz_id", nullable = false)
    private UUID quizId;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(name = "quiz_owner_id", nullable = false)
    private UUID quizOwnerId;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "quiz_title", nullable = false, length = 200)
    private String quizTitle;

    @Column(name = "total_questions", nullable = false)
    private int totalQuestions;

    @Column(name = "correct_answers", nullable = false)
    private int correctAnswers;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal score;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<AttemptAnswer> answers = new ArrayList<>();

    protected Attempt() {
    }

    public Attempt(
            UUID id,
            UUID quizId,
            UUID courseId,
            UUID quizOwnerId,
            UUID studentId,
            String quizTitle,
            int totalQuestions,
            int correctAnswers,
            BigDecimal score,
            Instant submittedAt
    ) {
        this.id = id;
        this.quizId = quizId;
        this.courseId = courseId;
        this.quizOwnerId = quizOwnerId;
        this.studentId = studentId;
        this.quizTitle = quizTitle;
        this.totalQuestions = totalQuestions;
        this.correctAnswers = correctAnswers;
        this.score = score;
        this.submittedAt = submittedAt;
    }

    public void addAnswer(AttemptAnswer answer) {
        answers.add(answer);
    }

    public UUID getId() {
        return id;
    }

    public UUID getQuizId() {
        return quizId;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public UUID getQuizOwnerId() {
        return quizOwnerId;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public String getQuizTitle() {
        return quizTitle;
    }

    public int getTotalQuestions() {
        return totalQuestions;
    }

    public int getCorrectAnswers() {
        return correctAnswers;
    }

    public BigDecimal getScore() {
        return score;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public List<AttemptAnswer> getAnswers() {
        return answers;
    }
}
