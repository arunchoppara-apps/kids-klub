package com.kidsklub.script.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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
        name = "video_scene",
        uniqueConstraints = @UniqueConstraint(name = "uk_video_scene_order", columnNames = {"script_id", "scene_order"}))
@Getter
@Setter
public class VideoScene extends SimpleEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "script_id", nullable = false)
    private ContentScript script;

    @Column(name = "scene_order", nullable = false)
    private int sceneOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "scene_type", nullable = false, length = 20)
    private SceneType sceneType;

    @Column(nullable = false, length = 150)
    private String title;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(nullable = false)
    private String narration;

    @Column(name = "on_screen_text", length = 200)
    private String onScreenText;

    @Column(name = "target_duration_ms", nullable = false)
    private int targetDurationMs;

    @Column(name = "actual_duration_ms")
    private Integer actualDurationMs;

    @OneToMany(mappedBy = "scene", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stageOrder ASC")
    private List<DrawingStage> drawingStages = new ArrayList<>();
}