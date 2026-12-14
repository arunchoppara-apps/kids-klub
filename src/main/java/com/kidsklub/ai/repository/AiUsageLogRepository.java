package com.kidsklub.ai.repository;

import com.kidsklub.ai.domain.AiCallStatus;
import com.kidsklub.ai.domain.AiUsageLog;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiUsageLogRepository extends JpaRepository<AiUsageLog, Long> {

    Optional<AiUsageLog> findByIdempotencyKeyAndStatus(String idempotencyKey, AiCallStatus status);

    @Query("select coalesce(sum(a.estimatedCostUsd), 0) from AiUsageLog a where a.createdAt >= :from and a.createdAt < :to")
    BigDecimal sumEstimatedCostUsdBetween(@Param("from") Instant from, @Param("to") Instant to);
}