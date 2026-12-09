package com.revisia.quiz.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "quiz_generation_jobs", schema = "quiz")
public class QuizGenerationJob {

    @Id
    private UUID id;

    @Column(name = "quiz_id", nullable = false, unique = true)
    private UUID quizId;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty;

    @Column(name = "question_count", nullable = false)
    private int questionCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GenerationStatus status;

    @Column(length = 1000)
    private String error;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QuizGenerationJob() {
    }

    public QuizGenerationJob(
            UUID id,
            UUID quizId,
            UUID courseId,
            UUID ownerId,
            Difficulty difficulty,
            int questionCount,
            GenerationStatus status,
            String error,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.quizId = quizId;
        this.courseId = courseId;
        this.ownerId = ownerId;
        this.difficulty = difficulty;
        this.questionCount = questionCount;
        this.status = status;
        this.error = error;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void complete(Instant now) {
        this.status = GenerationStatus.COMPLETED;
        this.error = null;
        this.updatedAt = now;
    }

    public void fail(String error, Instant now) {
        this.status = GenerationStatus.FAILED;
        this.error = error;
        this.updatedAt = now;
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

    public UUID getOwnerId() {
        return ownerId;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public GenerationStatus getStatus() {
        return status;
    }

    public String getError() {
        return error;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
