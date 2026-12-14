package com.kidsklub.ai.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "ai_usage_log")
@Getter
@Setter
public class AiUsageLog extends SimpleEntity {

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "public_id", nullable = false, length = 36, updatable = false)
    private UUID publicId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "provider_config_id")
    private AiProviderConfiguration providerConfiguration;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_type", nullable = false, length = 40)
    private ProviderType providerType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Capability capability;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private AiPurpose purpose;

    @Column(nullable = false, length = 100)
    private String model;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "job_step_id")
    private Long jobStepId;

    @Column(name = "idempotency_key", length = 200)
    private String idempotencyKey;

    @Column(name = "prompt_template_id")
    private Long promptTemplateId;

    @Column(name = "provider_request_id", length = 100)
    private String providerRequestId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AiCallStatus status;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "input_tokens")
    private Integer inputTokens;

    @Column(name = "output_tokens")
    private Integer outputTokens;

    @Column(name = "cached_input_tokens")
    private Integer cachedInputTokens;

    @Column(name = "input_characters")
    private Integer inputCharacters;

    @Column(name = "image_count")
    private Integer imageCount;

    @Column(name = "audio_seconds", precision = 10, scale = 3)
    private BigDecimal audioSeconds;

    @Column(name = "latency_ms")
    private Integer latencyMs;

    @Column(name = "estimated_cost_usd", nullable = false, precision = 12, scale = 6)
    private BigDecimal estimatedCostUsd = BigDecimal.ZERO;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "request_summary")
    private String requestSummary;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "response_body")
    private String responseBody;

    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}