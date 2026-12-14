package com.kidsklub.video.domain;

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
@Table(name = "video_template")
@Getter
@Setter
public class VideoTemplate extends BaseEntity {

    @Column(nullable = false, length = 120, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VideoFormat format;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Column(nullable = false)
    private int fps = 30;

    @Column(name = "min_duration_sec", nullable = false)
    private int minDurationSec;

    @Column(name = "max_duration_sec", nullable = false)
    private int maxDurationSec;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "settings_json", nullable = false)
    private String settingsJson;

    @Column(name = "intro_object_id")
    private Long introObjectId;

    @Column(name = "outro_object_id")
    private Long outroObjectId;

    @Column(name = "watermark_object_id")
    private Long watermarkObjectId;

    @Column(name = "youtube_category_id", nullable = false, length = 10)
    private String youtubeCategoryId = "27";

    @Column(name = "made_for_kids", nullable = false)
    private boolean madeForKids = true;

    @Column(name = "contains_synthetic_media", nullable = false)
    private boolean containsSyntheticMedia;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault;

    @Column(nullable = false)
    private boolean active = true;
}