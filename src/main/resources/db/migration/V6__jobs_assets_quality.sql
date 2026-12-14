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
