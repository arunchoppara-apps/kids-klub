package com.kidsklub.video.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "category_template",
        uniqueConstraints = @UniqueConstraint(name = "uk_category_template", columnNames = {"category_id", "format"}))
@Getter
@Setter
public class CategoryTemplate extends SimpleEntity {

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VideoFormat format;

    @Column(name = "template_id", nullable = false)
    private Long templateId;
}