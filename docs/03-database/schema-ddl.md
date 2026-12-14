# Schema DDL: Reference for Flyway V1–V7

This is the **design reference**. Phase 2 copies it into `src/main/resources/db/migration/` as the files named below.
After Phase 2, the migration files are the source of truth, and this document must be updated whenever a new
migration changes the schema.

Portability rules (H2 `MODE=MySQL` + MySQL 8.4): no table options (`ENGINE`, `CHARSET`) because the server defaults
apply; no `ENUM`/`JSON` types; named constraints; indexes created with `CREATE INDEX`; `TEXT`/`LONGTEXT` for large
strings; `DATETIME(6)` for instants; `TIMESTAMP(3)` only for ShedLock (library convention).

Legend: every table marked *(std)* includes these standard columns, written out in full in the scripts:
```sql
  public_id   CHAR(36)     NOT NULL,
  created_at  DATETIME(6)  NOT NULL,
  updated_at  DATETIME(6)  NOT NULL,
  created_by  VARCHAR(100) NULL,
  updated_by  VARCHAR(100) NULL,
  version     BIGINT       NOT NULL DEFAULT 0,
```
plus `CONSTRAINT uk_<table>_public_id UNIQUE (public_id)`.

---

## V1__core_admin.sql

```sql
CREATE TABLE app_user (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id       CHAR(36)     NOT NULL,
  username        VARCHAR(100) NOT NULL,
  email           VARCHAR(255) NOT NULL,
  display_name    VARCHAR(150) NOT NULL,
  password_hash   VARCHAR(255) NOT NULL,
  enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
  locked_until    DATETIME(6)  NULL,
  last_login_at   DATETIME(6)  NULL,
  password_changed_at DATETIME(6) NULL,
  created_at      DATETIME(6)  NOT NULL,
  updated_at      DATETIME(6)  NOT NULL,
  created_by      VARCHAR(100) NULL,
  updated_by      VARCHAR(100) NULL,
  version         BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_app_user_public_id UNIQUE (public_id),
  CONSTRAINT uk_app_user_username UNIQUE (username),
  CONSTRAINT uk_app_user_email UNIQUE (email)
);

CREATE TABLE app_user_role (
  id       BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id  BIGINT      NOT NULL,
  role     VARCHAR(40) NOT NULL,
  CONSTRAINT fk_app_user_role_user FOREIGN KEY (user_id) REFERENCES app_user (id),
  CONSTRAINT uk_app_user_role UNIQUE (user_id, role)
);

CREATE TABLE application_configuration (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  config_key    VARCHAR(150) NOT NULL,
  config_value  TEXT         NULL,
  value_type    VARCHAR(20)  NOT NULL,          -- STRING, INT, DECIMAL, BOOLEAN, DURATION, JSON
  category      VARCHAR(40)  NOT NULL,          -- GENERAL, FEATURE, VIDEO, AUDIO, AI, STORAGE, YOUTUBE, SCHEDULER
  description   VARCHAR(500) NULL,
  editable      BOOLEAN      NOT NULL DEFAULT TRUE,
  created_at    DATETIME(6)  NOT NULL,
  updated_at    DATETIME(6)  NOT NULL,
  created_by    VARCHAR(100) NULL,
  updated_by    VARCHAR(100) NULL,
  version       BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_app_config_key UNIQUE (config_key)
);
CREATE INDEX idx_app_config_category ON application_configuration (category);

CREATE TABLE audit_log (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  occurred_at       DATETIME(6)  NOT NULL,
  actor             VARCHAR(100) NOT NULL,       -- username or 'system'
  actor_ip          VARCHAR(45)  NULL,
  action            VARCHAR(60)  NOT NULL,       -- e.g. LOGIN_SUCCESS, TOPIC_CREATED, VIDEO_APPROVED
  entity_type       VARCHAR(60)  NULL,
  entity_public_id  CHAR(36)     NULL,
  outcome           VARCHAR(20)  NOT NULL,       -- SUCCESS, FAILURE
  summary           VARCHAR(500) NOT NULL,
  details_json      TEXT         NULL            -- masked
);
CREATE INDEX idx_audit_occurred ON audit_log (occurred_at);
CREATE INDEX idx_audit_entity ON audit_log (entity_type, entity_public_id);
CREATE INDEX idx_audit_actor ON audit_log (actor, occurred_at);
CREATE INDEX idx_audit_action ON audit_log (action, occurred_at);

CREATE TABLE shedlock (
  name        VARCHAR(64)  NOT NULL PRIMARY KEY,
  lock_until  TIMESTAMP(3) NOT NULL,
  locked_at   TIMESTAMP(3) NOT NULL,
  locked_by   VARCHAR(255) NOT NULL
);

CREATE TABLE stored_object (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id         CHAR(36)     NOT NULL,
  storage_provider  VARCHAR(20)  NOT NULL,       -- LOCAL, S3
  bucket            VARCHAR(100) NOT NULL,       -- 'local' for LOCAL
  object_key        VARCHAR(512) NOT NULL,
  content_type      VARCHAR(100) NOT NULL,
  size_bytes        BIGINT       NOT NULL,
  sha256            CHAR(64)     NOT NULL,
  status            VARCHAR(20)  NOT NULL,       -- ACTIVE, PENDING_DELETE, DELETED
  owner_type        VARCHAR(40)  NULL,           -- soft ref for orphan detection (e.g. VIDEO_ASSET)
  owner_id          BIGINT       NULL,
  retain_until      DATETIME(6)  NULL,
  created_at        DATETIME(6)  NOT NULL,
  updated_at        DATETIME(6)  NOT NULL,
  created_by        VARCHAR(100) NULL,
  updated_by        VARCHAR(100) NULL,
  version           BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_stored_object_public_id UNIQUE (public_id),
  CONSTRAINT uk_stored_object_location UNIQUE (storage_provider, bucket, object_key)
);
CREATE INDEX idx_stored_object_status ON stored_object (status, retain_until);
CREATE INDEX idx_stored_object_owner ON stored_object (owner_type, owner_id);
```

## V2__ai.sql

```sql
CREATE TABLE ai_provider_configuration (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id        CHAR(36)     NOT NULL,
  name             VARCHAR(100) NOT NULL,
  provider_type    VARCHAR(40)  NOT NULL,         -- OPENAI, MOCK, (future) AZURE_OPENAI, ELEVENLABS, STABILITY...
  capability       VARCHAR(20)  NOT NULL,         -- TEXT, IMAGE, SPEECH
  base_url         VARCHAR(255) NULL,
  model            VARCHAR(100) NOT NULL,
  api_key_ref      VARCHAR(100) NULL,             -- env var name, never the key
  organization_ref VARCHAR(100) NULL,
  timeout_seconds  INT          NOT NULL DEFAULT 120,
  max_retries      INT          NOT NULL DEFAULT 3,
  priority         INT          NOT NULL DEFAULT 100,  -- lower = preferred
  enabled          BOOLEAN      NOT NULL DEFAULT TRUE,
  settings_json    TEXT         NULL,             -- e.g. temperature, image quality, tts format
  created_at       DATETIME(6)  NOT NULL,
  updated_at       DATETIME(6)  NOT NULL,
  created_by       VARCHAR(100) NULL,
  updated_by       VARCHAR(100) NULL,
  version          BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_ai_provider_public_id UNIQUE (public_id),
  CONSTRAINT uk_ai_provider_name UNIQUE (name)
);
CREATE INDEX idx_ai_provider_capability ON ai_provider_configuration (capability, enabled, priority);

CREATE TABLE prompt_template (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id     CHAR(36)     NOT NULL,
  template_key  VARCHAR(80)  NOT NULL,            -- e.g. script.standard, drawing-plan
  template_version INT       NOT NULL,
  content       LONGTEXT     NOT NULL,
  schema_ref    VARCHAR(120) NULL,                -- classpath schema name
  description   VARCHAR(500) NULL,
  active        BOOLEAN      NOT NULL DEFAULT FALSE,
  created_at    DATETIME(6)  NOT NULL,
  updated_at    DATETIME(6)  NOT NULL,
  created_by    VARCHAR(100) NULL,
  updated_by    VARCHAR(100) NULL,
  version       BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_prompt_template_public_id UNIQUE (public_id),
  CONSTRAINT uk_prompt_template_key_version UNIQUE (template_key, template_version)
);

CREATE TABLE ai_usage_log (
  id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id            CHAR(36)      NOT NULL,
  provider_config_id   BIGINT        NULL,
  provider_type        VARCHAR(40)   NOT NULL,
  capability           VARCHAR(20)   NOT NULL,
  purpose              VARCHAR(40)   NOT NULL,     -- SCRIPT, DRAWING_PLAN, TOPIC_SUGGESTION, NARRATION, HERO_IMAGE, ...
  model                VARCHAR(100)  NOT NULL,
  project_id           BIGINT        NULL,         -- soft reference
  job_step_id          BIGINT        NULL,         -- soft reference
  idempotency_key      VARCHAR(200)  NULL,
  prompt_template_id   BIGINT        NULL,
  provider_request_id  VARCHAR(100)  NULL,
  status               VARCHAR(30)   NOT NULL,     -- SUCCESS, FAILED, VALIDATION_FAILED, REJECTED_BY_POLICY
  http_status          INT           NULL,
  input_tokens         INT           NULL,
  output_tokens        INT           NULL,
  cached_input_tokens  INT           NULL,
  input_characters     INT           NULL,         -- TTS
  image_count          INT           NULL,
  audio_seconds        DECIMAL(10,3) NULL,
  latency_ms           INT           NULL,
  estimated_cost_usd   DECIMAL(12,6) NOT NULL DEFAULT 0,
  request_summary      TEXT          NULL,         -- truncated, masked
  response_body        LONGTEXT      NULL,         -- structured outputs for cache; cleared after 90 days
  error_message        VARCHAR(2000) NULL,
  created_at           DATETIME(6)   NOT NULL,
  CONSTRAINT uk_ai_usage_public_id UNIQUE (public_id),
  CONSTRAINT fk_ai_usage_provider FOREIGN KEY (provider_config_id) REFERENCES ai_provider_configuration (id)
);
CREATE INDEX idx_ai_usage_created ON ai_usage_log (created_at);
CREATE INDEX idx_ai_usage_project ON ai_usage_log (project_id);
CREATE INDEX idx_ai_usage_idem ON ai_usage_log (idempotency_key, status);
```

## V3__catalog_templates_audio_library.sql

```sql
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
```

## V4__channels.sql

```sql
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
```

## V5__projects_content.sql

```sql
CREATE TABLE video_project (
  id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id            CHAR(36)     NOT NULL,
  topic_id             BIGINT       NULL,          -- NULL for compilations spanning topics
  category_id          BIGINT       NULL,          -- compilation category
  channel_id           BIGINT       NULL,
  project_type         VARCHAR(20)  NOT NULL,      -- SINGLE, COMPILATION
  format               VARCHAR(20)  NOT NULL,      -- SHORT, STANDARD, COMPILATION
  template_id          BIGINT       NOT NULL,
  voice_profile_id     BIGINT       NULL,
  status               VARCHAR(30)  NOT NULL,
  current_version      INT          NOT NULL DEFAULT 0,
  approved_version     INT          NULL,
  target_duration_sec  INT          NULL,
  language             VARCHAR(10)  NOT NULL DEFAULT 'en-US',
  working_title        VARCHAR(200) NOT NULL,
  created_at           DATETIME(6)  NOT NULL,
  updated_at           DATETIME(6)  NOT NULL,
  created_by           VARCHAR(100) NULL,
  updated_by           VARCHAR(100) NULL,
  version              BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_video_project_public_id UNIQUE (public_id),
  CONSTRAINT fk_video_project_topic FOREIGN KEY (topic_id) REFERENCES art_topic (id),
  CONSTRAINT fk_video_project_category FOREIGN KEY (category_id) REFERENCES art_category (id),
  CONSTRAINT fk_video_project_channel FOREIGN KEY (channel_id) REFERENCES youtube_channel (id),
  CONSTRAINT fk_video_project_template FOREIGN KEY (template_id) REFERENCES video_template (id),
  CONSTRAINT fk_video_project_voice FOREIGN KEY (voice_profile_id) REFERENCES voice_profile (id)
);
CREATE INDEX idx_video_project_status ON video_project (status, updated_at);
CREATE INDEX idx_video_project_topic ON video_project (topic_id, format);
CREATE INDEX idx_video_project_format_status ON video_project (format, status);

CREATE TABLE compilation_item (
  id                      BIGINT AUTO_INCREMENT PRIMARY KEY,
  compilation_project_id  BIGINT NOT NULL,
  source_project_id       BIGINT NOT NULL,
  source_version          INT    NOT NULL,
  position                INT    NOT NULL,
  CONSTRAINT fk_compilation_item_comp FOREIGN KEY (compilation_project_id) REFERENCES video_project (id),
  CONSTRAINT fk_compilation_item_src FOREIGN KEY (source_project_id) REFERENCES video_project (id),
  CONSTRAINT uk_compilation_item_pos UNIQUE (compilation_project_id, position),
  CONSTRAINT uk_compilation_item_src UNIQUE (compilation_project_id, source_project_id)
);

CREATE TABLE content_script (
  id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id            CHAR(36)      NOT NULL,
  project_id           BIGINT        NOT NULL,
  project_version      INT           NOT NULL,
  revision             INT           NOT NULL DEFAULT 1,
  status               VARCHAR(20)   NOT NULL,     -- GENERATED, EDITED, APPROVED, SUPERSEDED
  source               VARCHAR(20)   NOT NULL,     -- AI, MANUAL_EDIT
  language             VARCHAR(10)   NOT NULL,
  objective            VARCHAR(500)  NOT NULL,
  intro_narration      TEXT          NOT NULL,
  outro_narration      TEXT          NOT NULL,
  yt_title             VARCHAR(100)  NOT NULL,
  yt_description       TEXT          NOT NULL,
  yt_tags              VARCHAR(500)  NOT NULL,     -- comma separated; total <= 500 chars per YouTube
  hashtags             VARCHAR(300)  NULL,
  thumbnail_headline   VARCHAR(60)   NULL,
  thumbnail_concept    VARCHAR(1000) NULL,
  document_json        LONGTEXT      NOT NULL,     -- validated LessonScriptDocument
  prompt_template_id   BIGINT        NULL,
  ai_usage_log_id      BIGINT        NULL,
  active               BOOLEAN       NOT NULL DEFAULT TRUE,
  created_at           DATETIME(6)   NOT NULL,
  updated_at           DATETIME(6)   NOT NULL,
  created_by           VARCHAR(100)  NULL,
  updated_by           VARCHAR(100)  NULL,
  version              BIGINT        NOT NULL DEFAULT 0,
  CONSTRAINT uk_content_script_public_id UNIQUE (public_id),
  CONSTRAINT uk_content_script_version UNIQUE (project_id, project_version, revision),
  CONSTRAINT fk_content_script_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_content_script_prompt FOREIGN KEY (prompt_template_id) REFERENCES prompt_template (id),
  CONSTRAINT fk_content_script_usage FOREIGN KEY (ai_usage_log_id) REFERENCES ai_usage_log (id)
);
CREATE INDEX idx_content_script_active ON content_script (project_id, active);

CREATE TABLE video_scene (
  id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
  script_id           BIGINT       NOT NULL,
  scene_order         INT          NOT NULL,
  scene_type          VARCHAR(20)  NOT NULL,      -- INTRO, DRAWING, COLOURING, SHOWCASE, OUTRO
  title               VARCHAR(150) NOT NULL,
  narration           TEXT         NOT NULL,
  on_screen_text      VARCHAR(200) NULL,
  target_duration_ms  INT          NOT NULL,
  actual_duration_ms  INT          NULL,
  CONSTRAINT fk_video_scene_script FOREIGN KEY (script_id) REFERENCES content_script (id),
  CONSTRAINT uk_video_scene_order UNIQUE (script_id, scene_order)
);

CREATE TABLE drawing_stage (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  scene_id     BIGINT       NOT NULL,
  stage_order  INT          NOT NULL,
  stage_key    VARCHAR(60)  NOT NULL,             -- links to DrawingPlan.stages[].key
  instruction  VARCHAR(500) NOT NULL,
  weight       DECIMAL(5,2) NOT NULL DEFAULT 1.00,
  CONSTRAINT fk_drawing_stage_scene FOREIGN KEY (scene_id) REFERENCES video_scene (id),
  CONSTRAINT uk_drawing_stage_order UNIQUE (scene_id, stage_order)
);
CREATE INDEX idx_drawing_stage_key ON drawing_stage (stage_key);

CREATE TABLE artwork (
  id                       BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id                CHAR(36)     NOT NULL,
  project_id               BIGINT       NOT NULL,
  project_version          INT          NOT NULL,
  revision                 INT          NOT NULL DEFAULT 1,
  script_id                BIGINT       NOT NULL,
  style                    VARCHAR(40)  NOT NULL,   -- SIMPLE_CARTOON, KAWAII, BOLD_OUTLINE
  source                   VARCHAR(20)  NOT NULL,   -- AI_PLAN, UPLOADED_SVG
  status                   VARCHAR(30)  NOT NULL,   -- GENERATED, VALIDATION_FAILED, APPROVED, SUPERSEDED
  plan_json                LONGTEXT     NOT NULL,
  validation_report_json   TEXT         NULL,
  stroke_count             INT          NOT NULL,
  outline_svg_object_id    BIGINT       NULL,
  coloured_svg_object_id   BIGINT       NULL,
  preview_png_object_id    BIGINT       NULL,
  hero_image_object_id     BIGINT       NULL,
  prompt_template_id       BIGINT       NULL,
  ai_usage_log_id          BIGINT       NULL,
  active                   BOOLEAN      NOT NULL DEFAULT TRUE,
  created_at               DATETIME(6)  NOT NULL,
  updated_at               DATETIME(6)  NOT NULL,
  created_by               VARCHAR(100) NULL,
  updated_by               VARCHAR(100) NULL,
  version                  BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_artwork_public_id UNIQUE (public_id),
  CONSTRAINT uk_artwork_version UNIQUE (project_id, project_version, revision),
  CONSTRAINT fk_artwork_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_artwork_script FOREIGN KEY (script_id) REFERENCES content_script (id),
  CONSTRAINT fk_artwork_outline FOREIGN KEY (outline_svg_object_id) REFERENCES stored_object (id),
  CONSTRAINT fk_artwork_coloured FOREIGN KEY (coloured_svg_object_id) REFERENCES stored_object (id),
  CONSTRAINT fk_artwork_preview FOREIGN KEY (preview_png_object_id) REFERENCES stored_object (id),
  CONSTRAINT fk_artwork_hero FOREIGN KEY (hero_image_object_id) REFERENCES stored_object (id),
  CONSTRAINT fk_artwork_prompt FOREIGN KEY (prompt_template_id) REFERENCES prompt_template (id),
  CONSTRAINT fk_artwork_usage FOREIGN KEY (ai_usage_log_id) REFERENCES ai_usage_log (id)
);
CREATE INDEX idx_artwork_active ON artwork (project_id, active);

CREATE TABLE drawing_path (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  artwork_id        BIGINT        NOT NULL,
  drawing_stage_id  BIGINT        NULL,
  stage_key         VARCHAR(60)   NOT NULL,
  stroke_key        VARCHAR(60)   NOT NULL,
  draw_order        INT           NOT NULL,
  primitive_type    VARCHAR(20)   NOT NULL,       -- PATH, CIRCLE, ELLIPSE, RECT, POLYGON
  path_data         TEXT          NOT NULL,       -- normalised absolute SVG path 'd'
  stroke_color      CHAR(7)       NOT NULL,       -- #RRGGBB
  stroke_width      DECIMAL(6,2)  NOT NULL,
  fill_color        CHAR(7)       NULL,
  fill_order        INT           NULL,
  length_px         DECIMAL(10,2) NOT NULL,       -- in canonical 1000x1000 units
  bbox              VARCHAR(60)   NOT NULL,       -- "minX,minY,maxX,maxY"
  CONSTRAINT fk_drawing_path_artwork FOREIGN KEY (artwork_id) REFERENCES artwork (id),
  CONSTRAINT fk_drawing_path_stage FOREIGN KEY (drawing_stage_id) REFERENCES drawing_stage (id),
  CONSTRAINT uk_drawing_path_order UNIQUE (artwork_id, draw_order),
  CONSTRAINT uk_drawing_path_key UNIQUE (artwork_id, stroke_key)
);
```

## V6__jobs_assets_quality.sql

```sql
CREATE TABLE video_job (
  id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id             CHAR(36)      NOT NULL,
  project_id            BIGINT        NOT NULL,
  project_version       INT           NOT NULL,
  job_type              VARCHAR(20)   NOT NULL,   -- PRODUCTION, REGENERATION, COMPILATION, PUBLISH
  status                VARCHAR(20)   NOT NULL,   -- QUEUED, RUNNING, AWAITING_INPUT, SUCCEEDED, FAILED, CANCELLING, CANCELLED
  priority              INT           NOT NULL DEFAULT 5,   -- 1 (highest) .. 9
  start_step_type       VARCHAR(40)   NULL,
  current_step_type     VARCHAR(40)   NULL,
  progress_percent      INT           NOT NULL DEFAULT 0,
  cancel_requested      BOOLEAN       NOT NULL DEFAULT FALSE,
  active_project_guard  BIGINT        NULL,       -- = project_id while job active (per job_type family), else NULL
  failure_reason        VARCHAR(2000) NULL,
  requested_by          VARCHAR(100)  NOT NULL,
  started_at            DATETIME(6)   NULL,
  finished_at           DATETIME(6)   NULL,
  created_at            DATETIME(6)   NOT NULL,
  updated_at            DATETIME(6)   NOT NULL,
  created_by            VARCHAR(100)  NULL,
  updated_by            VARCHAR(100)  NULL,
  version               BIGINT        NOT NULL DEFAULT 0,
  CONSTRAINT uk_video_job_public_id UNIQUE (public_id),
  CONSTRAINT uk_video_job_active_guard UNIQUE (active_project_guard),
  CONSTRAINT fk_video_job_project FOREIGN KEY (project_id) REFERENCES video_project (id)
);
CREATE INDEX idx_video_job_status ON video_job (status, priority, created_at);
CREATE INDEX idx_video_job_project ON video_job (project_id, created_at);

CREATE TABLE video_job_step (
  id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
  job_id              BIGINT        NOT NULL,
  step_type           VARCHAR(40)   NOT NULL,
  step_order          INT           NOT NULL,
  resource_class      VARCHAR(10)   NOT NULL,     -- LIGHT, HEAVY, IO
  status              VARCHAR(20)   NOT NULL,     -- PENDING, READY, RUNNING, AWAITING_INPUT, SUCCEEDED, SKIPPED, FAILED, CANCELLED
  priority            INT           NOT NULL DEFAULT 5,   -- copied from job for single-table claim queries
  attempt             INT           NOT NULL DEFAULT 0,
  max_attempts        INT           NOT NULL DEFAULT 3,
  not_before          DATETIME(6)   NULL,
  lease_owner         VARCHAR(100)  NULL,         -- hostname:pid:thread
  lease_expires_at    DATETIME(6)   NULL,
  heartbeat_at        DATETIME(6)   NULL,
  progress_percent    INT           NOT NULL DEFAULT 0,
  idempotency_key     VARCHAR(200)  NULL,
  output_summary      TEXT          NULL,
  failure_reason      VARCHAR(2000) NULL,
  failure_retryable   BOOLEAN       NULL,
  started_at          DATETIME(6)   NULL,
  finished_at         DATETIME(6)   NULL,
  duration_ms         BIGINT        NULL,
  created_at          DATETIME(6)   NOT NULL,
  updated_at          DATETIME(6)   NOT NULL,
  version             BIGINT        NOT NULL DEFAULT 0,
  CONSTRAINT fk_video_job_step_job FOREIGN KEY (job_id) REFERENCES video_job (id),
  CONSTRAINT uk_video_job_step_order UNIQUE (job_id, step_order)
);
CREATE INDEX idx_job_step_claim ON video_job_step (status, resource_class, priority, not_before);
CREATE INDEX idx_job_step_lease ON video_job_step (status, lease_expires_at);

CREATE TABLE audio_asset (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id         CHAR(36)     NOT NULL,
  project_id        BIGINT       NOT NULL,
  project_version   INT          NOT NULL,
  asset_key         VARCHAR(120) NOT NULL,       -- e.g. NARRATION:scene-03, NARRATION_TRACK, MIX
  kind              VARCHAR(20)  NOT NULL,       -- NARRATION, NARRATION_TRACK, MUSIC_BED, MIX
  scene_id          BIGINT       NULL,
  voice_profile_id  BIGINT       NULL,
  audio_track_id    BIGINT       NULL,
  text_sha256       CHAR(64)     NULL,
  duration_ms       INT          NOT NULL,
  loudness_lufs     DECIMAL(5,2) NULL,
  stored_object_id  BIGINT       NOT NULL,
  ai_usage_log_id   BIGINT       NULL,
  created_at        DATETIME(6)  NOT NULL,
  updated_at        DATETIME(6)  NOT NULL,
  created_by        VARCHAR(100) NULL,
  updated_by        VARCHAR(100) NULL,
  version           BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_audio_asset_public_id UNIQUE (public_id),
  CONSTRAINT uk_audio_asset_key UNIQUE (project_id, project_version, asset_key),
  CONSTRAINT fk_audio_asset_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_audio_asset_scene FOREIGN KEY (scene_id) REFERENCES video_scene (id),
  CONSTRAINT fk_audio_asset_voice FOREIGN KEY (voice_profile_id) REFERENCES voice_profile (id),
  CONSTRAINT fk_audio_asset_track FOREIGN KEY (audio_track_id) REFERENCES audio_track (id),
  CONSTRAINT fk_audio_asset_object FOREIGN KEY (stored_object_id) REFERENCES stored_object (id),
  CONSTRAINT fk_audio_asset_usage FOREIGN KEY (ai_usage_log_id) REFERENCES ai_usage_log (id)
);

CREATE TABLE video_asset (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id         CHAR(36)     NOT NULL,
  project_id        BIGINT       NOT NULL,
  project_version   INT          NOT NULL,
  job_id            BIGINT       NULL,
  asset_key         VARCHAR(120) NOT NULL,       -- e.g. CLIP:scene-03, INTRO, OUTRO, FINAL, PREVIEW
  kind              VARCHAR(20)  NOT NULL,       -- SCENE_CLIP, INTRO, OUTRO, FINAL, PREVIEW
  scene_id          BIGINT       NULL,
  width             INT          NOT NULL,
  height            INT          NOT NULL,
  fps               DECIMAL(6,3) NOT NULL,
  duration_ms       INT          NOT NULL,
  video_codec       VARCHAR(20)  NOT NULL,
  audio_codec       VARCHAR(20)  NULL,
  media_info_json   TEXT         NULL,           -- ffprobe summary
  stored_object_id  BIGINT       NOT NULL,
  created_at        DATETIME(6)  NOT NULL,
  updated_at        DATETIME(6)  NOT NULL,
  created_by        VARCHAR(100) NULL,
  updated_by        VARCHAR(100) NULL,
  version           BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_video_asset_public_id UNIQUE (public_id),
  CONSTRAINT uk_video_asset_key UNIQUE (project_id, project_version, asset_key),
  CONSTRAINT fk_video_asset_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_video_asset_job FOREIGN KEY (job_id) REFERENCES video_job (id),
  CONSTRAINT fk_video_asset_scene FOREIGN KEY (scene_id) REFERENCES video_scene (id),
  CONSTRAINT fk_video_asset_object FOREIGN KEY (stored_object_id) REFERENCES stored_object (id)
);
CREATE INDEX idx_video_asset_kind ON video_asset (project_id, kind);

CREATE TABLE thumbnail (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id         CHAR(36)     NOT NULL,
  project_id        BIGINT       NOT NULL,
  project_version   INT          NOT NULL,
  variant           INT          NOT NULL,
  selected          BOOLEAN      NOT NULL DEFAULT FALSE,
  headline          VARCHAR(60)  NULL,
  template_key      VARCHAR(60)  NOT NULL,
  width             INT          NOT NULL,
  height            INT          NOT NULL,
  size_bytes        BIGINT       NOT NULL,
  stored_object_id  BIGINT       NOT NULL,
  created_at        DATETIME(6)  NOT NULL,
  updated_at        DATETIME(6)  NOT NULL,
  created_by        VARCHAR(100) NULL,
  updated_by        VARCHAR(100) NULL,
  version           BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_thumbnail_public_id UNIQUE (public_id),
  CONSTRAINT uk_thumbnail_variant UNIQUE (project_id, project_version, variant),
  CONSTRAINT fk_thumbnail_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_thumbnail_object FOREIGN KEY (stored_object_id) REFERENCES stored_object (id)
);

CREATE TABLE video_quality_report (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id        CHAR(36)     NOT NULL,
  project_id       BIGINT       NOT NULL,
  project_version  INT          NOT NULL,
  job_id           BIGINT       NULL,
  video_asset_id   BIGINT       NULL,
  overall_status   VARCHAR(30)  NOT NULL,   -- PASSED, PASSED_WITH_WARNINGS, FAILED
  publishable      BOOLEAN      NOT NULL,
  summary          VARCHAR(1000) NULL,
  checked_at       DATETIME(6)  NOT NULL,
  created_at       DATETIME(6)  NOT NULL,
  CONSTRAINT uk_vqr_public_id UNIQUE (public_id),
  CONSTRAINT fk_vqr_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_vqr_job FOREIGN KEY (job_id) REFERENCES video_job (id),
  CONSTRAINT fk_vqr_asset FOREIGN KEY (video_asset_id) REFERENCES video_asset (id)
);
CREATE INDEX idx_vqr_project ON video_quality_report (project_id, project_version, checked_at);

CREATE TABLE quality_check_result (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  report_id       BIGINT        NOT NULL,
  check_code      VARCHAR(60)   NOT NULL,
  severity        VARCHAR(20)   NOT NULL,   -- MANDATORY, ADVISORY
  status          VARCHAR(20)   NOT NULL,   -- PASSED, FAILED, WARNING, SKIPPED, ERROR
  measured_value  VARCHAR(200)  NULL,
  expected_value  VARCHAR(200)  NULL,
  message         VARCHAR(1000) NULL,
  details_json    TEXT          NULL,
  CONSTRAINT fk_qcr_report FOREIGN KEY (report_id) REFERENCES video_quality_report (id),
  CONSTRAINT uk_qcr_code UNIQUE (report_id, check_code)
);

CREATE TABLE approval_decision (
  id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id             CHAR(36)      NOT NULL,
  project_id            BIGINT        NOT NULL,
  project_version       INT           NOT NULL,
  quality_report_id     BIGINT        NOT NULL,
  decision              VARCHAR(30)   NOT NULL,   -- APPROVED, REJECTED, CHANGES_REQUESTED
  regenerate_from_step  VARCHAR(40)   NULL,
  comment               VARCHAR(2000) NULL,
  checklist_json        TEXT          NOT NULL,
  decided_by            VARCHAR(100)  NOT NULL,
  decided_at            DATETIME(6)   NOT NULL,
  CONSTRAINT uk_approval_public_id UNIQUE (public_id),
  CONSTRAINT fk_approval_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_approval_report FOREIGN KEY (quality_report_id) REFERENCES video_quality_report (id)
);
CREATE INDEX idx_approval_project ON approval_decision (project_id, decided_at);

-- ADR-027: the exact metadata the reviewer approves; upload uses only the frozen row
CREATE TABLE publish_metadata (
  id                        BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id                 CHAR(36)      NOT NULL,
  project_id                BIGINT        NOT NULL,
  project_version           INT           NOT NULL,
  title                     VARCHAR(100)  NOT NULL,
  description               TEXT          NOT NULL,   -- includes disclosure + attribution lines; <= 5000 bytes
  tags                      VARCHAR(500)  NOT NULL,
  category_id               VARCHAR(10)   NOT NULL,
  language                  VARCHAR(10)   NOT NULL,
  made_for_kids             BOOLEAN       NOT NULL,
  contains_synthetic_media  BOOLEAN       NOT NULL,
  edited                    BOOLEAN       NOT NULL DEFAULT FALSE,
  frozen_at                 DATETIME(6)   NULL,       -- set on approval
  approval_decision_id      BIGINT        NULL,
  created_at                DATETIME(6)   NOT NULL,
  updated_at                DATETIME(6)   NOT NULL,
  created_by                VARCHAR(100)  NULL,
  updated_by                VARCHAR(100)  NULL,
  version                   BIGINT        NOT NULL DEFAULT 0,
  CONSTRAINT uk_publish_metadata_public_id UNIQUE (public_id),
  CONSTRAINT uk_publish_metadata_version UNIQUE (project_id, project_version),
  CONSTRAINT fk_publish_metadata_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_publish_metadata_approval FOREIGN KEY (approval_decision_id) REFERENCES approval_decision (id)
);

-- ADR-029: worker visibility for the web node (dashboard, health)
CREATE TABLE worker_node (
  id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
  node_id             VARCHAR(100)  NOT NULL,     -- hostname:pid
  roles               VARCHAR(40)   NOT NULL,
  app_version         VARCHAR(40)   NOT NULL,
  started_at          DATETIME(6)   NOT NULL,
  heartbeat_at        DATETIME(6)   NOT NULL,     -- DB time
  free_scratch_bytes  BIGINT        NULL,
  running_steps       INT           NOT NULL DEFAULT 0,
  status              VARCHAR(20)   NOT NULL,     -- UP, DRAINING, DOWN (derived when heartbeat is stale)
  CONSTRAINT uk_worker_node UNIQUE (node_id)
);
CREATE INDEX idx_worker_node_heartbeat ON worker_node (heartbeat_at);
```

## V7__publishing_calendar_analytics.sql

```sql
CREATE TABLE youtube_video (
  id                        BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id                 CHAR(36)     NOT NULL,
  project_id                BIGINT       NOT NULL,
  project_version           INT          NOT NULL,
  channel_id                BIGINT       NOT NULL,
  youtube_video_id          VARCHAR(20)  NULL,       -- set when upload completes
  title                     VARCHAR(100) NOT NULL,
  privacy_status            VARCHAR(20)  NOT NULL,   -- PRIVATE, UNLISTED, PUBLIC
  publish_at                DATETIME(6)  NULL,
  publish_state             VARCHAR(30)  NOT NULL,   -- UPLOADING, UPLOADED, SCHEDULED_ON_YOUTUBE, LIVE, PRIVATE, MANUAL, REMOVED, FAILED
  publish_metadata_id       BIGINT       NULL,       -- frozen metadata used (ADR-027)
  made_for_kids             BOOLEAN      NOT NULL,
  contains_synthetic_media  BOOLEAN      NOT NULL,
  processing_status         VARCHAR(30)  NULL,       -- from videos.list processingDetails
  upload_session_uri_enc    TEXT         NULL,       -- encrypted resumable session URI
  bytes_uploaded            BIGINT       NOT NULL DEFAULT 0,
  thumbnail_set             BOOLEAN      NOT NULL DEFAULT FALSE,
  uploaded_at               DATETIME(6)  NULL,
  last_synced_at            DATETIME(6)  NULL,
  created_at                DATETIME(6)  NOT NULL,
  updated_at                DATETIME(6)  NOT NULL,
  created_by                VARCHAR(100) NULL,
  updated_by                VARCHAR(100) NULL,
  version                   BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_youtube_video_public_id UNIQUE (public_id),
  CONSTRAINT uk_youtube_video_ytid UNIQUE (youtube_video_id),
  CONSTRAINT uk_youtube_video_target UNIQUE (project_id, project_version, channel_id),  -- one upload per version+channel (idempotency)
  CONSTRAINT fk_youtube_video_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_youtube_video_channel FOREIGN KEY (channel_id) REFERENCES youtube_channel (id),
  CONSTRAINT fk_youtube_video_metadata FOREIGN KEY (publish_metadata_id) REFERENCES publish_metadata (id)
);
CREATE INDEX idx_youtube_video_project ON youtube_video (project_id);
CREATE INDEX idx_youtube_video_state ON youtube_video (channel_id, publish_state);

CREATE TABLE publishing_rule (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id     CHAR(36)     NOT NULL,
  channel_id    BIGINT       NOT NULL,
  name          VARCHAR(100) NOT NULL,
  format        VARCHAR(20)  NOT NULL,
  days_of_week  VARCHAR(30)  NOT NULL,     -- e.g. MON,WED,FRI
  local_time    TIME         NOT NULL,     -- in channel time zone
  auto_fill     BOOLEAN      NOT NULL DEFAULT FALSE,
  active        BOOLEAN      NOT NULL DEFAULT TRUE,
  created_at    DATETIME(6)  NOT NULL,
  updated_at    DATETIME(6)  NOT NULL,
  created_by    VARCHAR(100) NULL,
  updated_by    VARCHAR(100) NULL,
  version       BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_publishing_rule_public_id UNIQUE (public_id),
  CONSTRAINT uk_publishing_rule_name UNIQUE (channel_id, name),
  CONSTRAINT fk_publishing_rule_channel FOREIGN KEY (channel_id) REFERENCES youtube_channel (id)
);

CREATE TABLE publishing_rule_category (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  rule_id      BIGINT NOT NULL,
  category_id  BIGINT NOT NULL,
  position     INT    NOT NULL,
  CONSTRAINT fk_prc_rule FOREIGN KEY (rule_id) REFERENCES publishing_rule (id),
  CONSTRAINT fk_prc_category FOREIGN KEY (category_id) REFERENCES art_category (id),
  CONSTRAINT uk_prc UNIQUE (rule_id, category_id)
);

CREATE TABLE publishing_schedule (
  id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
  public_id             CHAR(36)      NOT NULL,
  channel_id            BIGINT        NOT NULL,
  project_id            BIGINT        NOT NULL,
  rule_id               BIGINT        NULL,
  slot_at               DATETIME(6)   NOT NULL,   -- UTC publish instant
  upload_at             DATETIME(6)   NOT NULL,   -- slot_at - lead time
  status                VARCHAR(30)   NOT NULL,   -- PENDING, UPLOADING, SCHEDULED_ON_YOUTUBE, PUBLISHED, FAILED, MISSED, CANCELLED
  active_project_guard  BIGINT        NULL,       -- = project_id while not terminal
  active_slot_guard     VARCHAR(100)  NULL,       -- = 'channelId:epochSecond(slot_at)' while not terminal
  job_id                BIGINT        NULL,
  youtube_video_ref_id  BIGINT        NULL,
  failure_reason        VARCHAR(2000) NULL,
  created_at            DATETIME(6)   NOT NULL,
  updated_at            DATETIME(6)   NOT NULL,
  created_by            VARCHAR(100)  NULL,
  updated_by            VARCHAR(100)  NULL,
  version               BIGINT        NOT NULL DEFAULT 0,
  CONSTRAINT uk_publishing_schedule_public_id UNIQUE (public_id),
  CONSTRAINT uk_publishing_schedule_project_guard UNIQUE (active_project_guard),
  CONSTRAINT uk_publishing_schedule_slot_guard UNIQUE (active_slot_guard),
  CONSTRAINT fk_ps_channel FOREIGN KEY (channel_id) REFERENCES youtube_channel (id),
  CONSTRAINT fk_ps_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_ps_rule FOREIGN KEY (rule_id) REFERENCES publishing_rule (id),
  CONSTRAINT fk_ps_job FOREIGN KEY (job_id) REFERENCES video_job (id),
  CONSTRAINT fk_ps_ytvideo FOREIGN KEY (youtube_video_ref_id) REFERENCES youtube_video (id)
);
CREATE INDEX idx_ps_due ON publishing_schedule (status, upload_at);
CREATE INDEX idx_ps_channel_slot ON publishing_schedule (channel_id, slot_at);

CREATE TABLE publishing_history (
  id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
  project_id            BIGINT       NOT NULL,
  channel_id            BIGINT       NOT NULL,
  youtube_video_ref_id  BIGINT       NULL,
  schedule_id           BIGINT       NULL,
  job_id                BIGINT       NULL,
  action                VARCHAR(40)  NOT NULL,   -- UPLOAD_STARTED, UPLOAD_PROGRESS, UPLOAD_COMPLETED, THUMBNAIL_SET, METADATA_UPDATED, VERIFIED, UNSCHEDULED, FAILED
  status                VARCHAR(20)  NOT NULL,   -- SUCCESS, FAILURE
  details_json          TEXT         NULL,
  actor                 VARCHAR(100) NOT NULL,
  occurred_at           DATETIME(6)  NOT NULL,
  CONSTRAINT fk_ph_project FOREIGN KEY (project_id) REFERENCES video_project (id),
  CONSTRAINT fk_ph_channel FOREIGN KEY (channel_id) REFERENCES youtube_channel (id),
  CONSTRAINT fk_ph_ytvideo FOREIGN KEY (youtube_video_ref_id) REFERENCES youtube_video (id),
  CONSTRAINT fk_ph_schedule FOREIGN KEY (schedule_id) REFERENCES publishing_schedule (id),
  CONSTRAINT fk_ph_job FOREIGN KEY (job_id) REFERENCES video_job (id)
);
CREATE INDEX idx_ph_project ON publishing_history (project_id, occurred_at);
CREATE INDEX idx_ph_occurred ON publishing_history (occurred_at);

CREATE TABLE youtube_quota_usage (
  id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
  google_project_key  VARCHAR(100) NOT NULL DEFAULT 'default',
  quota_date          DATE         NOT NULL,   -- America/Los_Angeles calendar day
  units_used          INT          NOT NULL DEFAULT 0,
  units_budget        INT          NOT NULL DEFAULT 10000,
  updated_at          DATETIME(6)  NOT NULL,
  version             BIGINT       NOT NULL DEFAULT 0,
  CONSTRAINT uk_yt_quota UNIQUE (google_project_key, quota_date)
);

CREATE TABLE video_analytics_snapshot (
  id                         BIGINT AUTO_INCREMENT PRIMARY KEY,
  youtube_video_ref_id       BIGINT       NOT NULL,
  snapshot_date              DATE         NOT NULL,
  views                      BIGINT       NULL,     -- NULL = unavailable (not zero)
  estimated_minutes_watched  BIGINT       NULL,
  average_view_duration_sec  INT          NULL,
  average_view_percentage    DECIMAL(6,2) NULL,
  likes                      BIGINT       NULL,
  subscribers_gained         INT          NULL,
  subscribers_lost           INT          NULL,
  impressions                BIGINT       NULL,
  impressions_ctr            DECIMAL(6,3) NULL,
  retention_json             TEXT         NULL,
  metrics_availability_json  TEXT         NOT NULL, -- {"impressions":"UNAVAILABLE","views":"AVAILABLE",...}
  synced_at                  DATETIME(6)  NOT NULL,
  CONSTRAINT fk_vas_video FOREIGN KEY (youtube_video_ref_id) REFERENCES youtube_video (id),
  CONSTRAINT uk_vas UNIQUE (youtube_video_ref_id, snapshot_date)
);
CREATE INDEX idx_vas_date ON video_analytics_snapshot (snapshot_date);

CREATE TABLE channel_analytics_snapshot (
  id                         BIGINT AUTO_INCREMENT PRIMARY KEY,
  channel_id                 BIGINT      NOT NULL,
  snapshot_date              DATE        NOT NULL,
  views                      BIGINT      NULL,
  estimated_minutes_watched  BIGINT      NULL,
  subscribers_gained         INT         NULL,
  subscribers_lost           INT         NULL,
  total_subscribers          BIGINT      NULL,
  metrics_availability_json  TEXT        NOT NULL,
  synced_at                  DATETIME(6) NOT NULL,
  CONSTRAINT fk_cas_channel FOREIGN KEY (channel_id) REFERENCES youtube_channel (id),
  CONSTRAINT uk_cas UNIQUE (channel_id, snapshot_date)
);
```

## V10__user_mfa.sql (Phase 16B, FR-SEC-08)

```sql
ALTER TABLE app_user
  ADD COLUMN totp_secret_encrypted VARCHAR(512) NULL,
  ADD COLUMN mfa_enrolled_at      DATETIME(6)  NULL;
```

`totp_secret_encrypted` uses the ADR-025 format; AAD `app_user:{public_id}:totp_secret`. NULL means MFA not enrolled.

---

## Guard-column semantics

| Guard | Set when | Cleared when | Effect |
|---|---|---|---|
| `video_job.active_project_guard` | Job of type PRODUCTION/REGENERATION/COMPILATION created (value = `project_id`). PUBLISH jobs use the negative value (`-project_id`), giving a separate family | Job reaches SUCCEEDED/FAILED/CANCELLED | At most one active production job and one active publish job per project |
| `publishing_schedule.active_project_guard` | Schedule created | Status → PUBLISHED / CANCELLED / FAILED / MISSED (terminal) | A project cannot be scheduled twice |
| `youtube_video` unique (`project_id`, `project_version`, `channel_id`) | Row created before the upload session starts | Never (permanent) | A version is uploaded to a channel at most once; retries resume the same row (ADR-022) |
| `publishing_schedule.active_slot_guard` | Schedule created | Terminal status | One video per channel slot |

A FAILED job keeps `active_project_guard` NULL, so a retry creates a new run or reactivates the job: retry sets the
guard again in the same transaction, and fails cleanly with `ConflictException` if another job is active.
