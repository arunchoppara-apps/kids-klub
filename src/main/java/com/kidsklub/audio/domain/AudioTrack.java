package com.kidsklub.audio.domain;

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
@Table(name = "audio_track")
@Getter
@Setter
public class AudioTrack extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AudioTrackKind kind;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 40)
    private String mood;

    @Column(name = "duration_ms", nullable = false)
    private int durationMs;

    @Column(name = "stored_object_id", nullable = false)
    private Long storedObjectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "licence_type", nullable = false, length = 40)
    private LicenceType licenceType;

    @Column(name = "licence_source", nullable = false, length = 255)
    private String licenceSource;

    @Column(name = "licence_url", length = 500)
    private String licenceUrl;

    @Column(name = "attribution_required", nullable = false)
    private boolean attributionRequired;

    @Column(name = "attribution_text", length = 500)
    private String attributionText;

    @Column(name = "licence_proof_object_id")
    private Long licenceProofObjectId;

    @Column(name = "licence_expires_at")
    private Instant licenceExpiresAt;

    @Column(nullable = false)
    private boolean active = true;
}