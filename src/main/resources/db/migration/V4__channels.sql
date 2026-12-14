CREATE TABLE youtube_channel (
  id                        BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id                 CHAR(36)     NOT NULL,
  youtube_channel_id        VARCHAR(64)  NOT NULL,
  title                     VARCHAR(200) NOT NULL,
  handle                    VARCHAR(100) NULL,
  thumbnail_url             VARCHAR(500) NULL,
  connection_status         VARCHAR(30)  NOT NULL,  -- CONNECTED, REAUTH_REQUIRED, DISCONNECTED
  time_zone                 VARCHAR(64)  NOT NULL DEFAULT 'Asia/Kolkata',
  default_language          VARCHAR(10)  NOT NULL DEFAULT 'en',
  default_privacy           VARCHAR(20)  NOT NULL DEFAULT 'PRIVATE',
  default_category_id       VARCHAR(10)  NOT NULL DEFAULT '27',
  made_for_kids_default     BOOLEAN      NOT NULL DEFAULT TRUE,
  auto_publish_enabled      BOOLEAN      NOT NULL DEFAULT FALSE,
  upload_lead_time_minutes  INT          NOT NULL DEFAULT 360,
  connected_by              VARCHAR(100) NULL,
  connected_at              DATETIME(6)  NULL,
  last_verified_at          DATETIME(6)  NULL,       -- ChannelHealthJob (channels.list)
  uploads_playlist_id       VARCHAR(64)  NULL,       -- contentDetails.relatedPlaylists.uploads (duplicate-upload check)
  created_at                DATETIME(6)  NOT NULL,
  updated_at                DATETIME(6)  NOT NULL,
  created_by                VARCHAR(100) NULL,
  updated_by                VARCHAR(100) NULL,
  version                   BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_youtube_channel_public_id UNIQUE (public_id),
  CONSTRAINT uk_youtube_channel_ytid UNIQUE (youtube_channel_id)
);

CREATE TABLE oauth_credential (
  id                       BIGINT AUTO_INCREMENT PRIMARY KEY,
  channel_id               BIGINT        NOT NULL,
  provider                 VARCHAR(20)   NOT NULL DEFAULT 'GOOGLE',
  access_token_enc         TEXT          NOT NULL,   -- ADR-025: 'v1:{kid}:{base64(iv|ciphertext|tag)}'
  refresh_token_enc        TEXT          NOT NULL,
  key_id                   VARCHAR(20)   NOT NULL,   -- denormalised active kid, for re-encryption queries
  token_type               VARCHAR(20)   NOT NULL DEFAULT 'Bearer',
  scopes                   VARCHAR(1000) NOT NULL,
  access_token_expires_at  DATETIME(6)   NOT NULL,
  last_refreshed_at        DATETIME(6)   NULL,
  created_at               DATETIME(6)   NOT NULL,
  updated_at               DATETIME(6)   NOT NULL,
  created_by               VARCHAR(100)  NULL,
  updated_by               VARCHAR(100)  NULL,
  version                  BIGINT        NOT NULL DEFAULT 0,
  CONSTRAINT fk_oauth_credential_channel FOREIGN KEY (channel_id) REFERENCES youtube_channel (id),
  CONSTRAINT uk_oauth_credential_channel UNIQUE (channel_id)
);
