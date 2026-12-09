package com.revisia.ai.service;

import com.revisia.ai.entity.AiAudit;
import com.revisia.ai.entity.AiAuditStatus;
import com.revisia.ai.entity.AiOperation;
import com.revisia.ai.repository.AiAuditRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class AiAuditService {

    private static final Logger log = LoggerFactory.getLogger(AiAuditService.class);

    private final AiAuditRepository auditRepository;

    public AiAuditService(AiAuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    public void generationSuccess(
            UUID jobId,
            UUID quizId,
            String provider,
            String model,
            int questionCount,
            long latencyMs
    ) {
        save(new AiAudit(
                UUID.randomUUID(),
                AiOperation.GENERATION,
                jobId,
                quizId,
                provider,
                model,
                AiAuditStatus.SUCCESS,
                questionCount,
                null,
                latencyMs,
                null,
                Instant.now()
        ));
    }

    public void generationFallback(
            UUID jobId,
            UUID quizId,
            String provider,
            String model,
            int questionCount,
            long latencyMs,
            String reason
    ) {
        save(new AiAudit(
                UUID.randomUUID(),
                AiOperation.GENERATION,
                jobId,
                quizId,
                provider,
                model,
                AiAuditStatus.FALLBACK,
                questionCount,
                null,
                latencyMs,
                sanitize(reason),
                Instant.now()
        ));
    }

    public void generationFailure(UUID jobId, UUID quizId, String reason, long latencyMs) {
        save(new AiAudit(
                UUID.randomUUID(),
                AiOperation.GENERATION,
                jobId,
                quizId,
                null,
                null,
                AiAuditStatus.FAILED,
                null,
                null,
                latencyMs,
                sanitize(reason),
                Instant.now()
        ));
    }

    public void explanationSuccess(
            UUID attemptId,
            UUID quizId,
            String provider,
            String model,
            int tokenCount,
            long latencyMs
    ) {
        save(new AiAudit(
                UUID.randomUUID(),
                AiOperation.EXPLANATION,
                attemptId,
                quizId,
                provider,
                model,
                AiAuditStatus.SUCCESS,
                null,
                tokenCount,
                latencyMs,
                null,
                Instant.now()
        ));
    }

    public void explanationFallback(
            UUID attemptId,
            UUID quizId,
            String provider,
            String model,
            int tokenCount,
            long latencyMs,
            String reason
    ) {
        save(new AiAudit(
                UUID.randomUUID(),
                AiOperation.EXPLANATION,
                attemptId,
                quizId,
                provider,
                model,
                AiAuditStatus.FALLBACK,
                null,
                tokenCount,
                latencyMs,
                sanitize(reason),
                Instant.now()
        ));
    }

    public void explanationFailure(UUID attemptId, UUID quizId, String reason, long latencyMs) {
        save(new AiAudit(
                UUID.randomUUID(),
                AiOperation.EXPLANATION,
                attemptId,
                quizId,
                null,
                null,
                AiAuditStatus.FAILED,
                null,
                null,
                latencyMs,
                sanitize(reason),
                Instant.now()
        ));
    }

    private void save(AiAudit audit) {
        try {
            auditRepository.save(audit);
        } catch (RuntimeException ex) {
            log.error("Could not persist AI audit for {}", audit.getReferenceId(), ex);
        }
    }

    private String sanitize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        return normalized.length() <= 1000 ? normalized : normalized.substring(0, 1000);
    }
}
