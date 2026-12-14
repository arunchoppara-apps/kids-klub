package com.kidsklub.video.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "video_asset",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_video_asset_key", columnNames = {"project_id", "project_version", "asset_key"}))
@Getter
@Setter
public class VideoAsset extends BaseEntity {

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "project_version", nullable = false)
    private int projectVersion;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "asset_key", nullable = false, length = 120)
    private String assetKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VideoAssetKind kind;

    @Column(name = "scene_id")
    private Long sceneId;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Column(nullable = false, precision = 6, scale = 3)
    private BigDecimal fps;

    @Column(name = "duration_ms", nullable = false)
    private int durationMs;

    @Column(name = "video_codec", nullable = false, length = 20)
    private String videoCodec;

    @Column(name = "audio_codec", length = 20)
    private String audioCodec;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "media_info_json")
    private String mediaInfoJson;

    @Column(name = "stored_object_id", nullable = false)
    private Long storedObjectId;
}