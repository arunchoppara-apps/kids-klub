package com.kidsklub.calendar.domain;

import com.kidsklub.shared.domain.BaseEntity;
import com.kidsklub.video.domain.VideoFormat;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "publishing_rule",
        uniqueConstraints = @UniqueConstraint(name = "uk_publishing_rule_name", columnNames = {"channel_id", "name"}))
@Getter
@Setter
public class PublishingRule extends BaseEntity {

    @Column(name = "channel_id", nullable = false)
    private Long channelId;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VideoFormat format;

    @Column(name = "days_of_week", nullable = false, length = 30)
    private String daysOfWeek;

    @Column(name = "local_time", nullable = false)
    private java.time.LocalTime localTime;

    @Column(name = "auto_fill", nullable = false)
    private boolean autoFill;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "rule", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<PublishingRuleCategory> categories = new ArrayList<>();
}