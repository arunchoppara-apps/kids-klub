package com.kidsklub.analytics.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "video_analytics_snapshot",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_vas", columnNames = {"youtube_video_ref_id", "snapshot_date"}))
@Getter
@Setter
public class VideoAnalyticsSnapshot extends SimpleEntity {

    @Column(name = "youtube_video_ref_id", nullable = false)
    private Long youtubeVideoRefId;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    private Long views;

    @Column(name = "estimated_minutes_watched")
    private Long estimatedMinutesWatched;

    @Column(name = "average_view_duration_sec")
    private Integer averageViewDurationSec;

    @Column(name = "average_view_percentage", precision = 6, scale = 2)
    private BigDecimal averageViewPercentage;

    private Long likes;

    @Column(name = "subscribers_gained")
    private Integer subscribersGained;

    @Column(name = "subscribers_lost")
    private Integer subscribersLost;

    private Long impressions;

    @Column(name = "impressions_ctr", precision = 6, scale = 3)
    private BigDecimal impressionsCtr;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "retention_json")
    private String retentionJson;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "metrics_availability_json", nullable = false)
    private String metricsAvailabilityJson;

    @Column(name = "synced_at", nullable = false)
    private Instant syncedAt;
}