package com.kidsklub.audio.domain;

import com.kidsklub.ai.domain.ProviderType;
import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "voice_profile")
@Getter
@Setter
public class VoiceProfile extends BaseEntity {

    @Column(nullable = false, length = 100, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_type", nullable = false, length = 40)
    private ProviderType providerType;

    @Column(name = "voice_id", nullable = false, length = 80)
    private String voiceId;

    @Column(name = "model_override", length = 100)
    private String modelOverride;

    @Column(nullable = false, length = 10)
    private String language = "en-US";

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal speed = BigDecimal.ONE;

    @Column(name = "tone_instructions", length = 1000)
    private String toneInstructions;

    @Column(name = "output_format", nullable = false, length = 10)
    private String outputFormat = "wav";

    @Column(name = "sample_object_id")
    private Long sampleObjectId;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault;

    @Column(nullable = false)
    private boolean active = true;
}