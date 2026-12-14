# Database Design

## 1. Principles

1. **Normalised (3NF)** relational model; JSON documents (`*_json`, `LONGTEXT`) only for AI documents, validated
   settings blobs and diagnostic details. Those are never queried relationally.
2. **Surrogate keys:** `id BIGINT AUTO_INCREMENT`. **External ids:** `public_id CHAR(36)` UUID (used in URLs, object
   keys, logs). See [ADR-013](../02-architecture/architecture-decisions.md#adr-013-portable-flyway-migrations-h2-mysql-mode-locally-mysql-verified-via-testcontainers).
3. **Audit columns** on all mutable tables: `created_at`, `updated_at`, `created_by`, `updated_by` (Spring Data JPA
   auditing). **Optimistic locking**: `version BIGINT` on aggregates edited concurrently (topics, projects, jobs,
   steps, schedules, channels, configs).
4. **Timestamps:** `DATETIME(6)` in UTC (Java `Instant`). `DATE` is used for analytics days. `TIME` plus a zone is
   used for recurring rules.
5. **Money:** `DECIMAL(12,6)` per call, `DECIMAL(14,4)` aggregates. Currency is USD (provider billing currency).
6. **Enums:** `VARCHAR(40)` + `EnumType.STRING` ([ADR-014](../02-architecture/architecture-decisions.md#adr-014-enums-stored-as-strings)).
7. **Binary media never in DB:** the `stored_object` table holds metadata, and the bytes live in object storage.
8. **Versioned artefacts:** scripts, artworks, assets and thumbnails are keyed by `(project_id, version[, revision])`.
   Old versions are retained (`SUPERSEDED`) and purged by retention policy.
9. **Guard columns for conditional uniqueness:** nullable unique columns (`active_project_guard`,
   `active_slot_guard`) enforce "only one active X", because both MySQL and H2 allow multiple NULLs in a unique index.
   They are set when the row becomes active and NULLed when it becomes terminal.
10. **Soft references for logs:** `audit_log` and `ai_usage_log` reference entities by id and public id without FKs,
    so logs outlive deleted entities.

## 2. Table inventory (43 tables)

| Area | Tables |
|---|---|
| Security & admin | `app_user`, `app_user_role`, `audit_log`, `application_configuration`, `shedlock`, `worker_node` |
| Storage | `stored_object` |
| AI | `ai_provider_configuration`, `prompt_template`, `ai_usage_log` |
| Catalog | `art_category`, `art_topic`, `topic_keyword` |
| Templates & audio library | `video_template`, `category_template`, `voice_profile`, `audio_track` |
| Projects & content | `video_project`, `compilation_item`, `content_script`, `video_scene`, `drawing_stage`, `artwork`, `drawing_path` |
| Production | `video_job`, `video_job_step`, `audio_asset`, `video_asset`, `thumbnail` |
| Quality | `video_quality_report`, `quality_check_result`, `approval_decision`, `publish_metadata` |
| Publishing | `youtube_channel`, `oauth_credential`, `youtube_video`, `publishing_history`, `youtube_quota_usage` |
| Calendar | `publishing_rule`, `publishing_rule_category`, `publishing_schedule` |
| Analytics | `video_analytics_snapshot`, `channel_analytics_snapshot` |

### Changes vs. the entity list in the master prompt

| Prompt entity | Design | Reason |
|---|---|---|
| ArtCategory, ArtTopic, TopicKeyword | kept | — |
| ContentScript, VideoScene, DrawingStage | kept | ContentScript also holds YouTube metadata (title, description, tags) per version |
| Artwork, DrawingPath | kept | `Artwork.plan_json` is the source of truth; `DrawingPath` is a queryable, denormalised projection of strokes |
| VoiceProfile, AudioAsset | kept | — |
| VideoTemplate | kept, plus `category_template` | Category- and format-specific default templates |
| VideoJob, VideoJobStep | kept | Generic over job types (production, regeneration, compilation, publish) |
| VideoAsset, VideoQualityReport, Thumbnail | kept, plus `quality_check_result` | One row per check, for querying and reporting |
| YouTubeChannel, YouTubeVideo | kept, plus `oauth_credential` | Tokens isolated from channel data (security, rotation) |
| PublishingSchedule, PublishingHistory | kept, plus `publishing_rule`(+ category) | Recurring calendar rules |
| AIProviderConfiguration, AIUsageLog | kept, plus `prompt_template` | Versioned prompts for provenance |
| ApplicationConfiguration, AuditLog | kept | — |
| **Added:** `video_project` | — | Editorial aggregate separate from job runs ([ADR-007](../02-architecture/architecture-decisions.md#adr-007-separate-editorial-lifecycle-videoproject-from-production-runs-videojob)) |
| **Added:** `compilation_item` | — | Compilation composition |
| **Added:** `stored_object` | — | Single place for file metadata ([ADR-010](../02-architecture/architecture-decisions.md#adr-010-storage-abstraction-with-central-stored_object-metadata-and-deterministic-keys)) |
| **Added:** `audio_track` | — | Music/SFX library with licensing |
| **Added:** `approval_decision` | — | Approval workflow history |
| **Added:** `video_analytics_snapshot`, `channel_analytics_snapshot` | — | Analytics time series |
| **Added:** `youtube_quota_usage` | — | Quota ledger |
| **Added:** `app_user`, `app_user_role` | — | Authentication/RBAC |
| **Added:** `shedlock` | — | Distributed scheduler locks |
| **Added (review):** `publish_metadata` | — | The frozen metadata snapshot the reviewer approves ([ADR-027](../02-architecture/architecture-decisions.md#adr-027-approved-publish-metadata-snapshot)) |
| **Added (review):** `worker_node` | — | Worker heartbeat and visibility ([ADR-029](../02-architecture/architecture-decisions.md#adr-029-no-notification-table-worker-heartbeat-table)) |

## 3. Deletion strategies

| Entity | Strategy |
|---|---|
| `art_category` | Hard delete only if no child categories and no topics; else **deactivate** (`active=false`) |
| `art_topic` | Hard delete only if status `IDEA`/`READY` and no projects; else **archive** (`status=ARCHIVED`) |
| `video_project` | Never hard-deleted once produced. Archive. Purge job deletes superseded *artefact versions* after retention |
| Versioned artefacts (`content_script`, `artwork`, `audio_asset`, `video_asset`, `thumbnail`) | Superseded versions retained `kidsklub.retention.superseded-days` (30), then rows **and** stored objects deleted by `ArtefactRetentionJob`. Approved and published versions are retained indefinitely |
| `stored_object` | Status `ACTIVE → PENDING_DELETE → DELETED`. Physical delete by the cleanup job (two-phase, so in-flight readers are safe) |
| `video_job`, `video_job_step` | Retained 180 days after finish, then purged (configurable). Failed jobs of unpublished projects purged after 90 days |
| `youtube_channel` | Disconnect (revoke + delete `oauth_credential`); row kept for history |
| `oauth_credential` | Hard delete on disconnect |
| `audit_log` | Append-only, retained 2 years, archived to object storage (CSV.gz) then deleted |
| `ai_usage_log` | Retained 2 years. `response_body` cleared after 90 days (cache no longer needed) |
| Analytics snapshots | Retained indefinitely (small) |
| `app_user` | Disable, never hard-delete (audit integrity) |

JPA cascade rules: `cascade = ALL, orphanRemoval = true` only within aggregates: `VideoJob → VideoJobStep`,
`ContentScript → VideoScene → DrawingStage`, `Artwork → DrawingPath`,
`VideoQualityReport → QualityCheckResult`, `ArtTopic → TopicKeyword`, `PublishingRule → PublishingRuleCategory`.
**No cascades across aggregates.** FK `ON DELETE` is left as the default (RESTRICT), so the application controls
deletes explicitly.

## 4. Fetching strategy

- All `@ManyToOne` are `fetch = LAZY` (overriding the JPA default EAGER). `@OneToMany` are LAZY.
- Read models for lists use **JPQL constructor projections or interface projections**, so entities are not loaded.
- `@EntityGraph` is used for detail pages that need specific associations.
- `spring.jpa.open-in-view=false`, so services return DTOs.
- Pagination: `Pageable` everywhere a list can grow; max page size 100 (`spring.data.web.pageable.max-page-size`).
- Batch fetching: `hibernate.default_batch_fetch_size=32`.

## 5. Datasource configuration

### H2 (local/dev): `application-local.yml`
```yaml
spring:
  datasource:
    url: jdbc:h2:file:./data/kidsklub;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;AUTO_SERVER=TRUE
    username: sa
    password: ""
  h2:
    console:
      enabled: true          # local only; path /h2-console restricted to ADMIN; never in prod
      path: /h2-console
  jpa:
    hibernate.ddl-auto: validate
    open-in-view: false
    properties:
      hibernate.jdbc.time_zone: UTC
      hibernate.default_batch_fetch_size: 32
  flyway:
    enabled: true
    locations: classpath:db/migration,classpath:db/seed/local
```

### MySQL (prod): `application-prod.yml`
```yaml
spring:
  datasource:
    url: jdbc:mysql://${DB_HOST}:${DB_PORT:3306}/${DB_NAME:kidsklub}?sslMode=REQUIRED&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&characterEncoding=UTF-8&rewriteBatchedStatements=true
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
    hikari:
      maximum-pool-size: 15       # web; worker uses 8
      minimum-idle: 2
      connection-timeout: 10000
      max-lifetime: 1500000       # < MySQL wait_timeout
  jpa:
    hibernate.ddl-auto: validate
    open-in-view: false
    properties:
      hibernate.jdbc.time_zone: UTC
  flyway:
    enabled: ${KIDSKLUB_FLYWAY_ENABLED:true}   # false on worker nodes
    locations: classpath:db/migration
```

MySQL server settings (`/etc/mysql/mysql.conf.d/kidsklub.cnf`):
```ini
[mysqld]
character-set-server = utf8mb4
collation-server     = utf8mb4_0900_ai_ci
default-time-zone    = '+00:00'
sql_mode             = STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION
innodb_buffer_pool_size = 768M   # 4 GB web droplet shared with JVM + Apache (see production-deployment memory budget); 1G+ on 8 GB
max_connections      = 100
bind-address         = 10.122.0.2   # VPC private IP
```

DB user: `CREATE USER 'kidsklub'@'10.122.%' IDENTIFIED BY '...'; GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES, DROP ON kidsklub.* TO 'kidsklub'@'10.122.%';`.
Optionally, a separate migration user holds the DDL rights, and the runtime user gets DML only (Phase 16 hardening).

## 6. Hibernate mapping notes

| Column type | Java | Mapping |
|---|---|---|
| `CHAR(36)` public_id | `UUID` | `@JdbcTypeCode(SqlTypes.CHAR) @Column(length = 36)` (prevents Hibernate 6 default BINARY on MySQL) |
| `DATETIME(6)` | `Instant` | default with `hibernate.jdbc.time_zone=UTC` |
| `TEXT` / `LONGTEXT` | `String` | `@JdbcTypeCode(SqlTypes.LONG32VARCHAR)`. H2 reports these columns as `CLOB`, while MySQL reports `LONGVARCHAR`, so `ddl-auto=validate` may disagree between the engines. **Rule (review):** MySQL (Testcontainers and prod) is authoritative and must pass `validate`. If H2 can't validate a mapping, set `ddl-auto=none` for the H2 profiles only, and record the decision. Never weaken the MySQL mapping to satisfy H2 |
| `BOOLEAN` | `boolean` | MySQL stores `TINYINT(1)`. Connector/J's default `tinyInt1isBit=true` reports BIT, which Hibernate accepts. Keep the default |
| `DECIMAL(p,s)` | `BigDecimal` | `@Column(precision = p, scale = s)` |
| enum `VARCHAR(40)` | enum | `@Enumerated(EnumType.STRING)` |
| `TIME` | `LocalTime` | default |
| `DATE` | `LocalDate` | default |

## 7. Related documents
- [ER diagram](er-diagram.md) · [Data dictionary](data-dictionary.md) · [Relationship mapping](relationship-mapping.md)
- [Indexing strategy](indexing-strategy.md) · [Migration strategy](migration-strategy.md)
- [Schema DDL (V1 reference)](schema-ddl.md) · [Seed data](seed-data.md)
