package com.kidsklub.ai.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "prompt_template",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_prompt_template_key_version", columnNames = {"template_key", "template_version"}))
@Getter
@Setter
public class PromptTemplate extends BaseEntity {

    @Column(name = "template_key", nullable = false, length = 80)
    private String templateKey;

    @Column(name = "template_version", nullable = false)
    private int templateVersion;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(nullable = false)
    private String content;

    @Column(name = "schema_ref", length = 120)
    private String schemaRef;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private boolean active;
}