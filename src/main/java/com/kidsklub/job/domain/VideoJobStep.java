package com.kidsklub.job.domain;

import com.kidsklub.shared.domain.TimestampedVersionedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "video_job_step",
        uniqueConstraints = @UniqueConstraint(name = "uk_video_job_step_order", columnNames = {"job_id", "step_order"}))
@Getter
@Setter
public class VideoJobStep extends TimestampedVersionedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false)
    private VideoJob job;

    @Enumerated(EnumType.STRING)
    @Column(name = "step_type", nullable = false, length = 40)
    private JobStepType stepType;

    @Column(name = "step_order", nullable = false)
    private int stepOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_class", nullable = false, length = 10)
    private ResourceClass resourceClass;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StepStatus status;

    @Column(nullable = false)
    private int priority = 5;

    @Column(nullable = false)
    private int attempt;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = 3;

    @Column(name = "not_before")
    private Instant notBefore;

    @Column(name = "lease_owner", length = 100)
    private String leaseOwner;

    @Column(name = "lease_expires_at")
    private Instant leaseExpiresAt;

    @Column(name = "heartbeat_at")
    private Instant heartbeatAt;

    @Column(name = "progress_percent", nullable = false)
    private int progressPercent;

    @Column(name = "idempotency_key", length = 200)
    private String idempotencyKey;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "output_summary")
    private String outputSummary;

    @Column(name = "failure_reason", length = 2000)
    private String failureReason;

    @Column(name = "failure_retryable")
    private Boolean failureRetryable;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "duration_ms")
    private Long durationMs;
}