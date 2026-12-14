package com.kidsklub.audio.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "audio_asset",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_audio_asset_key", columnNames = {"project_id", "project_version", "asset_key"}))
@Getter
@Setter
public class AudioAsset extends BaseEntity {

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "project_version", nullable = false)
    private int projectVersion;

    @Column(name = "asset_key", nullable = false, length = 120)
    private String assetKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AudioAssetKind kind;

    @Column(name = "scene_id")
    private Long sceneId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voice_profile_id")
    private VoiceProfile voiceProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "audio_track_id")
    private AudioTrack audioTrack;

    @Column(name = "text_sha256", length = 64)
    private String textSha256;

    @Column(name = "duration_ms", nullable = false)
    private int durationMs;

    @Column(name = "loudness_lufs", precision = 5, scale = 2)
    private BigDecimal loudnessLufs;

    @Column(name = "stored_object_id", nullable = false)
    private Long storedObjectId;

    @Column(name = "ai_usage_log_id")
    private Long aiUsageLogId;
}