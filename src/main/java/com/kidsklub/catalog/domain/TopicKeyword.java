package com.kidsklub.catalog.domain;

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
        name = "topic_keyword",
        uniqueConstraints = @UniqueConstraint(name = "uk_topic_keyword", columnNames = {"topic_id", "keyword"}))
@Getter
@Setter
public class TopicKeyword extends SimpleEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id", nullable = false)
    private ArtTopic topic;

    @Column(nullable = false, length = 80)
    private String keyword;
}