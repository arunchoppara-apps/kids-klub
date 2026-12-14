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
