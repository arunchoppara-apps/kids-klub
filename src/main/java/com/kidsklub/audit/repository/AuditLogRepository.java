package com.kidsklub.audit.repository;

import com.kidsklub.audit.domain.AuditLog;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {

    Page<AuditLog> findByEntityTypeAndEntityPublicId(String entityType, UUID entityPublicId, Pageable pageable);

    List<AuditLog> findByActorAndOccurredAtBetweenOrderByOccurredAtDesc(
            String actor, java.time.Instant from, java.time.Instant to);
}