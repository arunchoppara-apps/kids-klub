package com.kidsklub.video.domain;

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
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "video_project")
@Getter
@Setter
public class VideoProject extends BaseEntity {

    @Column(name = "topic_id")
    private Long topicId;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "channel_id")
    private Long channelId;

    @Enumerated(EnumType.STRING)
    @Column(name = "project_type", nullable = false, length = 20)
    private ProjectType projectType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VideoFormat format;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private VideoTemplate template;

    @Column(name = "voice_profile_id")
    private Long voiceProfileId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProjectStatus status;

    @Column(name = "current_version", nullable = false)
    private int currentVersion;

    @Column(name = "approved_version")
    private Integer approvedVersion;

    @Column(name = "target_duration_sec")
    private Integer targetDurationSec;

    @Column(nullable = false, length = 10)
    private String language = "en-US";

    @Column(name = "working_title", nullable = false, length = 200)
    private String workingTitle;

    @OneToMany(mappedBy = "compilationProject", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<CompilationItem> compilationItems = new ArrayList<>();
}