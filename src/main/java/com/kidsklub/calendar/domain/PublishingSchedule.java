package com.kidsklub.calendar.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "publishing_schedule")
@Getter
@Setter
public class PublishingSchedule extends BaseEntity {

    @Column(name = "channel_id", nullable = false)
    private Long channelId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id")
    private PublishingRule rule;

    @Column(name = "slot_at", nullable = false)
    private Instant slotAt;

    @Column(name = "upload_at", nullable = false)
    private Instant uploadAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ScheduleStatus status;

    @Column(name = "active_project_guard")
    private Long activeProjectGuard;

    @Column(name = "active_slot_guard", length = 100)
    private String activeSlotGuard;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "youtube_video_ref_id")
    private Long youtubeVideoRefId;

    @Column(name = "failure_reason", length = 2000)
    private String failureReason;
}