package com.kidsklub.thumbnail.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "thumbnail",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_thumbnail_variant", columnNames = {"project_id", "project_version", "variant"}))
@Getter
@Setter
public class Thumbnail extends BaseEntity {

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "project_version", nullable = false)
    private int projectVersion;

    @Column(nullable = false)
    private int variant;

    @Column(nullable = false)
    private boolean selected;

    @Column(length = 60)
    private String headline;

    @Column(name = "template_key", nullable = false, length = 60)
    private String templateKey;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "stored_object_id", nullable = false)
    private Long storedObjectId;
}