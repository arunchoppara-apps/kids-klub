package com.kidsklub.video.domain;

import com.kidsklub.shared.domain.SimpleEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "compilation_item",
        uniqueConstraints = {
            @UniqueConstraint(name = "uk_compilation_item_pos", columnNames = {"compilation_project_id", "position"}),
            @UniqueConstraint(
                    name = "uk_compilation_item_src",
                    columnNames = {"compilation_project_id", "source_project_id"})
        })
@Getter
@Setter
public class CompilationItem extends SimpleEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compilation_project_id", nullable = false)
    private VideoProject compilationProject;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_project_id", nullable = false)
    private VideoProject sourceProject;

    @Column(name = "source_version", nullable = false)
    private int sourceVersion;

    @Column(nullable = false)
    private int position;
}