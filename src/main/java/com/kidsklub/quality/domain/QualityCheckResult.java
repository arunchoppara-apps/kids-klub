package com.kidsklub.quality.domain;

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
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "quality_check_result",
        uniqueConstraints = @UniqueConstraint(name = "uk_qcr_code", columnNames = {"report_id", "check_code"}))
@Getter
@Setter
public class QualityCheckResult extends SimpleEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "report_id", nullable = false)
    private VideoQualityReport report;

    @Column(name = "check_code", nullable = false, length = 60)
    private String checkCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CheckSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CheckStatus status;

    @Column(name = "measured_value", length = 200)
    private String measuredValue;

    @Column(name = "expected_value", length = 200)
    private String expectedValue;

    @Column(length = 1000)
    private String message;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "details_json")
    private String detailsJson;
}