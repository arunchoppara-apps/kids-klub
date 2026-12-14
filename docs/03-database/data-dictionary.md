# Data Dictionary

Each table entry gives its purpose, keys, relationships, constraints, indexes, and the meaning of non-obvious
columns. **Exact column names, data types, nullability and defaults** are defined once, in
[schema-ddl.md](schema-ddl.md), to avoid drift. Read the two documents together.

Standard columns (*std*): `public_id` (UUID, external id), `created_at`/`updated_at` (UTC), `created_by`/`updated_by`
(username), `version` (optimistic lock).

---

## Security & administration

### `app_user`
- **Purpose:** Admin-console users (adults only).
- **PK:** `id` · **UK:** `public_id`, `username`, `email`
- **Relationships:** 1–N `app_user_role`
- **Notes:** `password_hash` uses the delegating encoder format (`{bcrypt}$2a$12$...`). `locked_until` is set when the
  per-username failure threshold is exceeded (ADR-030); cleared automatically after expiry or by an ADMIN unlock.
  `totp_secret_encrypted` and `mfa_enrolled_at` (V10, Phase 16B) hold TOTP enrolment for FR-SEC-08. Rows are never
  hard-deleted; `enabled=false` instead.

### `app_user_role`
- **Purpose:** Role assignments (`ADMIN`, `CONTENT_MANAGER`, `REVIEWER`, `VIEWER`).
- **PK:** `id` · **FK:** `user_id → app_user` · **UK:** (`user_id`, `role`)

### `application_configuration`
- **Purpose:** Non-secret runtime settings and feature flags that override YAML defaults.
- **PK:** `id` · **UK:** `config_key` · **IDX:** `category`
- **Notes:** `value_type` drives parsing and validation. Keys follow `feature.*`, `video.*`, `ai.*`, `scheduler.*`.
  **Secrets are forbidden.** A validator rejects keys matching `*secret*|*password*|*token*|*key` unless they end in
  `_ref`.

### `audit_log`
- **Purpose:** Append-only trail of security-relevant and business-critical actions.
- **PK:** `id` · **IDX:** `occurred_at`; (`entity_type`, `entity_public_id`); (`actor`, `occurred_at`); (`action`, `occurred_at`)
- **Notes:** Soft references only. `details_json` passes through `SensitiveDataMasker`.

### `shedlock`
- **Purpose:** ShedLock distributed lock table. **PK:** `name`.

---

## Storage

### `stored_object`
- **Purpose:** Metadata for every binary in object storage or the local FS.
- **PK:** `id` · **UK:** `public_id`; (`storage_provider`, `bucket`, `object_key`)
- **IDX:** (`status`, `retain_until`), (`owner_type`, `owner_id`)
- **Referenced by:** `artwork`, `audio_asset`, `video_asset`, `thumbnail`, `audio_track`, `voice_profile`, `video_template`
- **Notes:** `sha256` is used for integrity and idempotency (same key + same hash means no re-upload).
  `owner_type`/`owner_id` support orphan detection. Status lifecycle: `ACTIVE → PENDING_DELETE → DELETED`.

---

## AI

### `ai_provider_configuration`
- **Purpose:** Provider and model configuration per capability (TEXT, IMAGE, SPEECH).
- **PK:** `id` · **UK:** `public_id`, `name` · **IDX:** (`capability`, `enabled`, `priority`)
- **Notes:** `api_key_ref` is an **environment variable name** (for example `OPENAI_API_KEY`), resolved at runtime.
  `settings_json` holds model parameters (for example `{"temperature":0.7}` or `{"quality":"medium"}`).

### `prompt_template`
- **Purpose:** Versioned prompt templates, which give provenance for every generation.
- **PK:** `id` · **UK:** `public_id`; (`template_key`, `template_version`)
- **Notes:** Only one active version per key (enforced in the service). Templates are seeded from
  `classpath:ai/prompts` on startup if missing.

### `ai_usage_log`
- **Purpose:** One row per AI provider call: cost, tokens, latency, result cache.
- **PK:** `id` · **UK:** `public_id` · **FK:** `provider_config_id → ai_provider_configuration`
- **IDX:** `created_at`, `project_id`, (`idempotency_key`, `status`)
- **Notes:** `estimated_cost_usd` is DECIMAL(12,6), computed from the configured price table. `response_body` is kept
  for structured outputs, so retries reuse them (`AiResultCache`). `project_id` and `job_step_id` are soft references.

---

## Catalog

### `art_category`
- **Purpose:** Hierarchical content categories (Animals → Wild Animals).
- **PK:** `id` · **UK:** `public_id`, `slug`, (`parent_id`, `name`) · **FK:** `parent_id → art_category`
- **IDX:** (`active`, `display_order`)
- **Notes:** Max depth 3 and no cycles (service rule). `content_type` prepares for non-drawing pipelines.
  `prompt_guidance` is appended to AI prompts (for example "Use friendly, round shapes; avoid scary features").

### `art_topic`
- **Purpose:** A drawing subject ("Cute elephant") within a category.
- **PK:** `id` · **UK:** `public_id`, (`category_id`, `normalized_key`) · **FK:** `category_id → art_category`
- **IDX:** (`status`, `updated_at`), (`category_id`, `status`), `title`
- **Notes:** `normalized_key` is the duplicate-prevention key from `TextNormalizer`. `production_count` and
  `last_produced_at` support "previously generated" tracking and rotation.

### `topic_keyword`
- **Purpose:** Keywords per topic (used for SEO tags and search).
- **PK:** `id` · **FK:** `topic_id → art_topic` · **UK:** (`topic_id`, `keyword`) · **IDX:** `keyword`

---

## Templates and audio library

### `video_template`
- **Purpose:** Configurable rendering template: dimensions, fps, duration bounds, encoding, pacing, branding,
  YouTube defaults.
- **PK:** `id` · **UK:** `public_id`, `name` · **FK:** `intro_object_id`, `outro_object_id`, `watermark_object_id → stored_object`
- **IDX:** (`format`, `active`)
- **Notes:** `settings_json` is validated against `video-template.schema.json`. An example is in
  [video-generation-workflow.md](../05-design/video-generation-workflow.md#4-template-settings-json).

### `category_template`
- **Purpose:** Default template per category and format. **UK:** (`category_id`, `format`).

### `voice_profile`
- **Purpose:** Narration voice configuration (provider, voice, speed, tone).
- **PK:** `id` · **UK:** `public_id`, `name` · **FK:** `sample_object_id → stored_object`

### `audio_track`
- **Purpose:** Licensed music beds, sound effects and jingles.
- **PK:** `id` · **UK:** `public_id` · **FK:** `stored_object_id`, `licence_proof_object_id → stored_object`
- **IDX:** (`kind`, `active`, `mood`)
- **Notes:** Licence fields are mandatory. `attribution_text` is auto-appended to video descriptions when
  `attribution_required`. Tracks with an expired `licence_expires_at` are excluded from selection.

---

## Projects and content

### `video_project`
- **Purpose:** The editorial aggregate "a video": topic + format + template + voice, plus its lifecycle.
- **PK:** `id` · **UK:** `public_id`
- **FK:** `topic_id → art_topic` (nullable for compilations), `category_id`, `channel_id`, `template_id`, `voice_profile_id`
- **IDX:** (`status`, `updated_at`), (`topic_id`, `format`), (`format`, `status`)
- **Notes:** `current_version` increments for each production or regeneration run. `approved_version` pins the version
  that was approved, and only that version can be published.

### `compilation_item`
- **Purpose:** Ordered source projects in a compilation.
- **UK:** (`compilation_project_id`, `position`), (`compilation_project_id`, `source_project_id`)
- **Notes:** `source_version` pins the approved version used.

### `content_script`
- **Purpose:** The AI lesson script plus YouTube metadata, for one project version and revision.
- **PK:** `id` · **UK:** `public_id`, (`project_id`, `project_version`, `revision`)
- **FK:** `project_id`, `prompt_template_id`, `ai_usage_log_id` · **IDX:** (`project_id`, `active`)
- **Notes:** `document_json` is the full validated document. Relational columns are extracted for listing and editing.
  `active=true` marks the revision used by downstream steps (one per project, enforced in the service).

### `video_scene`
- **Purpose:** Ordered scenes of a script (INTRO, DRAWING, COLOURING, SHOWCASE, OUTRO).
- **UK:** (`script_id`, `scene_order`)
- **Notes:** `actual_duration_ms` is set after narration is measured.

### `drawing_stage`
- **Purpose:** Instruction-level drawing steps within a scene, linked to plan stages by `stage_key`.
- **UK:** (`scene_id`, `stage_order`) · **IDX:** `stage_key`

### `artwork`
- **Purpose:** A vector drawing plan version, plus the exported SVG and PNG objects.
- **UK:** `public_id`, (`project_id`, `project_version`, `revision`)
- **FK:** `project_id`, `script_id`, the SVG/PNG/hero objects, `prompt_template_id`, `ai_usage_log_id`
- **Notes:** `plan_json` is the **source of truth** ([ADR-005](../02-architecture/architecture-decisions.md#adr-005-artwork-strategy-hybrid-structured-vector-drawing-plan)).
  `validation_report_json` contains the validator findings.

### `drawing_path`
- **Purpose:** A queryable projection of each stroke (order, geometry, style, length).
- **UK:** (`artwork_id`, `draw_order`), (`artwork_id`, `stroke_key`)
- **FK:** `artwork_id`, `drawing_stage_id`
- **Notes:** Regenerated from `plan_json` whenever the plan changes. Lengths are in canonical units.

---

## Production

### `video_job`
- **Purpose:** One production, regeneration, compilation or publish run.
- **UK:** `public_id`, `active_project_guard` · **FK:** `project_id` · **IDX:** (`status`, `priority`, `created_at`), (`project_id`, `created_at`)
- **Notes:** See the guard semantics in [schema-ddl.md](schema-ddl.md#guard-column-semantics).

### `video_job_step`
- **Purpose:** An executable unit of work and the queue entry.
- **UK:** (`job_id`, `step_order`) · **FK:** `job_id`
- **IDX:** claim (`status`, `resource_class`, `priority`, `not_before`), lease (`status`, `lease_expires_at`)
- **Notes:** `priority` is denormalised from the job to keep the claim query on one table. `lease_owner` is
  `hostname:pid:thread`. `idempotency_key` is described in [component-design.md](../02-architecture/component-design.md#3-step-contracts-inputs-and-outputs).

### `audio_asset`
- **Purpose:** Narration per scene, the narration track, the music bed reference, and the final mix.
- **UK:** (`project_id`, `project_version`, `asset_key`)
- **Notes:** `text_sha256` plus `voice_profile_id` let a TTS result be reused when the text has not changed.

### `video_asset`
- **Purpose:** Scene clips, intro, outro, final and preview videos.
- **UK:** (`project_id`, `project_version`, `asset_key`) · **IDX:** (`project_id`, `kind`)

### `thumbnail`
- **Purpose:** Thumbnail variants per project version. **UK:** (`project_id`, `project_version`, `variant`)
- **Notes:** Exactly one `selected=true` per project version (service rule).

---

## Quality

### `video_quality_report` / `quality_check_result`
- **Purpose:** Results of automated QC. One report per QC run, with one result row per check.
- **UK:** `quality_check_result(report_id, check_code)`
- **Notes:** `publishable = no MANDATORY check with status FAILED or ERROR`.

### `approval_decision`
- **Purpose:** Human review decisions, with the checklist.
- **FK:** `project_id`, `quality_report_id` · **IDX:** (`project_id`, `decided_at`)
- **Notes:** An approval is only valid if the report is publishable and belongs to the same `project_version`.

### `publish_metadata` *(added by the architecture review, ADR-027)*
- **Purpose:** The exact YouTube metadata the reviewer approves. There is one row per project version.
- **UK:** (`project_id`, `project_version`) · **FK:** `project_id`, `approval_decision_id`
- **Notes:** It's drafted at QC and editable until approval, then frozen (`frozen_at`). Uploads use only frozen rows.
  An edit after approval sends the project back to PENDING_APPROVAL.

### `worker_node` *(added by the architecture review, ADR-029)*
- **Purpose:** Heartbeats from worker nodes, so the web node can show worker health. **UK:** `node_id`
- **Notes:** `heartbeat_at` uses DB time. A node is considered DOWN when its heartbeat is more than 2 minutes old.

---

## Publishing and calendar

### `youtube_channel`
- **Purpose:** A connected YouTube channel and its defaults. **UK:** `youtube_channel_id`
- **Notes:** `time_zone` is an IANA id. `upload_lead_time_minutes` sets how early before the slot the upload starts.
  `last_verified_at` is set by `ChannelHealthJob`. `uploads_playlist_id` is used for the last-resort duplicate-upload
  check.

### `oauth_credential`
- **Purpose:** Encrypted Google OAuth tokens. One row per channel (**UK** `channel_id`).
- **Notes:** `key_id` identifies the encryption key used (for rotation). Plaintext tokens never leave
  `GoogleCredentialStore`.

### `youtube_video`
- **Purpose:** The YouTube-side representation of an uploaded project version.
- **UK:** `youtube_video_id` (nullable until the upload completes), (`project_id`, `project_version`, `channel_id`)
  (one upload per version and channel, which makes uploads idempotent) · **IDX:** `project_id`,
  (`channel_id`, `publish_state`)
- **Notes:** `upload_session_uri_enc` is encrypted, because a resumable session URI acts as a bearer credential for
  that upload.

### `publishing_history`
- **Purpose:** Chronological publishing events per project.

### `youtube_quota_usage`
- **Purpose:** Daily quota ledger per Google Cloud project. **UK:** (`google_project_key`, `quota_date`)
- **Notes:** `quota_date` uses the Pacific-time day, because YouTube quota resets at midnight PT.

### `publishing_rule` / `publishing_rule_category`
- **Purpose:** Recurring calendar rules (days, local time, format) with category rotation.

### `publishing_schedule`
- **Purpose:** A concrete slot assignment of a project to a channel at a UTC instant.
- **UK:** `active_project_guard`, `active_slot_guard` · **IDX:** (`status`, `upload_at`), (`channel_id`, `slot_at`)

---

## Analytics

### `video_analytics_snapshot` / `channel_analytics_snapshot`
- **Purpose:** Daily metric snapshots.
- **UK:** (`youtube_video_ref_id`, `snapshot_date`) / (`channel_id`, `snapshot_date`)
- **Notes:** **NULL means unavailable, not zero.** `metrics_availability_json` records why
  (`UNAVAILABLE_API`, `NOT_YET_PROCESSED`, `THRESHOLD_NOT_MET`, `AVAILABLE`).
