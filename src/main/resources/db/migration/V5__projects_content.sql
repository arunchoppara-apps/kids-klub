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
