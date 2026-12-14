# ER Diagram

Split into four diagrams for readability. Only key attributes are shown; see the [data dictionary](data-dictionary.md)
for every column.

## 1. Catalog, templates and projects

```mermaid
erDiagram
    ART_CATEGORY ||--o{ ART_CATEGORY : "parent of"
    ART_CATEGORY ||--o{ ART_TOPIC : contains
    ART_CATEGORY ||--o{ CATEGORY_TEMPLATE : "default templates"
    VIDEO_TEMPLATE ||--o{ CATEGORY_TEMPLATE : "used by"
    ART_TOPIC ||--o{ TOPIC_KEYWORD : has
    ART_TOPIC ||--o{ VIDEO_PROJECT : "produced as"
    VIDEO_TEMPLATE ||--o{ VIDEO_PROJECT : renders
    VOICE_PROFILE ||--o{ VIDEO_PROJECT : narrates
    YOUTUBE_CHANNEL ||--o{ VIDEO_PROJECT : targets
    VIDEO_PROJECT ||--o{ COMPILATION_ITEM : "compilation has"
    VIDEO_PROJECT ||--o{ COMPILATION_ITEM : "is source of"

    ART_CATEGORY {
        bigint id PK
        bigint parent_id FK
        varchar slug UK
        varchar content_type
        boolean active
    }
    ART_TOPIC {
        bigint id PK
        bigint category_id FK
        varchar title
        varchar normalized_key "UK with category_id"
        varchar difficulty
        varchar age_group
        varchar status
    }
    TOPIC_KEYWORD {
        bigint id PK
        bigint topic_id FK
        varchar keyword
    }
    VIDEO_TEMPLATE {
        bigint id PK
        varchar name UK
        varchar format
        int width
        int height
        int fps
        longtext settings_json
    }
    CATEGORY_TEMPLATE {
        bigint id PK
        bigint category_id FK
        varchar format
        bigint template_id FK
    }
    VOICE_PROFILE {
        bigint id PK
        varchar provider_type
        varchar voice_id
        decimal speed
    }
    VIDEO_PROJECT {
        bigint id PK
        char public_id UK
        bigint topic_id FK
        bigint channel_id FK
        varchar project_type
        varchar format
        varchar status
        int current_version
        int approved_version
    }
    COMPILATION_ITEM {
        bigint id PK
        bigint compilation_project_id FK
        bigint source_project_id FK
        int position
    }
```

## 2. Content, artwork and assets

```mermaid
erDiagram
    VIDEO_PROJECT ||--o{ CONTENT_SCRIPT : "versions"
    CONTENT_SCRIPT ||--o{ VIDEO_SCENE : contains
    VIDEO_SCENE ||--o{ DRAWING_STAGE : contains
    VIDEO_PROJECT ||--o{ ARTWORK : "versions"
    CONTENT_SCRIPT ||--o{ ARTWORK : "drawn from"
    ARTWORK ||--o{ DRAWING_PATH : strokes
    DRAWING_STAGE ||--o{ DRAWING_PATH : "drawn in"
    VIDEO_PROJECT ||--o{ AUDIO_ASSET : has
    VIDEO_SCENE ||--o{ AUDIO_ASSET : narration
    VOICE_PROFILE ||--o{ AUDIO_ASSET : "spoken by"
    AUDIO_TRACK ||--o{ AUDIO_ASSET : "music bed"
    VIDEO_PROJECT ||--o{ VIDEO_ASSET : has
    VIDEO_SCENE ||--o{ VIDEO_ASSET : "scene clip"
    VIDEO_PROJECT ||--o{ THUMBNAIL : has
    STORED_OBJECT ||--o| AUDIO_ASSET : file
    STORED_OBJECT ||--o| VIDEO_ASSET : file
    STORED_OBJECT ||--o| THUMBNAIL : file
    STORED_OBJECT ||--o| ARTWORK : "svg/png files"
    STORED_OBJECT ||--o| AUDIO_TRACK : file
    PROMPT_TEMPLATE ||--o{ CONTENT_SCRIPT : "generated with"
    PROMPT_TEMPLATE ||--o{ ARTWORK : "generated with"

    CONTENT_SCRIPT {
        bigint id PK
        bigint project_id FK
        int version
        int revision
        varchar status
        varchar yt_title
        longtext document_json
        boolean active
    }
    VIDEO_SCENE {
        bigint id PK
        bigint script_id FK
        int scene_order
        text narration
        int target_duration_ms
    }
    DRAWING_STAGE {
        bigint id PK
        bigint scene_id FK
        int stage_order
        varchar stage_key
        decimal weight
    }
    ARTWORK {
        bigint id PK
        bigint project_id FK
        bigint script_id FK
        int version
        int revision
        varchar style
        longtext plan_json
        boolean active
    }
    DRAWING_PATH {
        bigint id PK
        bigint artwork_id FK
        bigint drawing_stage_id FK
        int draw_order
        varchar primitive_type
        text path_data
        decimal length_px
    }
    AUDIO_ASSET {
        bigint id PK
        bigint project_id FK
        int version
        varchar asset_key
        varchar kind
        int duration_ms
    }
    VIDEO_ASSET {
        bigint id PK
        bigint project_id FK
        int version
        varchar asset_key
        varchar kind
        int duration_ms
    }
    THUMBNAIL {
        bigint id PK
        bigint project_id FK
        int version
        int variant
        boolean selected
    }
    STORED_OBJECT {
        bigint id PK
        varchar storage_provider
        varchar bucket
        varchar object_key
        char sha256
        bigint size_bytes
    }
```

## 3. Jobs, quality and approval

```mermaid
erDiagram
    VIDEO_PROJECT ||--o{ VIDEO_JOB : "production runs"
    VIDEO_JOB ||--|{ VIDEO_JOB_STEP : steps
    VIDEO_JOB ||--o{ VIDEO_ASSET : produced
    VIDEO_PROJECT ||--o{ VIDEO_QUALITY_REPORT : checked
    VIDEO_JOB ||--o{ VIDEO_QUALITY_REPORT : "produced by"
    VIDEO_ASSET ||--o{ VIDEO_QUALITY_REPORT : "checks"
    VIDEO_QUALITY_REPORT ||--|{ QUALITY_CHECK_RESULT : results
    VIDEO_PROJECT ||--o{ APPROVAL_DECISION : decisions
    VIDEO_QUALITY_REPORT ||--o{ APPROVAL_DECISION : "based on"
    VIDEO_PROJECT ||--o{ PUBLISH_METADATA : "metadata per version"
    APPROVAL_DECISION |o--o| PUBLISH_METADATA : freezes

    PUBLISH_METADATA {
        bigint id PK
        bigint project_id FK
        int project_version
        varchar title
        boolean made_for_kids
        boolean contains_synthetic_media
        datetime frozen_at
        bigint approval_decision_id FK
    }
    WORKER_NODE {
        bigint id PK
        varchar node_id UK
        datetime heartbeat_at
        bigint free_scratch_bytes
    }
    VIDEO_JOB {
        bigint id PK
        bigint project_id FK
        varchar job_type
        varchar status
        int priority
        int progress_percent
        bigint active_project_guard UK
    }
    VIDEO_JOB_STEP {
        bigint id PK
        bigint job_id FK
        varchar step_type
        int step_order
        varchar status
        int attempt
        datetime lease_expires_at
        datetime not_before
    }
    VIDEO_QUALITY_REPORT {
        bigint id PK
        bigint project_id FK
        int project_version
        varchar overall_status
        boolean publishable
    }
    QUALITY_CHECK_RESULT {
        bigint id PK
        bigint report_id FK
        varchar check_code
        varchar severity
        varchar status
    }
    APPROVAL_DECISION {
        bigint id PK
        bigint project_id FK
        varchar decision
        varchar decided_by
    }
```

## 4. Publishing, calendar, analytics, AI, admin

```mermaid
erDiagram
    YOUTUBE_CHANNEL ||--o| OAUTH_CREDENTIAL : "authorised by"
    YOUTUBE_CHANNEL ||--o{ YOUTUBE_VIDEO : hosts
    VIDEO_PROJECT ||--o{ YOUTUBE_VIDEO : "uploaded as"
    PUBLISH_METADATA ||--o{ YOUTUBE_VIDEO : "published with"
    YOUTUBE_CHANNEL ||--o{ PUBLISHING_RULE : "has rules"
    PUBLISHING_RULE ||--o{ PUBLISHING_RULE_CATEGORY : rotates
    ART_CATEGORY ||--o{ PUBLISHING_RULE_CATEGORY : "in rotation"
    YOUTUBE_CHANNEL ||--o{ PUBLISHING_SCHEDULE : slots
    VIDEO_PROJECT ||--o{ PUBLISHING_SCHEDULE : "scheduled as"
    PUBLISHING_RULE ||--o{ PUBLISHING_SCHEDULE : generated
    VIDEO_JOB ||--o{ PUBLISHING_SCHEDULE : "publish job"
    YOUTUBE_VIDEO ||--o{ PUBLISHING_SCHEDULE : result
    VIDEO_PROJECT ||--o{ PUBLISHING_HISTORY : history
    YOUTUBE_VIDEO ||--o{ VIDEO_ANALYTICS_SNAPSHOT : metrics
    YOUTUBE_CHANNEL ||--o{ CHANNEL_ANALYTICS_SNAPSHOT : metrics
    AI_PROVIDER_CONFIGURATION ||--o{ AI_USAGE_LOG : "used in"
    APP_USER ||--|{ APP_USER_ROLE : has

    YOUTUBE_CHANNEL {
        bigint id PK
        varchar youtube_channel_id UK
        varchar connection_status
        varchar time_zone
        boolean auto_publish_enabled
    }
    OAUTH_CREDENTIAL {
        bigint id PK
        bigint channel_id FK
        text access_token_enc
        text refresh_token_enc
        varchar key_id
    }
    YOUTUBE_VIDEO {
        bigint id PK
        bigint project_id FK
        bigint channel_id FK
        varchar youtube_video_id UK
        varchar publish_state
        datetime publish_at
    }
    PUBLISHING_RULE {
        bigint id PK
        bigint channel_id FK
        varchar format
        varchar days_of_week
        time local_time
    }
    PUBLISHING_SCHEDULE {
        bigint id PK
        bigint channel_id FK
        bigint project_id FK
        datetime slot_at
        datetime upload_at
        varchar status
        bigint active_project_guard UK
        varchar active_slot_guard UK
    }
    PUBLISHING_HISTORY {
        bigint id PK
        bigint project_id FK
        varchar action
        datetime occurred_at
    }
    VIDEO_ANALYTICS_SNAPSHOT {
        bigint id PK
        bigint youtube_video_ref_id FK
        date snapshot_date
        bigint views "nullable = unavailable"
    }
    CHANNEL_ANALYTICS_SNAPSHOT {
        bigint id PK
        bigint channel_id FK
        date snapshot_date
    }
    AI_PROVIDER_CONFIGURATION {
        bigint id PK
        varchar provider_type
        varchar capability
        varchar model
        varchar api_key_ref
    }
    AI_USAGE_LOG {
        bigint id PK
        varchar purpose
        varchar model
        int input_tokens
        decimal estimated_cost_usd
        bigint project_id "soft ref"
    }
    APP_USER {
        bigint id PK
        varchar username UK
        varchar password_hash
    }
    APP_USER_ROLE {
        bigint id PK
        bigint user_id FK
        varchar role
    }
```

Tables without relationships in the diagrams: `application_configuration`, `audit_log` (soft references),
`prompt_template` (referenced by scripts and artwork), `youtube_quota_usage`, `shedlock`.
