package com.kidsklub.publishing.domain;

import com.kidsklub.shared.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "youtube_channel")
@Getter
@Setter
public class YouTubeChannel extends BaseEntity {

    @Column(name = "youtube_channel_id", nullable = false, length = 64, unique = true)
    private String youtubeChannelId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 100)
    private String handle;

    @Column(name = "thumbnail_url", length = 500)
    private String thumbnailUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "connection_status", nullable = false, length = 30)
    private ConnectionStatus connectionStatus;

    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone = "Asia/Kolkata";

    @Column(name = "default_language", nullable = false, length = 10)
    private String defaultLanguage = "en";

    @Enumerated(EnumType.STRING)
    @Column(name = "default_privacy", nullable = false, length = 20)
    private PrivacyStatus defaultPrivacy = PrivacyStatus.PRIVATE;

    @Column(name = "default_category_id", nullable = false, length = 10)
    private String defaultCategoryId = "27";

    @Column(name = "made_for_kids_default", nullable = false)
    private boolean madeForKidsDefault = true;

    @Column(name = "auto_publish_enabled", nullable = false)
    private boolean autoPublishEnabled;

    @Column(name = "upload_lead_time_minutes", nullable = false)
    private int uploadLeadTimeMinutes = 360;

    @Column(name = "connected_by", length = 100)
    private String connectedBy;

    @Column(name = "connected_at")
    private Instant connectedAt;

    @Column(name = "last_verified_at")
    private Instant lastVerifiedAt;

    @Column(name = "uploads_playlist_id", length = 64)
    private String uploadsPlaylistId;
}