package com.kidsklub.settings.domain;

import com.kidsklub.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "application_configuration")
@Getter
@Setter
public class ApplicationConfiguration extends AuditableEntity {

    @Column(name = "config_key", nullable = false, length = 150, unique = true)
    private String configKey;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "config_value")
    private String configValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "value_type", nullable = false, length = 20)
    private ConfigValueType valueType;

    @Column(nullable = false, length = 40)
    private String category;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private boolean editable = true;
}