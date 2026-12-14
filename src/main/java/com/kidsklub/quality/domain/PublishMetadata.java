package com.kidsklub.quality.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "publish_metadata",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_publish_metadata_version", columnNames = {"project_id", "project_version"}))
@Getter
@Setter
public class PublishMetadata extends BaseEntity {

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "project_version", nullable = false)
    private int projectVersion;

    @Column(nullable = false, length = 100)
    private String title;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(nullable = false)
    private String description;

    @Column(nullable = false, length = 500)
    private String tags;

    @Column(name = "category_id", nullable = false, length = 10)
    private String categoryId;

    @Column(nullable = false, length = 10)
    private String language;

    @Column(name = "made_for_kids", nullable = false)
    private boolean madeForKids;

    @Column(name = "contains_synthetic_media", nullable = false)
    private boolean containsSyntheticMedia;

    @Column(nullable = false)
    private boolean edited;

    @Column(name = "frozen_at")
    private Instant frozenAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approval_decision_id")
    private ApprovalDecision approvalDecision;
}