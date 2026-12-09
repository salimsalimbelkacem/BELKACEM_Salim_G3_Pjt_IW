package com.revisia.quiz.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "quizzes", schema = "quiz")
public class Quiz {

    @Id
    private UUID id;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuizStatus status;

    @Column(name = "question_count", nullable = false)
    private int questionCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected Quiz() {
    }

    public Quiz(
            UUID id,
            UUID courseId,
            UUID ownerId,
            String title,
            String description,
            Difficulty difficulty,
            QuizStatus status,
            int questionCount,
            Instant createdAt,
            Instant updatedAt,
            Instant publishedAt
    ) {
        this.id = id;
        this.courseId = courseId;
        this.ownerId = ownerId;
        this.title = title;
        this.description = description;
        this.difficulty = difficulty;
        this.status = status;
        this.questionCount = questionCount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.publishedAt = publishedAt;
    }

    @PrePersist
    void initializeTimestamps() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    public void updateMetadata(String title, String description, Instant now) {
        this.title = title;
        this.description = description;
        this.updatedAt = now;
    }

    public void publish(Instant now) {
        this.status = QuizStatus.PUBLISHED;
        this.publishedAt = now;
        this.updatedAt = now;
    }

    public void setQuestionCount(int questionCount) {
        this.questionCount = questionCount;
        this.updatedAt = Instant.now();
    }

    public void incrementQuestionCount() {
        this.questionCount++;
        this.updatedAt = Instant.now();
    }

    public void decrementQuestionCount() {
        if (questionCount > 0) {
            this.questionCount--;
        }
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getCourseId() {
        return courseId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public QuizStatus getStatus() {
        return status;
    }

    public int getQuestionCount() {
        return questionCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public boolean isPublished() {
        return status == QuizStatus.PUBLISHED;
    }
}
