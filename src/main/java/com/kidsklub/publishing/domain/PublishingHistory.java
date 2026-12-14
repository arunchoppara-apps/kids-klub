package com.kidsklub.publishing.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "publishing_history")
@Getter
@Setter
public class PublishingHistory extends SimpleEntity {

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "channel_id", nullable = false)
    private Long channelId;

    @Column(name = "youtube_video_ref_id")
    private Long youtubeVideoRefId;

    @Column(name = "schedule_id")
    private Long scheduleId;

    @Column(name = "job_id")
    private Long jobId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private PublishingAction action;

    @Column(nullable = false, length = 20)
    private String status;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "details_json")
    private String detailsJson;

    @Column(nullable = false, length = 100)
    private String actor;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
}