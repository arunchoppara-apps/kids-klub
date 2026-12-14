package com.kidsklub.quality.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "video_quality_report")
@Getter
@Setter
public class VideoQualityReport extends SimpleEntity {

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "public_id", nullable = false, length = 36, updatable = false)
    private UUID publicId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "project_version", nullable = false)
    private int projectVersion;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "video_asset_id")
    private Long videoAssetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "overall_status", nullable = false, length = 30)
    private QualityOverallStatus overallStatus;

    @Column(nullable = false)
    private boolean publishable;

    @Column(length = 1000)
    private String summary;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "report", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<QualityCheckResult> results = new LinkedHashSet<>();
}