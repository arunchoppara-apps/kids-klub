package com.kidsklub.script.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "drawing_stage",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_drawing_stage_order", columnNames = {"scene_id", "stage_order"}))
@Getter
@Setter
public class DrawingStage extends SimpleEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scene_id", nullable = false)
    private VideoScene scene;

    @Column(name = "stage_order", nullable = false)
    private int stageOrder;

    @Column(name = "stage_key", nullable = false, length = 60)
    private String stageKey;

    @Column(nullable = false, length = 500)
    private String instruction;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal weight = BigDecimal.ONE;
}