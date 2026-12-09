package com.revisia.ai.repository;

import com.revisia.ai.entity.AiAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AiAuditRepository extends JpaRepository<AiAudit, UUID> {
}
