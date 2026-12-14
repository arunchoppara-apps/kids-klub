package com.kidsklub.artwork.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "drawing_path",
        uniqueConstraints = {
            @UniqueConstraint(name = "uk_drawing_path_order", columnNames = {"artwork_id", "draw_order"}),
            @UniqueConstraint(name = "uk_drawing_path_key", columnNames = {"artwork_id", "stroke_key"})
        })
@Getter
@Setter
public class DrawingPath extends SimpleEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "artwork_id", nullable = false)
    private Artwork artwork;

    @Column(name = "drawing_stage_id")
    private Long drawingStageId;

    @Column(name = "stage_key", nullable = false, length = 60)
    private String stageKey;

    @Column(name = "stroke_key", nullable = false, length = 60)
    private String strokeKey;

    @Column(name = "draw_order", nullable = false)
    private int drawOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "primitive_type", nullable = false, length = 20)
    private PrimitiveType primitiveType;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "path_data", nullable = false)
    private String pathData;

    @Column(name = "stroke_color", nullable = false, length = 7)
    private String strokeColor;

    @Column(name = "stroke_width", nullable = false, precision = 6, scale = 2)
    private BigDecimal strokeWidth;

    @Column(name = "fill_color", length = 7)
    private String fillColor;

    @Column(name = "fill_order")
    private Integer fillOrder;

    @Column(name = "length_px", nullable = false, precision = 10, scale = 2)
    private BigDecimal lengthPx;

    @Column(nullable = false, length = 60)
    private String bbox;
}