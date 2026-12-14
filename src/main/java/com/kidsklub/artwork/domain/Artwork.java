package com.kidsklub.artwork.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "artwork",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_artwork_version", columnNames = {"project_id", "project_version", "revision"}))
@Getter
@Setter
public class Artwork extends BaseEntity {

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "project_version", nullable = false)
    private int projectVersion;

    @Column(nullable = false)
    private int revision = 1;

    @Column(name = "script_id", nullable = false)
    private Long scriptId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ArtworkStyle style;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ArtworkSource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ArtworkStatus status;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "plan_json", nullable = false)
    private String planJson;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "validation_report_json")
    private String validationReportJson;

    @Column(name = "stroke_count", nullable = false)
    private int strokeCount;

    @Column(name = "outline_svg_object_id")
    private Long outlineSvgObjectId;

    @Column(name = "coloured_svg_object_id")
    private Long colouredSvgObjectId;

    @Column(name = "preview_png_object_id")
    private Long previewPngObjectId;

    @Column(name = "hero_image_object_id")
    private Long heroImageObjectId;

    @Column(name = "prompt_template_id")
    private Long promptTemplateId;

    @Column(name = "ai_usage_log_id")
    private Long aiUsageLogId;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "artwork", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("drawOrder ASC")
    private List<DrawingPath> paths = new ArrayList<>();
}