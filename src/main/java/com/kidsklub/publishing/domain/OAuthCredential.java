package com.kidsklub.publishing.domain;

import com.kidsklub.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "oauth_credential")
@Getter
@Setter
public class OAuthCredential extends AuditableEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "channel_id", nullable = false, unique = true)
    private YouTubeChannel channel;

    @Column(nullable = false, length = 20)
    private String provider = "GOOGLE";

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "access_token_enc", nullable = false)
    private String accessTokenEnc;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "refresh_token_enc", nullable = false)
    private String refreshTokenEnc;

    @Column(name = "key_id", nullable = false, length = 20)
    private String keyId;

    @Column(name = "token_type", nullable = false, length = 20)
    private String tokenType = "Bearer";

    @Column(nullable = false, length = 1000)
    private String scopes;

    @Column(name = "access_token_expires_at", nullable = false)
    private Instant accessTokenExpiresAt;

    @Column(name = "last_refreshed_at")
    private Instant lastRefreshedAt;
}