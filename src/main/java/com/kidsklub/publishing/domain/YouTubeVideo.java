package com.kidsklub.publishing.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "youtube_video",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_youtube_video_target",
                columnNames = {"project_id", "project_version", "channel_id"}))
@Getter
@Setter
public class YouTubeVideo extends BaseEntity {

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "project_version", nullable = false)
    private int projectVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "channel_id", nullable = false)
    private YouTubeChannel channel;

    @Column(name = "youtube_video_id", length = 20, unique = true)
    private String youtubeVideoId;

    @Column(nullable = false, length = 100)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "privacy_status", nullable = false, length = 20)
    private PrivacyStatus privacyStatus;

    @Column(name = "publish_at")
    private Instant publishAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "publish_state", nullable = false, length = 30)
    private PublishState publishState;

    @Column(name = "publish_metadata_id")
    private Long publishMetadataId;

    @Column(name = "made_for_kids", nullable = false)
    private boolean madeForKids;

    @Column(name = "contains_synthetic_media", nullable = false)
    private boolean containsSyntheticMedia;

    @Column(name = "processing_status", length = 30)
    private String processingStatus;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "upload_session_uri_enc")
    private String uploadSessionUriEnc;

    @Column(name = "bytes_uploaded", nullable = false)
    private long bytesUploaded;

    @Column(name = "thumbnail_set", nullable = false)
    private boolean thumbnailSet;

    @Column(name = "uploaded_at")
    private Instant uploadedAt;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;
}