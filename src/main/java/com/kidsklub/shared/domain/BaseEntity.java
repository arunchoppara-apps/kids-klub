package com.kidsklub.shared.domain;

import com.kidsklub.shared.id.PublicIds;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@MappedSuperclass
public abstract class BaseEntity extends AuditableEntity {

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "public_id", nullable = false, length = 36, updatable = false)
    private UUID publicId;

    @PrePersist
    void assignPublicId() {
        if (publicId == null) {
            publicId = PublicIds.newUuid();
        }
    }
}