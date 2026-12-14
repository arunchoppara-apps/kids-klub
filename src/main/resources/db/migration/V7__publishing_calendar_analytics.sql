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
