package com.kidsklub.publishing.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "youtube_quota_usage",
        uniqueConstraints = @UniqueConstraint(name = "uk_yt_quota", columnNames = {"google_project_key", "quota_date"}))
@Getter
@Setter
public class YouTubeQuotaUsage extends SimpleEntity {

    @Column(name = "google_project_key", nullable = false, length = 100)
    private String googleProjectKey = "default";

    @Column(name = "quota_date", nullable = false)
    private LocalDate quotaDate;

    @Column(name = "units_used", nullable = false)
    private int unitsUsed;

    @Column(name = "units_budget", nullable = false)
    private int unitsBudget = 10_000;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;
}