package com.kidsklub.script.domain;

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
        name = "content_script",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_content_script_version",
                columnNames = {"project_id", "project_version", "revision"}))
@Getter
@Setter
public class ContentScript extends BaseEntity {

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "project_version", nullable = false)
    private int projectVersion;

    @Column(nullable = false)
    private int revision = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ScriptStatus status;

    @Column(nullable = false, length = 20)
    private String source;

    @Column(nullable = false, length = 10)
    private String language;

    @Column(nullable = false, length = 500)
    private String objective;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "intro_narration", nullable = false)
    private String introNarration;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "outro_narration", nullable = false)
    private String outroNarration;

    @Column(name = "yt_title", nullable = false, length = 100)
    private String ytTitle;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "yt_description", nullable = false)
    private String ytDescription;

    @Column(name = "yt_tags", nullable = false, length = 500)
    private String ytTags;

    @Column(length = 300)
    private String hashtags;

    @Column(name = "thumbnail_headline", length = 60)
    private String thumbnailHeadline;

    @Column(name = "thumbnail_concept", length = 1000)
    private String thumbnailConcept;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "document_json", nullable = false)
    private String documentJson;

    @Column(name = "prompt_template_id")
    private Long promptTemplateId;

    @Column(name = "ai_usage_log_id")
    private Long aiUsageLogId;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "script", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sceneOrder ASC")
    private List<VideoScene> scenes = new ArrayList<>();
}