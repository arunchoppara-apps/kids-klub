# Low-Level Design

Root package: `com.kidsklub`. Maven coordinates: `com.kidsklub:kids-klub`.

## 1. Standard module layout

Every module follows the same internal layout. Subpackages are created only when needed.

```text
com.kidsklub.<module>
├── api/            # PUBLIC: facade interfaces, DTO records, events, contract enums
├── domain/         # JPA entities, value objects, internal enums
├── repository/     # Spring Data JPA repositories (module-private)
├── service/        # Service implementations (implement api facades) + internal services
├── web/            # @Controller classes, form objects, view models (web role only)
├── integration/    # Adapters to external systems (HTTP, SDK, CLI)
├── job/            # JobStepHandler implementations (worker role)
├── config/         # @Configuration, @ConfigurationProperties
└── exception/      # Module-specific exceptions (extend shared base)
```

Naming conventions: `XxxService` (interface, when there are several implementations) / `DefaultXxxService`;
`XxxApi` (cross-module facade); `XxxForm` (web input); `XxxView` (web output); `XxxDto` (API record);
`XxxStepHandler`; `XxxProperties`.

## 2. Full package tree

```text
src/main/java/com/kidsklub/
├── KidsKlubApplication.java
├── shared/
│   ├── domain/        BaseEntity (id, publicId, createdAt, updatedAt, createdBy, updatedBy, version), AuditableEntity
│   ├── exception/     KidsKlubException, NotFoundException, ConflictException, ValidationException,
│   │                  ExternalServiceException (retryable flag), QuotaExceededException
│   ├── web/           GlobalExceptionHandler (@ControllerAdvice), FlashMessages, PageView<T>, BreadcrumbModel
│   ├── time/          ClockConfig (Clock bean, UTC), TimeZones
│   ├── id/            PublicIds (UUID v7 generator)
│   ├── crypto/        AesGcmEncryptor, EncryptionKeyRing (no JPA converter: AAD needs the row identity, ADR-025)
│   ├── text/          SlugGenerator, TextNormalizer (topic keys), SimilarityScorer (Jaro-Winkler)
│   ├── logging/       MdcKeys, SecretMaskingConverter (logback), MdcTaskDecorator
│   └── config/        JpaAuditingConfig, NodeRolesProperties, @ConditionalOnWebRole/@ConditionalOnWorkerRole
├── security/          (users, roles, login, rate-limit on login)
├── audit/
├── settings/
├── storage/
├── media/
├── ai/
├── catalog/
├── script/
├── artwork/
├── animation/
├── audio/
├── video/
├── thumbnail/
├── quality/
├── job/
├── publishing/
├── calendar/
├── analytics/
└── dashboard/
```

`src/main/resources/`:

```text
application.yml, application-local.yml, application-dev.yml, application-prod.yml, logback-spring.xml
db/migration/            V1__baseline_schema.sql ... (portable)
db/seed/local/           R__local_seed_data.sql (only on local/dev via flyway.locations)
ai/prompts/              script-standard.v1.md, script-short.v1.md, drawing-plan.v1.md, topic-suggestions.v1.md, metadata.v1.md
ai/schemas/              lesson-script.schema.json, drawing-plan.schema.json, topic-suggestions.schema.json
ai/fixtures/             mock responses (elephant script, elephant plan, ...)
artwork/parts/           part-library.json (eyes, mouths, leaves, wheels)
fonts/                   Baloo2-*.ttf, Nunito-*.ttf, OFL.txt
media/                   default intro/outro stingers (placeholder, marked), paper textures
templates/               Feature pages; Nimbus layouts/components from `nimbus-theme` JAR (see nimbus-theme-integration.md)
static/                  css/kidsklub-theme.css, js/*.js, img/  (no fork of static/nimbus/)
messages.properties
```

## 3. Module designs

### 3.1 `shared`

`BaseEntity` (a `@MappedSuperclass`):

| Field | Type | Notes |
|---|---|---|
| `id` | `Long` | `@GeneratedValue(strategy = IDENTITY)` |
| `publicId` | `UUID` | stored as `CHAR(36)`, generated in `@PrePersist` |
| `createdAt`, `updatedAt` | `Instant` | `@CreatedDate` / `@LastModifiedDate` |
| `createdBy`, `updatedBy` | `String` | username from `AuditorAware` |
| `version` | `Long` | `@Version`, optimistic locking (mutable aggregates only) |

`GlobalExceptionHandler` maps `NotFoundException` to a 404 view, `ConflictException` (including
`OptimisticLockingFailureException`) to a flash message with "reload", and validation errors to the form view.
Unexpected errors go to a generic 500 page with an error reference id, never a stack trace or secrets.

### 3.2 `security`

| Class | Responsibility |
|---|---|
| `SecurityConfig` | `SecurityFilterChain`: form login (`/login`), logout, CSRF (default on), session fixation protection, security headers (CSP, frame-deny, HSTS in prod), URL authorization by role, actuator restricted |
| `AppUser` (entity), `AppUserRole` (entity: user + `Role` enum) | Users and roles |
| `AppUserRepository` | find by username (case-insensitive) |
| `JpaUserDetailsService` | Loads users; locked/disabled flags |
| `PasswordConfig` | `DelegatingPasswordEncoder` (bcrypt default, strength 12) |
| `AdminBootstrapper` | On startup, if no users exist, creates an admin from `KIDSKLUB_BOOTSTRAP_ADMIN_USERNAME/PASSWORD` env vars (fails fast in prod if missing) |
| `LoginAttemptService` | ADR-030: Bucket4j per IP, per (username, IP) and per username; sets `locked_until`; progressive delay; generic errors |
| `LoginAuthenticationFailureHandler` | Records failure via `LoginAttemptService`, audits `LOGIN_FAILURE` / `LOGIN_LOCKOUT`, always redirects with the same flash message |
| `UserAdminController`, `UserForm`, `UserService` | CRUD users (ADMIN); `unlockAccount`, `resetMfa` (16B) |
| `MfaEnrollmentService`, `MfaVerificationFilter` | TOTP enrolment (QR + verify), session flag `MFA_VERIFIED` (16B, FR-SEC-08) |
| `CurrentUser` | Helper to get the authenticated principal |

Method security: `@EnableMethodSecurity`. Service methods carry `@PreAuthorize("hasAnyRole('ADMIN','CONTENT_MANAGER')")`,
which gives defence in depth.

### 3.3 `audit`

`AuditLog` entity (append-only). `AuditApi.record(AuditEvent)`, where `AuditEvent(action, entityType, entityPublicId,
summary, detailsJson)` takes the actor from the security context or `system`. `AuditLogController` provides a
paginated, filterable view (ADMIN). The write path uses `REQUIRES_NEW`, so an audit record survives a business
rollback where needed (for example a failed login). Detail JSON is masked by `SensitiveDataMasker`.

### 3.4 `settings`

| Class | Responsibility |
|---|---|
| `ApplicationConfiguration` entity | key, value, valueType, category, description, editable |
| `AppSettings` (api) | Typed getters with YAML defaults, overridden by DB values; cached with a short TTL and evicted on change |
| `FeatureFlags` (api) | `isEnabled(Feature)`, plus a channel-level override hook |
| `SecretResolver` (api) | `resolve(String ref)`: env var → `Environment` property; `isConfigured(ref)`. Never logs values |
| `SettingsController` | Grouped settings pages; secrets shown as ✔/✖ |
| `KidsKlubProperties` | `@ConfigurationProperties("kidsklub")`: node roles, worker limits, storage, ffmpeg, ai defaults, youtube |

### 3.5 `storage`

```java
public interface StorageService {
    StoredObjectRef put(StorageKey key, Path source, String contentType);      // idempotent by key + sha256
    StoredObjectRef put(StorageKey key, InputStream in, long length, String contentType);
    Path download(StoredObjectRef ref, Path targetDir);
    InputStream open(StoredObjectRef ref);
    URI presignedGetUrl(StoredObjectRef ref, Duration ttl);                    // local: signed app URL
    boolean exists(StorageKey key);
    void delete(StoredObjectRef ref);
}
```

| Class | Responsibility |
|---|---|
| `StorageKey` (record) | Built only via `StorageKeys` factory, e.g. `StorageKeys.projectAsset(project, version, AssetType.VIDEO, "final.mp4")`. Validates segments with `[a-z0-9._-]` and rejects `..` |
| `StoredObject` entity / `StoredObjectRepository` | Metadata row |
| `LocalFileSystemStorageService` | Root `kidsklub.storage.local.root`. Resolves with `root.resolve(key).normalize()` and asserts `startsWith(root)` (path-traversal guard) |
| `S3CompatibleStorageService` | AWS SDK v2 `S3Client` + `S3Presigner`. Multipart upload > 64 MB. Checksum mode `WHEN_REQUIRED` |
| `LocalMediaController` | `/media/{token}`: serves local files using HMAC-signed, expiring tokens (dev only) |
| `ScratchSpace` | Creates and cleans `scratch/{jobId}/` on the worker |
| `StorageHealthIndicator`, `OrphanCleanupJob` (ShedLock) | Health and cleanup of orphaned objects and abandoned scratch dirs |

### 3.6 `media`

| Class | Responsibility |
|---|---|
| `ProcessRunner` | Runs `List<String>` commands via `ProcessBuilder` (never a shell). Drains stdout/stderr on separate threads (bounded buffer, last 64 KB kept). Supports a timeout with `destroy()` then `destroyForcibly()`, a working dir, env, and a stdin stream. Returns `ProcessResult(exitCode, stdoutTail, stderrTail, duration)` |
| `FfmpegCommand` (builder) | Typed builder: `.input(Path)`, `.rawVideoInput(w,h,fps)`, `.filterComplex(FilterGraph)`, `.videoCodec(...)`, `.output(Path)`. Produces an argument list. Rejects unsanitised strings for filters (text overlays use `textfile=` with temp files rather than inline text) |
| `FfmpegClient` | `execute(FfmpegCommand, timeout, ProgressListener)`; parses `-progress pipe:1` key=value output |
| `FfprobeClient` | `probe(Path) → MediaInfo` (JSON output `-print_format json -show_streams -show_format`) |
| `FfmpegFilterAnalysis` | Runs `blackdetect`, `freezedetect`, `silencedetect`, `ebur128` and parses the stderr results |
| `MediaHealthIndicator` | Checks `ffmpeg -version` / `ffprobe -version` at startup and on health calls |
| `FfmpegProperties` | `ffmpegPath`, `ffprobePath`, `threads`, `defaultTimeout`, `x264Preset` |

### 3.7 `ai`

```java
public interface TextGenerationProvider {
    <T> StructuredResult<T> generateStructured(StructuredRequest<T> request);  // JSON-schema constrained
    TextResult generateText(TextRequest request);
    ProviderType type();
}
public interface ImageGenerationProvider { ImageResult generate(ImageRequest request); ProviderType type(); }
public interface SpeechSynthesisProvider { SpeechResult synthesize(SpeechRequest request); ProviderType type(); }
```

`StructuredRequest<T>` carries `capability` (SCRIPT, DRAWING_PLAN, TOPIC_SUGGESTION, METADATA, ARTWORK_CRITIQUE),
`promptTemplateKey`, variables, a schema resource, the target class, `correlationId` (job step id),
`idempotencyKey`, and optional `imageAttachments` (PNG bytes, used by `ArtworkCritic`; the adapter sends them as
image input parts; added by the architecture review).

**Provider fallback rule (review):** for structured content, there is no automatic failover to a *different*
provider type within a job, because outputs would differ in style and schema behaviour. A provider failure fails the
step, which is retried with backoff. Priority-based selection applies only when a job starts.

**Strict-mode subset (review):** OpenAI strict structured outputs support only a subset of JSON Schema. Keep the
schemas within it (all properties required; `additionalProperties:false`; `anyOf` for stroke kinds). Enforce
numeric bounds, lengths and grammar **server-side** in the validators, whether or not the schema can express them.

| Class | Responsibility |
|---|---|
| `AiProviderRegistry` | Resolves the active provider per capability from `ai_provider_configuration` (enabled, priority) |
| `OpenAiTextProvider`, `OpenAiImageProvider`, `OpenAiSpeechProvider` | `RestClient` adapters (see [openai-integration.md](../04-integrations/openai-integration.md)) |
| `OpenAiClientFactory` | Builds `RestClient` per config: base URL, timeouts, `Authorization: Bearer` from `SecretResolver` |
| `MockTextProvider`, `MockImageProvider`, `MockSpeechProvider` | Fixtures. Mock speech produces a WAV of estimated duration (pure Java, 150 wpm) |
| `PromptTemplateService` | Loads the active `PromptTemplate` version and renders variables (simple `{{var}}` replacement, values escaped) |
| `StructuredOutputValidator` | JSON-schema validation (networknt) |
| `AiResultCache` | Looks up `ai_usage_log` by `idempotency_key` with status SUCCESS and returns the stored response, which avoids double payment on retry |
| `AiUsageRecorder` | Persists `AiUsageLog` (tokens, characters, images, cost via `CostCalculator`) |
| `CostCalculator` | Price table from config (`kidsklub.ai.pricing.<model>.*`) as `BigDecimal` |
| `SpendGuard` | Before each call, checks the daily and monthly cap and throws `QuotaExceededException` (non-retryable) |
| `AiProviderConfigController` | CRUD and "test connection" (ADMIN) |
| `AiRetryPolicy` | Spring Retry: 429/5xx/timeouts are retryable with exponential backoff and jitter. `Retry-After` is honoured; 400/401/403 are not retried |

### 3.8 `catalog`

Entities: `ArtCategory` (self-referencing parent, lazy), `ArtTopic`, `TopicKeyword`.

| Class | Responsibility |
|---|---|
| `CategoryService` | CRUD, hierarchy validation (depth ≤ 3, no cycles), slug uniqueness, deactivate vs delete |
| `TopicService` | CRUD, status transitions (`TopicStatusPolicy`), duplicate detection |
| `TopicDuplicateDetector` | `TextNormalizer.key(title)` (lowercase, strip "how to draw", "a/an/the", punctuation, singularise) gives an exact match per category; Jaro-Winkler ≥ 0.85 across the category gives a warning |
| `TopicSuggestionService` | Calls `TextGenerationProvider` with schema `topic-suggestions`, excluding existing keys; filters duplicates; returns suggestions (not persisted until chosen) |
| `FranchiseBlocklist` | Configurable list of trademarked character and franchise names; rejects topics |
| `TopicCsvImporter` | Validated CSV import (S) |
| `CategoryController`, `TopicController` | List/search/paginate (`Pageable`, max size 100), forms, modals |
| `CategoryQueryApi`, `TopicQueryApi`, `TopicLifecycleApi` | Facades used by `script`, `video`, `dashboard` |

### 3.9 `script`

Entities: `ContentScript` (versioned per project), `VideoScene`, `DrawingStage`. The script's YouTube metadata is
stored on `ContentScript`: title, description, tags, hashtags, thumbnail concept.

| Class | Responsibility |
|---|---|
| `ScriptGenerationService` | Builds the request (topic, category guidance, format rules, duration targets, age group, difficulty), calls the provider with schema `lesson-script`, validates, and maps to entities |
| `LessonScriptDocument` (record tree) | Mirror of the JSON schema: `objective`, `intro`, `scenes[]{title, narration, durationSec, stages[]{instruction, weight}}`, `outro`, `metadata{title, description, tags, hashtags}`, `thumbnail{headline, concept}` |
| `ScriptValidator` | Domain rules: scene count (Short 3–6, Standard 6–14), narration words per second ≤ 2.7, title ≤ 100 chars, tags total ≤ 500 chars, description ≤ 5000 bytes, banned words, Flesch-Kincaid grade ≤ 4 for ages 3–8 (heuristic) |
| `ScriptVersionService` | Manual edits create a new version, and the active version pointer moves |
| `ScriptStepHandler` | `SCRIPT_GENERATION` |
| `ScriptController` | View, edit, compare versions, approve gate |

### 3.10 `artwork`

Entities: `Artwork` (versioned plan per project; status), `DrawingPath` (one row per stroke: stage, order, primitive
type, path data, stroke and fill attributes, computed length).

| Class | Responsibility |
|---|---|
| `DrawingPlan` (record tree) | `canvas{w:1000,h:1000}`, `palette[]`, `stages[]{key, title, strokes[]{id, kind: PATH/CIRCLE/ELLIPSE/RECT/POLYGON/PART, d/params, strokeWidth, strokeColor, fill: paletteRef?, fillOrder}}` |
| `DrawingPlanGenerator` | Prompt (script stages + style rules + few-shot examples) → `TextGenerationProvider` with schema `drawing-plan` |
| `DrawingPlanValidator` | Schema, bounds, primitive count, path grammar (`SvgPathParser` with whitelist `MLCQZ` absolute and relative), min/max stroke length, fills reference closed shapes, palette contrast vs background, **stage keys exactly equal to the script's stage keys** (ADR-026), free `PATH` ≤ 6 segments |
| `ArtworkCandidateService` | Generates N candidate plans (default 3), validates them, renders previews, and ranks them using `ArtworkCritic` (ADR-026) |
| `ArtworkCritic` | Optional vision-model scoring of the preview PNG (recognisability and kid-appropriateness, 1–5 with reasons). **Advisory only**; uses the `TextGenerationProvider` with image input, and a mock in tests |
| `PartLibrary` | Expands `PART` strokes (for example `eyes.round.happy` at x,y,scale) into primitives from `part-library.json` |
| `PlanNormalizer` | Rounds coordinates, converts relative to absolute, computes bounding box, recentres and scales the subject to 70 % of the canvas |
| `SvgExporter` | Plan → sanitised SVG (whitelisted elements `svg,g,path,circle,ellipse,rect,polygon`; no scripts, `href` or `style` URLs). Variants: OUTLINE, COLOURED, STAGE(n) |
| `PlanRasterPreview` | Renders the plan through `animation.api.AnimationRenderApi.renderFrame(...)` at the final state and checks non-blank ratio and bounding-box coverage |
| `SvgUploadImporter` | Uploaded SVG: size ≤ 1 MB, parsed with a hardened XML parser (no DTD/XXE), whitelist conversion to plan |
| `RasterHeroImageService` | Optional (`feature.raster-hero-image`) image-provider call for thumbnail backgrounds |
| `ArtworkStepHandler` | `ARTWORK_GENERATION` (plan + SVG export + preview) |
| `DrawingStageStepHandler` | `DRAWING_STAGE_GENERATION` (persist `DrawingPath` rows, compute lengths, export stage SVGs) |
| `ArtworkController` | Preview (SVG inline), stage gallery, regenerate, upload, gate approve |

### 3.11 `animation`

| Class | Responsibility |
|---|---|
| `Timeline` (record) | Ordered `TimelineSegment`s: `STROKE(strokeId, start, end)`, `FILL(regionId, start, end, effect)`, `HOLD`, `TRANSITION`, with frame-exact boundaries |
| `TimelineBuilder` | Inputs: plan, scene/stage mapping, per-scene narration durations, template pacing (min stroke time, max stroke speed px/s, fill duration, hold). Distributes each scene duration across its stages by weight, and strokes by arc length. If the minimum drawing time exceeds narration, narration gets padding (silence) rather than an unreadable speed-up. Produces the **full programme timeline**, including the template intro and outro, with transitions as overlaps (ADR-028) |
| `ShapeFactory` | Primitive → `Shape` (Path2D, Ellipse2D, ...), transformed from canonical 1000×1000 to a canvas area with letterbox margins per format |
| `PathMeasure` | Flattens a shape (`FlatteningPathIterator`, flatness 0.5 px), cumulative lengths, `subPath(fraction)` |
| `FrameRenderer` | Draws one frame: background (paper texture), completed strokes cache layer, current partial stroke, fills with alpha/clip wipe, optional pencil sprite at the tip, overlays. Uses `BufferedImage.TYPE_3BYTE_BGR` and `RenderingHints` (antialias, stroke pure) |
| `LayerCache` | Keeps the "committed" layer bitmap so each frame draws only the deltas, giving O(1) per frame |
| `ClipRenderer` | Iterates frames, writes BGR bytes to the FFmpeg stdin of an `FfmpegClient` process (`rawVideoInput`), producing a silent H.264 scene clip |
| `AnimationRenderApi` (impl) | `buildTimeline`, `renderClip(scene, outPath)`, `renderFrame(plan, state)` (previews, thumbnails) |
| `AnimationStepHandler` | `ANIMATION_RENDERING`: one clip per scene, uploaded as `VideoAsset(SCENE_CLIP)` |
| `AnimationPreviewController` | Browser SVG animation preview (CSS dashoffset generated from the timeline) |

### 3.12 `audio`

Entities: `VoiceProfile`, `AudioAsset` (narration per scene, mixed track), `AudioTrack` (library item: MUSIC, SFX or
JINGLE, with licence fields and a stored object).

| Class | Responsibility |
|---|---|
| `NarrationService` | For each scene: SSML-free text normalisation, then `SpeechSynthesisProvider` (voice, speed, tone instructions), then a WAV/MP3 stored object, then FFprobe duration persisted |
| `NarrationStepHandler` | `VOICE_GENERATION` (idempotent per scene: skips scenes whose `AudioAsset` exists with the same text hash and voice) |
| `AudioMixService` | Builds the full narration track (concat with gaps per timeline), selects music (category mood, licence active), mixes with `sidechaincompress` ducking (or `volume` envelopes), and applies `loudnorm` two-pass to the target LUFS |
| `AudioMixStepHandler` | `AUDIO_MIXING` |
| `AudioLibraryService`, `AudioLibraryController` | Upload music/SFX (validated type/size, FFprobe check), licence metadata required, attribution text auto-added to descriptions |
| `VoiceProfileService`, `VoiceProfileController` | CRUD voices and "preview voice" (sample sentence) |

### 3.13 `video`

Entities: `VideoProject`, `VideoTemplate`, `VideoAsset`, `CompilationItem`.

| Class | Responsibility |
|---|---|
| `VideoProjectService` | Create project (topic, format, template, voice), status transitions via `ProjectStatusMachine` (an explicit transition table) |
| `VideoProductionService` | `startProduction`, `regenerateFrom(projectId, stepType)`, `createCompilation`. Builds the step plan via `PipelineDefinition` per job type |
| `PipelineDefinition` | Ordered step types per job type plus gate insertion per feature flags |
| `RenderPlan` (record) | Template + timeline + assets, giving everything the composer needs |
| `VideoComposer` | FFmpeg graph: intro clip + scene clips (xfade transitions) + text overlays (`drawtext` with `textfile` and bundled font) + watermark overlay + outro, muxed with the mixed audio. Encoding from the template: `libx264`, `-profile:v high`, `-pix_fmt yuv420p`, `-r`, `-crf`, `-preset`, AAC `-b:a`, `-ar 48000`, `-movflags +faststart` |
| `IntroOutroRenderer` | Renders template intros and outros (logo animation via Java2D frames, or an uploaded clip) |
| `CompilationComposer` | Concatenates approved projects' scene clips with chapter title cards and a continuous music bed |
| `CompositionStepHandler` | `VIDEO_COMPOSITION` |
| `VideoTemplateService`, `VideoTemplateController` | Template CRUD; template settings JSON validated against `video-template.schema.json` |
| `ProjectController` | Project list, detail (tabs: overview, script, artwork, audio, video, QC, publishing, history), create, regenerate |

### 3.14 `thumbnail`

Entity: `Thumbnail` (variant, selected flag, stored object, template ref).

| Class | Responsibility |
|---|---|
| `ThumbnailComposer` | Java2D 1280×720: background (template gradient or raster hero), final artwork frame (via `AnimationRenderApi.renderFrame`), headline text (auto-fit, outline stroke), badge, logo. JPEG quality loop until < 2 MB |
| `ThumbnailStepHandler` | `THUMBNAIL_GENERATION` (N variants, the first selected) |
| `ThumbnailController` | Preview and select a variant |

### 3.15 `quality`

Entities: `VideoQualityReport`, `QualityCheckResult`; `ApprovalDecision` (in `quality.domain`).

| Class | Responsibility |
|---|---|
| `QualityCheck` (interface) | `CheckOutcome run(QualityContext ctx)`; `code()`; `severity()` |
| Implementations | `ResolutionCheck`, `CodecCheck`, `FrameRateCheck`, `DurationCheck`, `AudioPresenceCheck`, `LoudnessCheck`, `BlankFrameCheck`, `FrozenFrameCheck`, `NarrationSilenceCheck`, `SceneSequenceCheck`, `MetadataCheck`, `ThumbnailCheck`, `MadeForKidsFlagCheck`, `LicenceAttributionCheck` |
| `QualityService` | Runs all enabled checks, persists the report, and computes `publishable = all MANDATORY passed` |
| `QualityStepHandler` | `QUALITY_VALIDATION`; moves the project to `PENDING_APPROVAL` or `QC_FAILED` |
| `ApprovalService` | approve / reject / requestChanges. Enforces: latest report publishable, four-eyes rule, checklist complete. Audited |
| `ApprovalController` | Approvals queue and review page |

### 3.16 `job`

Entities: `VideoJob`, `VideoJobStep`.

```java
public interface JobStepHandler {
    JobStepType stepType();
    ResourceClass resourceClass();          // LIGHT (AI/HTTP), HEAVY (render), IO (upload)
    StepResult execute(JobStepContext ctx) throws Exception;
}
public record StepResult(Outcome outcome, String message, Map<String,String> outputs, Instant notBefore) {
    enum Outcome { SUCCEEDED, AWAITING_INPUT, SKIPPED, DEFERRED }   // DEFERRED: back to READY at notBefore, attempt not consumed (ADR-021)
}
```

**Fencing (ADR-021):** every heartbeat, progress write and completion is a conditional update on
(`id`, `status='RUNNING'`, `lease_owner`, `attempt`). Zero rows updated means the lease was lost: the executor
cancels the handler, kills child processes and discards outputs. `StepCompletionService` persists the handler's
domain outputs, the step outcome and the next-step promotion in **one transaction**. Lease times are derived from
database time.

| Class | Responsibility |
|---|---|
| `JobApi` / `DefaultJobService` | Create jobs with steps (one transaction, duplicate guard), cancel (cooperative flag), retry (from failed step or a chosen step: resets that step and downstream to PENDING) |
| `JobStepRegistry` | Map of `JobStepType → JobStepHandler`, built from the Spring context. Fails startup if a pipeline references a missing handler |
| `JobDispatcher` (worker) | `@Scheduled(fixedDelay)` poll. For each resource class with free permits, finds candidates (`READY`, `not_before <= now`, ordered by priority then created) and claims them via `StepClaimer` |
| `StepClaimer` | Conditional UPDATE claim (see ADR-004) |
| `StepExecutor` | Runs the handler on a bounded `ThreadPoolTaskExecutor` per resource class. Sets MDC, heartbeat, timeout watchdog and cancellation checks. Persists the outcome and promotes the next step |
| `LeaseHeartbeat` | Extends `lease_expires_at` every lease/3 with a fenced update. If it fails for ≥ 2/3 of the lease, it signals the executor to abort |
| `StepCompletionService` | Fenced completion: outputs, outcome and promotion in one transaction; handles `DEFERRED` (with a maximum deferral age per step type) |
| `WorkerNodeHeartbeat` (worker) | Upserts `worker_node` every 30 s (ADR-029) |
| `StaleLeaseRecovery` (ShedLock) | Steps with `RUNNING` and an expired lease: if attempts < max, back to `READY` with backoff; otherwise `FAILED` |
| `ResourceGuard` | Checks free disk in the scratch dir, heap usage and system load before claiming HEAVY steps |
| `RetryPolicy` | Backoff `base * 2^(attempt-1)` with ±20 % jitter, capped. Max attempts per step type from config |
| `JobController` | Job list and detail (step timeline, progress JSON endpoint for polling, retry and cancel buttons) |
| `JobMetrics` | Micrometer gauges: queue depth per type, running, failures |

Job step types (`JobStepType` enum):
`SCRIPT_GENERATION, SCRIPT_REVIEW_GATE, ARTWORK_GENERATION, ARTWORK_REVIEW_GATE, DRAWING_STAGE_GENERATION,
VOICE_GENERATION, AUDIO_MIXING, ANIMATION_RENDERING, VIDEO_COMPOSITION, THUMBNAIL_GENERATION, QUALITY_VALIDATION,
COMPILATION_ASSEMBLY, YOUTUBE_UPLOAD, YOUTUBE_THUMBNAIL_UPLOAD, YOUTUBE_VERIFY`.

### 3.17 `publishing`

Entities: `YouTubeChannel`, `OAuthCredential`, `YouTubeVideo`, `PublishingHistory`, `YouTubeQuotaUsage`.

| Class | Responsibility |
|---|---|
| `YouTubeOAuthController` | `/channels/connect` builds the authorisation URL with `state`; `/oauth2/callback/google` exchanges the code, fetches `channels.list(mine=true)` and persists the encrypted credential |
| `GoogleCredentialStore` | Load and save `OAuthCredential` (encrypted), refresh via `GoogleCredential`/`TokenResponse`. On `invalid_grant`, sets the channel status `REAUTH_REQUIRED`, audits and notifies |
| `YouTubeClientFactory` | Builds `YouTube` and `YouTubeAnalytics` clients per channel |
| `YouTubeUploadService` | Orchestrates `videos.insert` via `YouTubeResumableUploadClient` (ADR-022): persists the session URI before the first byte, chunks of 8 MiB, progress written to the step, resume and completion detection via `Content-Range: bytes */N` |
| `YouTubeResumableUploadClient` | Raw resumable protocol on `RestClient` (initiate, chunk PUT, status query). WireMock contract-tested |
| `PublishMetadataService` | Drafts `publish_metadata` from the script, template and channel at QC time, allows edits until approval, and freezes it on approval (ADR-027) |
| `ManualUploadExportService` | Builds the manual upload package (MP4, thumbnail, `metadata.txt`) and links a pasted video id (`publish_state=MANUAL`) (ADR-024) |
| `YouTubeThumbnailService` | `thumbnails.set` |
| `YouTubeMetadataMapper` | **Frozen `publish_metadata`** → `Video` resource (ADR-027). The disclosure and attribution lines are already in the frozen description. Re-enforces the limits |
| `ChannelHealthJob` (ShedLock, web) | Every 6 h: `channels.list(mine)` per channel; updates `last_verified_at` and the status |
| `TokenReEncryptionJob` | Manual ADMIN action: re-encrypts credentials whose `key_id` isn't the active key (ADR-025) |
| `QuotaLedger` | Estimates units per call and enforces a daily budget (Pacific-time day boundary, since YouTube quota resets at midnight PT) |
| `UploadStepHandler`, `ThumbnailUploadStepHandler`, `VerifyUploadStepHandler` | PUBLISH job steps (verify = `videos.list` processing status) |
| `PublishingService` | `publishNow(projectId)` or `publishScheduled(scheduleId)`. Requires `QualityApi.isPublishable` and project `APPROVED`/`SCHEDULED`. Creates the PUBLISH job |
| `ChannelController` | Channel list, connect/disconnect, defaults (privacy, made-for-kids, category id, language, time zone, auto-publish flag) |

### 3.18 `calendar`

Entities: `PublishingRule`, `PublishingSchedule`.

| Class | Responsibility |
|---|---|
| `PublishingRuleService` | CRUD of rules (channel, format, days of week, local time, category rotation) |
| `SlotGenerator` | Expands rules into concrete UTC slots for N days ahead (DST-safe) |
| `ScheduleService` | Assign project to slot (duplicate guards), unschedule, reschedule. Moves the project to `SCHEDULED` |
| `AutoFillService` (S) | Fills empty slots from the approved backlog with category rotation and no same-category repeats within N slots |
| `PublishingScheduler` (ShedLock, web role) | Every minute: schedules whose `upload_at <= now` (slot − lead time) and status `PENDING` call `PublishingApi.publishScheduled` |
| `CalendarController` | Month/week view (server-rendered grid plus JSON for the client calendar), drag to reschedule (S) |

### 3.19 `analytics`

Entities: `VideoAnalyticsSnapshot`, `ChannelAnalyticsSnapshot`.

| Class | Responsibility |
|---|---|
| `AnalyticsSyncService` | For each channel: Analytics API `reports.query` (metrics per video for the last N days), `videos.list(statistics)`; upserts daily snapshots. Unavailable metrics are stored as `NULL` with a `metrics_availability` JSON |
| `AnalyticsSyncScheduler` (ShedLock) | Daily at 03:00 UTC, plus manual trigger |
| `AnalyticsQueryService` | Roll-ups by category, format, week, and cost per 1k views (joins `ai_usage_log` via project) |
| `AnalyticsController` | Charts (Chart.js), tables |

### 3.20 `dashboard`

`DashboardService` aggregates counts through the module APIs (cached 30 s). `DashboardController` renders the cards,
charts, upcoming schedule and recent activity.

## 4. Key class diagram: job engine

```mermaid
classDiagram
    class JobApi {
      <<interface>>
      +createJob(CreateJobCommand) JobRef
      +retry(jobId, fromStep) void
      +cancel(jobId) void
      +status(jobId) JobStatusView
    }
    class JobStepHandler {
      <<interface>>
      +stepType() JobStepType
      +resourceClass() ResourceClass
      +execute(JobStepContext) StepResult
    }
    class JobDispatcher {
      -JobStepRegistry registry
      -StepClaimer claimer
      -StepExecutor executor
      -ResourceGuard guard
      +poll()
    }
    class StepClaimer { +claim(stepId, version, owner, lease) boolean }
    class StepExecutor { +submit(ClaimedStep) }
    class StaleLeaseRecovery { +recover() }
    class VideoJob { id; jobType; status; priority; progressPercent; activeProjectGuard }
    class VideoJobStep { id; stepType; status; attempt; maxAttempts; leaseOwner; leaseExpiresAt; notBefore }
    JobDispatcher --> StepClaimer
    JobDispatcher --> StepExecutor
    StepExecutor --> JobStepHandler
    VideoJob "1" *-- "many" VideoJobStep
    ScriptStepHandler ..|> JobStepHandler
    ArtworkStepHandler ..|> JobStepHandler
    AnimationStepHandler ..|> JobStepHandler
    CompositionStepHandler ..|> JobStepHandler
    UploadStepHandler ..|> JobStepHandler
```

More diagrams: [class-diagrams.md](../05-design/class-diagrams.md).

## 5. Exception handling strategy

| Exception | Where | Handling |
|---|---|---|
| `ValidationException` | services | Web: form errors. Job: non-retryable failure with details |
| `NotFoundException` | services | 404 page / failure |
| `ConflictException`, `OptimisticLockingFailureException` | services | Flash "changed by someone else, reload" |
| `ExternalServiceException(retryable=true)` | adapters | Job: retry with backoff. Web: toast "provider unavailable" |
| `ExternalServiceException(retryable=false)` | adapters | Job fails with sanitised message |
| `QuotaExceededException` | `SpendGuard`, `QuotaLedger` | Job step back to `READY` with `not_before` = next window (no attempt consumed). UI warning |
| `ProcessExecutionException` | media | Includes exit code and stderr tail (sanitised paths). Retryable once for timeouts |
| `AiOutputInvalidException` | ai | Re-prompt with errors (max 2), then non-retryable |

Messages persisted to `failure_reason` are truncated to 2,000 chars and passed through `SensitiveDataMasker`.

## 6. Configuration classes (summary)

`KidsKlubProperties` (root), `NodeRolesProperties`, `WorkerProperties` (concurrency per resource class, poll
interval, lease duration, min free disk), `StorageProperties`, `FfmpegProperties`, `AiProperties` (defaults, pricing,
spend caps), `YouTubeProperties` (client id ref, secret ref, redirect URI, upload chunk size, quota budget),
`SchedulerProperties` (cron expressions), `SecurityProperties` (four-eyes; lockout: `maxFailuresPerUsernameIp`,
`maxFailuresPerUsername`, `lockoutDuration`, `ipLoginRate`, `progressiveDelayMaxSeconds`; optional
`loginAllowedCidrs`).
