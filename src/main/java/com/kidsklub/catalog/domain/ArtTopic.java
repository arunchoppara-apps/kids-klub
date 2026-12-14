package com.kidsklub.catalog.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "art_topic",
        uniqueConstraints =
                @UniqueConstraint(name = "uk_art_topic_category_key", columnNames = {"category_id", "normalized_key"}))
@Getter
@Setter
public class ArtTopic extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private ArtCategory category;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "normalized_key", nullable = false, length = 200)
    private String normalizedKey;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(name = "age_group", nullable = false, length = 20)
    private AgeGroup ageGroup;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TopicStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TopicSource source;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    private String notes;

    @Column(name = "production_count", nullable = false)
    private int productionCount;

    @Column(name = "last_produced_at")
    private Instant lastProducedAt;

    @OneToMany(mappedBy = "topic", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<TopicKeyword> keywords = new LinkedHashSet<>();
}