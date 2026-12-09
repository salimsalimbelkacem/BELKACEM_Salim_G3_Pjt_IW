package com.revisia.ai.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_audits", schema = "ai")
public class AiAudit {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AiOperation operation;

    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(name = "quiz_id")
    private UUID quizId;

    @Column(length = 40)
    private String provider;

    @Column(length = 100)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiAuditStatus status;

    @Column(name = "question_count")
    private Integer questionCount;

    @Column(name = "token_count")
    private Integer tokenCount;

    @Column(name = "latency_ms", nullable = false)
    private long latencyMs;

    @Column(length = 1000)
    private String error;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AiAudit() {
    }

    public AiAudit(
            UUID id,
            AiOperation operation,
            UUID referenceId,
            UUID quizId,
            String provider,
            String model,
            AiAuditStatus status,
            Integer questionCount,
            Integer tokenCount,
            long latencyMs,
            String error,
            Instant createdAt
    ) {
        this.id = id;
        this.operation = operation;
        this.referenceId = referenceId;
        this.quizId = quizId;
        this.provider = provider;
        this.model = model;
        this.status = status;
        this.questionCount = questionCount;
        this.tokenCount = tokenCount;
        this.latencyMs = latencyMs;
        this.error = error;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public AiOperation getOperation() {
        return operation;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public UUID getQuizId() {
        return quizId;
    }

    public String getProvider() {
        return provider;
    }

    public String getModel() {
        return model;
    }

    public AiAuditStatus getStatus() {
        return status;
    }

    public Integer getQuestionCount() {
        return questionCount;
    }

    public Integer getTokenCount() {
        return tokenCount;
    }

    public long getLatencyMs() {
        return latencyMs;
    }

    public String getError() {
        return error;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
