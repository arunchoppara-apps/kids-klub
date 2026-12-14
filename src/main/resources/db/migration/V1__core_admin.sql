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
