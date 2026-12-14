package com.kidsklub.ai.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "ai_provider_configuration")
@Getter
@Setter
public class AiProviderConfiguration extends BaseEntity {

    @Column(nullable = false, length = 100, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_type", nullable = false, length = 40)
    private ProviderType providerType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Capability capability;

    @Column(name = "base_url", length = 255)
    private String baseUrl;

    @Column(nullable = false, length = 100)
    private String model;

    @Column(name = "api_key_ref", length = 100)
    private String apiKeyRef;

    @Column(name = "organization_ref", length = 100)
    private String organizationRef;

    @Column(name = "timeout_seconds", nullable = false)
    private int timeoutSeconds = 120;

    @Column(name = "max_retries", nullable = false)
    private int maxRetries = 3;

    @Column(nullable = false)
    private int priority = 100;

    @Column(nullable = false)
    private boolean enabled = true;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "settings_json")
    private String settingsJson;
}