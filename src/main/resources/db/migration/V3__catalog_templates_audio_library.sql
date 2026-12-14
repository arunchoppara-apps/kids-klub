CREATE TABLE art_category (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id        CHAR(36)      NOT NULL,
  parent_id        BIGINT        NULL,
  name             VARCHAR(100)  NOT NULL,
  slug             VARCHAR(120)  NOT NULL,
  description      VARCHAR(1000) NULL,
  content_type     VARCHAR(40)   NOT NULL DEFAULT 'DRAWING',  -- DRAWING, COLOURING, CRAFT, ALPHABET, NUMBER
  prompt_guidance  TEXT          NULL,
  icon             VARCHAR(60)   NULL,            -- bootstrap icon name
  display_order    INT           NOT NULL DEFAULT 0,
  active           BOOLEAN       NOT NULL DEFAULT TRUE,
  created_at       DATETIME(6)   NOT NULL,
  updated_at       DATETIME(6)   NOT NULL,
  created_by       VARCHAR(100)  NULL,
  updated_by       VARCHAR(100)  NULL,
  version          BIGINT        NOT NULL DEFAULT 0,
  CONSTRAINT uk_art_category_public_id UNIQUE (public_id),
  CONSTRAINT uk_art_category_slug UNIQUE (slug),
  CONSTRAINT uk_art_category_parent_name UNIQUE (parent_id, name),
  CONSTRAINT fk_art_category_parent FOREIGN KEY (parent_id) REFERENCES art_category (id)
);
CREATE INDEX idx_art_category_active ON art_category (active, display_order);

CREATE TABLE art_topic (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id         CHAR(36)     NOT NULL,
  category_id       BIGINT       NOT NULL,
  title             VARCHAR(200) NOT NULL,
  normalized_key    VARCHAR(200) NOT NULL,
  description       TEXT         NULL,
  difficulty        VARCHAR(20)  NOT NULL,        -- EASY, MEDIUM, HARD
  age_group         VARCHAR(20)  NOT NULL,        -- AGE_3_5, AGE_6_8, AGE_9_12
  status            VARCHAR(30)  NOT NULL,        -- IDEA, READY, IN_PRODUCTION, PRODUCED, PUBLISHED, ARCHIVED
  source            VARCHAR(20)  NOT NULL,        -- MANUAL, AI_SUGGESTED, CSV_IMPORT
  notes             TEXT         NULL,
  production_count  INT          NOT NULL DEFAULT 0,
  last_produced_at  DATETIME(6)  NULL,
  created_at        DATETIME(6)  NOT NULL,
  updated_at        DATETIME(6)  NOT NULL,
  created_by        VARCHAR(100) NULL,
  updated_by        VARCHAR(100) NULL,
  version           BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_art_topic_public_id UNIQUE (public_id),
  CONSTRAINT uk_art_topic_category_key UNIQUE (category_id, normalized_key),
  CONSTRAINT fk_art_topic_category FOREIGN KEY (category_id) REFERENCES art_category (id)
);
CREATE INDEX idx_art_topic_status ON art_topic (status, updated_at);
CREATE INDEX idx_art_topic_category_status ON art_topic (category_id, status);
CREATE INDEX idx_art_topic_title ON art_topic (title);

CREATE TABLE topic_keyword (
  id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  topic_id  BIGINT      NOT NULL,
  keyword   VARCHAR(80) NOT NULL,
  CONSTRAINT fk_topic_keyword_topic FOREIGN KEY (topic_id) REFERENCES art_topic (id),
  CONSTRAINT uk_topic_keyword UNIQUE (topic_id, keyword)
);
CREATE INDEX idx_topic_keyword_keyword ON topic_keyword (keyword);

CREATE TABLE video_template (
  id                        BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id                 CHAR(36)     NOT NULL,
  name                      VARCHAR(120) NOT NULL,
  format                    VARCHAR(20)  NOT NULL,   -- SHORT, STANDARD, COMPILATION
  width                     INT          NOT NULL,
  height                    INT          NOT NULL,
  fps                       INT          NOT NULL DEFAULT 30,
  min_duration_sec          INT          NOT NULL,
  max_duration_sec          INT          NOT NULL,
  settings_json             LONGTEXT     NOT NULL,   -- encoding, pacing, colours, fonts, overlays, transitions (schema-validated)
  intro_object_id           BIGINT       NULL,
  outro_object_id           BIGINT       NULL,
  watermark_object_id       BIGINT       NULL,
  youtube_category_id       VARCHAR(10)  NOT NULL DEFAULT '27',
  made_for_kids             BOOLEAN      NOT NULL DEFAULT TRUE,
  contains_synthetic_media  BOOLEAN      NOT NULL DEFAULT FALSE,
  is_default                BOOLEAN      NOT NULL DEFAULT FALSE,
  active                    BOOLEAN      NOT NULL DEFAULT TRUE,
  created_at                DATETIME(6)  NOT NULL,
  updated_at                DATETIME(6)  NOT NULL,
  created_by                VARCHAR(100) NULL,
  updated_by                VARCHAR(100) NULL,
  version                   BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_video_template_public_id UNIQUE (public_id),
  CONSTRAINT uk_video_template_name UNIQUE (name),
  CONSTRAINT fk_video_template_intro FOREIGN KEY (intro_object_id) REFERENCES stored_object (id),
  CONSTRAINT fk_video_template_outro FOREIGN KEY (outro_object_id) REFERENCES stored_object (id),
  CONSTRAINT fk_video_template_watermark FOREIGN KEY (watermark_object_id) REFERENCES stored_object (id)
);
CREATE INDEX idx_video_template_format ON video_template (format, active);

CREATE TABLE category_template (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  category_id  BIGINT      NOT NULL,
  format       VARCHAR(20) NOT NULL,
  template_id  BIGINT      NOT NULL,
  CONSTRAINT fk_category_template_category FOREIGN KEY (category_id) REFERENCES art_category (id),
  CONSTRAINT fk_category_template_template FOREIGN KEY (template_id) REFERENCES video_template (id),
  CONSTRAINT uk_category_template UNIQUE (category_id, format)
);

CREATE TABLE voice_profile (
  id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id          CHAR(36)      NOT NULL,
  name               VARCHAR(100)  NOT NULL,
  provider_type      VARCHAR(40)   NOT NULL,
  voice_id           VARCHAR(80)   NOT NULL,       -- e.g. 'coral'
  model_override     VARCHAR(100)  NULL,
  language           VARCHAR(10)   NOT NULL DEFAULT 'en-US',
  speed              DECIMAL(4,2)  NOT NULL DEFAULT 1.00,
  tone_instructions  VARCHAR(1000) NULL,
  output_format      VARCHAR(10)   NOT NULL DEFAULT 'wav',
  sample_object_id   BIGINT        NULL,
  is_default         BOOLEAN       NOT NULL DEFAULT FALSE,
  active             BOOLEAN       NOT NULL DEFAULT TRUE,
  created_at         DATETIME(6)   NOT NULL,
  updated_at         DATETIME(6)   NOT NULL,
  created_by         VARCHAR(100)  NULL,
  updated_by         VARCHAR(100)  NULL,
  version            BIGINT        NOT NULL DEFAULT 0,
  CONSTRAINT uk_voice_profile_public_id UNIQUE (public_id),
  CONSTRAINT uk_voice_profile_name UNIQUE (name),
  CONSTRAINT fk_voice_profile_sample FOREIGN KEY (sample_object_id) REFERENCES stored_object (id)
);

CREATE TABLE audio_track (
  id                       BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id                CHAR(36)     NOT NULL,
  kind                     VARCHAR(20)  NOT NULL,   -- MUSIC, SFX, JINGLE
  title                    VARCHAR(200) NOT NULL,
  mood                     VARCHAR(40)  NULL,       -- CALM, PLAYFUL, UPBEAT, FESTIVE
  duration_ms              INT          NOT NULL,
  stored_object_id         BIGINT       NOT NULL,
  licence_type             VARCHAR(40)  NOT NULL,   -- ROYALTY_FREE, CC_BY, CC0, PURCHASED, YOUTUBE_AUDIO_LIBRARY, OWN
  licence_source           VARCHAR(255) NOT NULL,
  licence_url              VARCHAR(500) NULL,
  attribution_required     BOOLEAN      NOT NULL DEFAULT FALSE,
  attribution_text         VARCHAR(500) NULL,
  licence_proof_object_id  BIGINT       NULL,
  licence_expires_at       DATETIME(6)  NULL,
  active                   BOOLEAN      NOT NULL DEFAULT TRUE,
  created_at               DATETIME(6)  NOT NULL,
  updated_at               DATETIME(6)  NOT NULL,
  created_by               VARCHAR(100) NULL,
  updated_by               VARCHAR(100) NULL,
  version                  BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_audio_track_public_id UNIQUE (public_id),
  CONSTRAINT fk_audio_track_object FOREIGN KEY (stored_object_id) REFERENCES stored_object (id),
  CONSTRAINT fk_audio_track_proof FOREIGN KEY (licence_proof_object_id) REFERENCES stored_object (id)
);
CREATE INDEX idx_audio_track_kind ON audio_track (kind, active, mood);
