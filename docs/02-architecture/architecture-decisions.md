# Architecture Decision Records (ADR)

Format: Context → Decision → Consequences → Alternatives. Status values: **Accepted**, **Proposed**, **Superseded by ADR-x**.
Every significant deviation during implementation **must** be added here (Rule 13).

---

## ADR-001: Modular monolith, single Maven module, package-by-module
**Status:** Accepted (Phase 0)

**Context.** The platform has 14 functional modules but a small team and moderate load. The prompt asks for a modular
monolith with modules that can be extracted later.

**Decision.** Build one Spring Boot application and one Maven module, with root package `com.kidsklub` and one
top-level package per module (`catalog`, `script`, `artwork`, `animation`, `audio`, `video`, `job`, `publishing`, and
so on). Each module exposes a small public `api` subpackage (facade interfaces, DTOs, events). Everything else is
package-private by convention, and **ArchUnit tests** enforce the boundaries in CI.

**Consequences.**
- (+) Simple build, debugging and deployment.
- (+) Boundaries are enforced automatically.
- (+) Extraction later means turning `api` facades into remote clients.
- (−) Discipline is needed, but ArchUnit fails the build on violations.

**Alternatives.** A Maven multi-module build gives stronger isolation but adds build overhead too early, and can be
adopted in Phase 17. Spring Modulith is viable but adds another framework and event registry semantics; it can be
reconsidered in Phase 17. Microservices are rejected as premature (principle 10).

---

## ADR-002: Java 21 LTS + Spring Boot 3.5.x
**Status:** Accepted

**Decision.** Use Java 21 (Temurin or OpenJDK) with the latest Spring Boot **3.5.x** patch release, and Maven 3.9+.
Virtual threads stay **off** for CPU-bound render workers, and are considered for I/O-bound pollers in Phase 17.

**Consequences.** Spring Boot 4.x/Spring Framework 7 is deferred because the prompt mandates 3.x. Migration should be
evaluated in Phase 17, when Boot 3.5 OSS support nears its end.

---

## ADR-003: One artefact, role-based nodes (web / worker)
**Status:** Accepted

**Context.** Video rendering is CPU-heavy and must not starve the admin UI. The prompt recommends a separate worker
VPS.

**Decision.** Ship one executable JAR. The property `kidsklub.node.roles` (a comma list of `web` and `worker`)
controls which beans activate:
- `web` turns on MVC controllers, the security filter chain for the UI, and lightweight schedulers (publishing,
  analytics sync, cleanup) guarded by ShedLock.
- `worker` turns on the job dispatcher and step handlers, with resource guards.

Local and dev run `web,worker` in one process. Production runs `web` on VPS-1 and `worker` on VPS-2, sharing MySQL
(over the DigitalOcean VPC) and Spaces.

**Consequences.** A single build pipeline, with workers that scale horizontally. Workers still need DB access, which
is acceptable inside a private VPC.

**Alternatives.** A separate worker codebase means duplicated domain code. A message broker is deferred (ADR-004).

---

## ADR-004: Database-backed job queue with lease-based claiming; ShedLock for singleton schedulers
**Status:** Accepted

**Decision.**
- The tables `video_job` and `video_job_step` are the queue.
- A worker claims a step with a **conditional UPDATE**:
  `UPDATE video_job_step SET status='RUNNING', lease_owner=?, lease_expires_at=?, attempt=attempt+1, version=version+1 WHERE id=? AND status='READY' AND version=?`.
  A step is claimed only when one row is updated. This is portable between H2 and MySQL and needs no `SKIP LOCKED`.
- Running steps heartbeat to extend the lease. A recovery scheduler (ShedLock) returns expired leases to `READY` or
  `FAILED`.
- Singleton scheduled tasks (publishing, analytics sync, recovery, cleanup) use **ShedLock** (JDBC provider,
  `shedlock` table).
- Duplicate active jobs per project are prevented by the nullable unique column `active_project_guard`.

**Consequences.** No new infrastructure, and the queue is transactional with domain data. Throughput (dozens of
steps per minute) is far above need. Polling interval: 5 s, with immediate re-poll after a completion.

**Amended by ADR-021:**
- heartbeats and completion are fenced by (`lease_owner`, `attempt`);
- lease times come from DB time;
- a `DEFERRED` outcome is added.

**Alternatives.** Redis Streams, RabbitMQ or SQS are deferred to Phase 17, behind the `JobQueue` interface.

---

## ADR-005: Artwork strategy, hybrid structured vector drawing plan
**Status:** Accepted

**Context.** Tutorials need animatable strokes in a natural order, consistent across stages. Converting AI raster
images into faithful, ordered drawing strokes is unsolved in general. Contour tracing gives filled outlines, not
centre-line strokes, and has no meaningful drawing order.

**Strategies evaluated.**

| Strategy | Description | Animatability | Visual quality | Consistency across stages | Determinism | Verdict |
|---|---|---|---|---|---|---|
| A. AI-generated SVG | LLM emits raw SVG markup | Medium: paths exist, but order and stroke vs fill vary | Low–medium; LLMs produce malformed or odd SVG | Medium | Low | Not alone; unsafe markup must be sanitised |
| B. Raster → vector (potrace, vtracer) | Generate line-art PNG, trace it | Low: traced shapes are filled contours; no stroke order; centre-line tracing is noisy | High fidelity to raster | High (single source) | High after generation | **Optional** "reveal" animation only (wipe/mask), not stroke drawing |
| C. AI-generated intermediate raster stages | Image model draws stage 1..n | Low: stages crossfade, not draw | Medium–high | **Poor**: image models drift between stages | Low | Rejected for MVP |
| D. Structured primitives (geometry) | LLM emits a JSON **drawing plan** of primitives (ellipse, circle, bezier path, polygon) on a canonical canvas, grouped into ordered stages | **High**: every primitive is a stroke with known order and arc length | Medium; simple cartoon style suits kids' tutorials | **Perfect**: stages are cumulative subsets of one plan | High | **Primary** |
| E. Hybrid | D as source of truth, plus optional raster reference/hero (B-style) for thumbnail backgrounds, plus manual SVG upload | High | Medium–high | High | High | **Selected** |

**Decision.** Use **Strategy E**.
1. The LLM produces a `DrawingPlan` JSON matching a strict schema: a canvas 1000×1000, a palette, and stages. Each
   stage has ordered strokes, each stroke is a primitive or an SVG path `d` restricted to the commands `M L C Q Z`, and
   fills reference closed shapes.
2. The server validates and normalises the plan: schema, coordinate bounds, max primitives (≤ 120), path syntax,
   minimum stroke length, palette contrast, closed fills, and no unsafe content. It then generates a sanitised SVG
   (whitelisted elements and attributes only).
3. A rendered preview PNG is checked: non-blank pixel ratio, and the subject's bounding box covers 35–85 % of the
   canvas.
4. Optionally, the plan can reference a curated **part library** (for example `eyes.round.happy`), which is expanded
   server-side. This improves quality for hard-to-generate details.
5. Raster images from the image provider are **optional** and used only for thumbnail backgrounds or reference. They
   are never claimed to match the vector drawing.
6. An admin can upload a hand-made SVG. It is sanitised and converted into a plan (supported subset only).

**Accuracy limitations (documented, not hidden).**
- Plans are stylised, simple drawings. Complex subjects (such as realistic animals in perspective) will look
  simplified or occasionally wrong.
- There is no automated check of semantic correctness (for example "the elephant has a trunk"). That is the job of
  human review. An optional vision-model critique is listed for Phase 17.
- Raster hero images, when used, may differ in pose and details from the drawn artwork.

**Consequences.** Animation becomes deterministic and testable, and stages are always consistent. Visual quality
depends on prompt engineering and the part library, which are iterated in Phase 6 and Phase 17.

**Amended by ADR-026 (architecture review, 2026-12-07):**
- stage keys in the plan must match the script's stage keys **exactly** (the earlier "±1" tolerance is removed);
- several candidate plans are generated, with a vision-model critique used as an advisory ranking signal;
- the artwork review gate is **on by default**;
- a go/no-go feasibility spike (Phase 1B) precedes the main build.

---

## ADR-006: Java2D drawing-animation engine streaming raw frames to FFmpeg; SVG for interchange and browser preview
**Status:** Accepted

**Decision.** The `animation` module renders frames in-process with **Java2D** (headless). The engine:
- converts plan primitives into `java.awt.geom.Shape`;
- computes arc lengths with `FlatteningPathIterator`;
- draws partial strokes by truncating the flattened path at a length fraction;
- animates fills with alpha fades or clipped wipes;
- composites background, overlays and cursor.

Frames are written as `bgr24` raw bytes to FFmpeg **stdin** (`-f rawvideo -pix_fmt bgr24 -s WxH -r FPS -i -`), with no
temporary PNG sequence. The browser preview uses the same plan exported as SVG, animated with CSS
`stroke-dashoffset`.

**Consequences.**
- (+) Deterministic pixel output, no headless browser, low disk I/O, unit-testable (golden frames).
- (−) Java2D antialiasing is good but not identical to browsers; preview and final render can differ slightly, which is
  documented. OFL fonts are bundled.

**Alternatives.** Headless Chromium (Playwright) recording CSS animation is heavy, flaky at exact frame timing, and
needs a browser on the worker. A resvg/Batik per-frame SVG rasterise is slower per frame (it re-parses each time) and
needs extra handling for partial strokes. JSVG can be used to rasterise uploaded SVG previews.

---

## ADR-007: Separate editorial lifecycle (VideoProject) from production runs (VideoJob)
**Status:** Accepted

**Decision.** `VideoProject` represents *the video* (topic + format + template + voice) and its lifecycle:
`DRAFT → IN_PRODUCTION → (QC_FAILED | PENDING_APPROVAL) → (APPROVED | REJECTED) → SCHEDULED → PUBLISHING → PUBLISHED`,
plus `ARCHIVED`.

`VideoJob` represents one production run, of type `PRODUCTION`, `REGENERATION`, `COMPILATION` or `PUBLISH`, with
ordered `VideoJobStep`s. Each run produces a new **project version** of artefacts.

The prompt's single state list maps as follows: the steps are `VideoJobStep.stepType`, and the approval and
publishing states are `VideoProject.status`.

**Consequences.** Regeneration history is clean, a project can have several runs, and approvals attach to a specific
version.

---

## ADR-008: AI integration through own ports, with Spring `RestClient` adapters
**Status:** Accepted

**Decision.** The domain depends on ports in `com.kidsklub.ai.api`: `TextGenerationProvider`,
`ImageGenerationProvider`, `SpeechSynthesisProvider`. OpenAI adapters use Spring 6 `RestClient` with Jackson and
explicit DTOs. They support Structured Outputs (`response_format: json_schema`, `strict: true`), usage capture,
rate-limit header parsing, and retries via Spring Retry. Mock adapters (`provider=mock`) return fixtures.

**Alternatives.**
- Spring AI is rich, but its fast-moving API couples us to its abstractions. It can be wrapped later by an adapter.
- The official `openai-java` SDK is viable, and swappable inside the adapter without domain impact.

---

## ADR-009: Structured AI outputs with server-side validation and versioned prompt templates
**Status:** Accepted

**Decision.** Every AI generation uses a JSON Schema stored with the code (`src/main/resources/ai/schemas/*.json`) and
a **versioned prompt template** stored in table `prompt_template`, seeded from `resources/ai/prompts`. Responses are
validated in two layers:
1. JSON Schema validation, using `networknt json-schema-validator`.
2. Domain validators: length limits, counts, banned terms, franchise blocklist, reading level.

Invalid responses are retried at most twice, with validation errors fed back to the model, and then fail.

---

## ADR-010: Storage abstraction with central `stored_object` metadata and deterministic keys
**Status:** Accepted

**Decision.** `StorageService` has two implementations: `LocalFileSystemStorageService` (dev) and
`S3CompatibleStorageService` (AWS SDK v2 against DigitalOcean Spaces). Every binary is recorded in `stored_object`
(provider, bucket, key, size, SHA-256, content type). Domain tables reference `stored_object_id`. Keys are
deterministic per (project, version, asset type, name), which makes retries idempotent. Workers download inputs into
`${kidsklub.worker.scratch-dir}/{jobId}/` and upload outputs. Local paths are never persisted or shared.

---

## ADR-011: Secrets management and token encryption
**Status:** Accepted

**Decision.**
- Secrets (API keys, DB password, Google client secret, Spaces keys, encryption key) come from **environment
  variables**. In production they are loaded by systemd from `/etc/kidsklub/kidsklub.env` (`root:kidsklub`, mode
  `0640`).
- DB configuration rows hold only **secret references** (for example `OPENAI_API_KEY`), resolved through
  `SecretResolver`.
- OAuth tokens are stored encrypted with **AES-256-GCM** (random 96-bit IV, key id prefix for rotation). The key comes
  from `KIDSKLUB_ENCRYPTION_KEYS` (format `kid1:base64key,kid2:base64key`) and `KIDSKLUB_ENCRYPTION_ACTIVE_KEY`.
- In the future, secrets entered through the UI could be stored encrypted the same way (Phase 17), or in a vault.

---

## ADR-012: YouTube via Google API Java client libraries; custom OAuth "connect channel" flow
**Status:** Accepted

**Decision.** Use `google-api-services-youtube` (v3), `google-api-services-youtubeAnalytics` (v2) and
`google-oauth-client`. Admin login stays as form login. Connecting a channel is a separate authorisation-code flow
(`access_type=offline`, `prompt=consent`, `include_granted_scopes=true`) handled by `YouTubeOAuthController`, with the
`state` stored in the HTTP session. Credentials are persisted through an encrypted JPA-backed store. Uploads use the
library's resumable `MediaHttpUploader`, with a progress listener.

**Alternatives.** Spring Security `oauth2Client` is viable, but token encryption and multi-channel mapping would need
customisation anyway. A raw REST implementation means more code for resumable uploads.

**Amended by ADR-022 and ADR-023 (architecture review):**
- `videos.insert` media upload uses our own resumable-protocol client, because `MediaHttpUploader` cannot resume a
  session from another process;
- the OAuth scopes now include `youtube.force-ssl`.

---

## ADR-013: Portable Flyway migrations; H2 (MySQL mode) locally, MySQL verified via Testcontainers
**Status:** Accepted

**Decision.**
- Write DDL in a portable subset: `BIGINT AUTO_INCREMENT`, `VARCHAR`, `DECIMAL`, `DATETIME(6)`, `BOOLEAN`, `TEXT` and
  `LONGTEXT` (H2 aliases these as CLOB), and named constraints and indexes created with separate statements where
  needed.
- H2 URL: `jdbc:h2:file:./data/kidsklub;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE`.
- Vendor-specific scripts, if ever needed, go in `db/migration/{vendor}` using Flyway's `{vendor}` placeholder in
  `spring.flyway.locations`.
- **CI runs migrations and repository tests on MySQL 8.4 via Testcontainers.** H2 compatibility is not treated as
  MySQL verification.
- Primary keys are `BIGINT` surrogates. Externally visible identifiers use `public_id CHAR(36)` (UUID) for URLs and
  object keys.
- MySQL `ENUM` and `JSON` column types are avoided for portability. JSON documents are stored in `LONGTEXT` and
  validated in the application.

---

## ADR-014: Enums stored as strings
**Status:** Accepted

**Decision.** Use `@Enumerated(EnumType.STRING)` in `VARCHAR(40)` columns. Adding enum values needs no migration;
renames need a data migration.

---

## ADR-015: MapStruct for entity ↔ DTO mapping
**Status:** Accepted

**Decision.** Use MapStruct 1.6.x with `componentModel = "spring"` and `unmappedTargetPolicy = ERROR`. Entities never
leave the service layer, and controllers use form and view DTOs (records).

---

## ADR-016: Time handling
**Status:** Accepted

**Decision.** Use Java `Instant` mapped to `DATETIME(6)`, with `hibernate.jdbc.time_zone=UTC` and the JVM started
with `-Duser.timezone=UTC`. Channels store an IANA `time_zone`. Calendar rules are stored as local time plus zone and
expanded to UTC instants with `ZonedDateTime`, which is DST-safe. The UI displays times in the channel zone or the
user's zone.

---

## ADR-017: Frontend assets through WebJars, vanilla JS, no SPA
**Status:** Accepted

**Decision.** Bootstrap 5.3, Bootstrap Icons, Animate.css and Chart.js are served via WebJars
(`webjars-locator-lite`), and their versions are pinned in the POM. Progressive enhancement uses small ES modules (job
progress polling, previews, toasts). There is no build toolchain (Node) for MVP.

**Amended by ADR-031:** admin chrome (layouts, sidebar, component fragments, base CSS/JS) comes from the **`nimbus-theme`**
Maven dependency; Bootstrap WebJar versions must stay aligned with that JAR. Kids Klub–specific tokens and scripts
remain in this application.

---

## ADR-031: Nimbus theme Maven dependency for admin UI
**Status:** Accepted (documentation, pre–Phase 3)

**Context.** Kids Klub needs a consistent admin shell (sidebar, KPI cards, tables, forms, auth layout). The
`admin-theme` repository ships a reusable **Nimbus** theme core. Maintaining a duplicate `layout/main.html` and fragment
set in `kids-klub` would drift from the theme’s tested components and lint rules.

**Decision.**

- Add **`com.admintheme:nimbus-theme`** (`0.1.0-SNAPSHOT`, built from `admin-theme/nimbus-theme/`) as a Maven dependency
  starting in **Phase 3** (security + UI framework).
- Spring Boot loads `templates/nimbus/` and `static/nimbus/` from the dependency JAR.
- Component-scan **`com.admintheme.nimbus`** so `NimbusModelAdvice` is active.
- Implement **`NavigationRegistry`** once for Kids Klub routes (`KidsKlubNavigation`); do not copy `DemoNavigation`.
- Pages use **`layout:decorate="~{nimbus/layouts/…}"`** and compose **`nimbus/components/*`** fragments.
- **Branding:** override Nimbus CSS variables in host-only `static/css/kidsklub-theme.css` per [ui-ux-design.md](../05-design/ui-ux-design.md);
  do not fork theme files inside the JAR.
- **Install** the library locally with `mvn install` in `admin-theme/nimbus-theme` until it is published to a registry.

**Consequences.**

- (+) Shared component library, dark mode, and accessibility patterns from Nimbus.
- (+) Theme fixes propagate via dependency version bumps.
- (−) Depends on sibling repo build (or private artifact) in CI.
- (−) `nimbus-theme` is compiled against Spring Boot **3.5.x**; Kids Klub stays on 3.5 per ADR-002 (compatible with
  `NimbusModelAdvice` and Thymeleaf 3.1 rules).

**Alternatives.** Copy theme-dist zip into `src/main/` (rejected: harder to update). Build a custom layout from scratch
(rejected: duplicates Phase 3 scope). Depend on the full `admin-theme` demo artifact (rejected: pulls demo controllers and
sample data).

---

## ADR-018: Mock providers and feature flags
**Status:** Accepted

**Decision.** Each provider type has a `mock` implementation that is active by default in the `local` profile and in
tests. Feature flags live in `application_configuration` (key `feature.*`) with defaults in YAML, read through
`FeatureFlags`. Initial flags: `feature.gate.script-review`, `feature.gate.artwork-review`,
`feature.raster-hero-image`, `feature.compilation`, `feature.auto-publish` (channel-level as well), and
`feature.sound-effects`.

**Amended (architecture review):**
- `feature.gate.artwork-review` defaults to **true**, because rendering a full video from unrecognisable artwork
  wastes money and reviewer time;
- `feature.gate.script-review` stays false;
- `feature.youtube-publish` defaults to false and `kidsklub.youtube.dry-run` to true outside production.

---

## ADR-019: Rate limiting with Bucket4j (in-memory, per node)
**Status:** Accepted

**Decision.** Apply rate limits to the login endpoint, generation triggers, AI suggestion requests and OAuth
endpoints. In-memory buckets are sufficient while there is a single web node. A distributed (JDBC/Redis) backend can
be added in Phase 17.

Login-specific brute-force rules (dual buckets, account lock, progressive delay, generic errors) are in **ADR-030**.

---

## ADR-020: Bundled OFL fonts and brand assets
**Status:** Accepted

**Decision.** Bundle open-licence fonts (Baloo 2 for headings, Nunito for body, both SIL OFL) under
`resources/fonts` with their licence files, so text renders identically on Windows and Linux.

---

## ADR-021: Fenced step completion, lease loss handling and DEFERRED outcome
**Status:** Accepted (architecture review)

**Context.** A lease can expire while a step is still running, for example after a long GC pause, a DB outage
during heartbeats, or clock skew between nodes. Recovery then returns the step to READY, and a second worker may run
it concurrently. Without fencing, the stale worker could later overwrite the outcome. Separately, quota waits and
YouTube processing polls must not block a thread or consume attempts.

**Decision.**
- **Fencing token = (`lease_owner`, `attempt`).** Every heartbeat, progress update and completion is a conditional
  UPDATE `... WHERE id=? AND status='RUNNING' AND lease_owner=? AND attempt=?`. If 0 rows are updated, the worker has
  **lost the lease**: it cancels the handler, destroys child processes, discards its outputs (it never commits domain
  rows) and logs `LEASE_LOST`.
- Heartbeat failure: if a heartbeat cannot be written for ≥ 2/3 of the lease duration, the executor aborts the
  handler itself, before recovery can hand the step to someone else.
- Lease timestamps use **database time**, not node clocks, which avoids cross-node skew. The portable approach is
  `SELECT CURRENT_TIMESTAMP(6)` once per poll or heartbeat, then compute offsets from that value. Date-arithmetic SQL
  differs between H2 and MySQL, so don't use it. Nodes also run chrony.
- Handlers write domain outputs **in the same transaction as the fenced completion** (`StepCompletionService`), or
  upsert them idempotently by deterministic key, so a duplicate execution cannot create two artefact rows.
- `StepResult.Outcome` gains `DEFERRED(notBefore, reason)`: the step returns to READY with `not_before`, **without**
  consuming an attempt. It is used for quota waits, YouTube processing polls and rate-limit windows, and has a
  per-step maximum deferral age (for example 24 h), after which the step fails.
- Step promotion (next step READY, or job SUCCEEDED and guard cleared) happens in the same transaction as the fenced
  completion.

**Consequences.** At-least-once execution is preserved, and duplicates become harmless. Handlers must be idempotent
(already required by ADR-010 deterministic keys).

---

## ADR-022: Own resumable-upload client for YouTube `videos.insert`
**Status:** Accepted (architecture review)

**Context.** `MediaHttpUploader` resumes only within a single process and does not expose or accept a session URI
for cross-process resume. If a worker crashes after YouTube completes the upload but before the video id is
persisted, a naive retry creates a **duplicate public video**.

**Decision.** `YouTubeResumableUploadClient` implements the documented resumable protocol on Spring `RestClient`
(or `java.net.http`):
1. Initiate with `POST …/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status` using the metadata JSON,
   and get `Location`.
2. **Persist the session URI** (encrypted, in `youtube_video.upload_session_uri_enc`) **before sending any bytes**.
3. Upload chunks with `PUT` (multiples of 256 KiB, default 8 MiB), persisting `bytes_uploaded` after each `308`.
4. On retry, query with `PUT` and `Content-Range: bytes */{total}`:
   - `308` plus `Range` means resume;
   - `200`/`201` means **the upload already completed**, so take the video id from the body (no duplicate);
   - `404`/`410` means the session expired (about 1 week), so start a new session.

The Google client library is still used for all non-media calls (`videos.list`, `thumbnails.set`, `channels.list`,
analytics). The description marker search from sequence diagram #11 is kept only as a last-resort check when the
session URI was never persisted.

**Consequences.** About 200 lines of protocol code with WireMock contract tests, and duplicate uploads are prevented
by construction.

---

## ADR-023: OAuth scopes and consent-screen publishing status
**Status:** Accepted (architecture review)

**Decision.**
- **Scopes:** `youtube.upload`, `youtube.force-ssl` and `yt-analytics.readonly`.
  - `force-ssl` is required for `videos.update` (reschedule or unschedule) and `playlistItems.insert`. It also
    covers read access, so `youtube.readonly` is dropped.
  - All three are *sensitive* (not *restricted*) scopes.
- **Consent screen:** move to *In production* **before** any end-to-end testing longer than a few days. Refresh tokens
  issued while the app is in *Testing* expire after 7 days.
- An app that is *In production* but unverified shows an "unverified app" warning and is capped at 100 users. That is
  acceptable for an internal tool where only the channel owner connects. Verification is still pursued, but it is
  **not on the critical path** (verify the current Google policy at the time).

---

## ADR-024: Single scheduling strategy (YouTube `publishAt`) plus a manual-upload fallback
**Status:** Accepted (architecture review)

**Context.** The DDL (`publishing_schedule.upload_at`, `SCHEDULED_ON_YOUTUBE`) and sequence diagram #12 assumed an
upload in advance with `publishAt`. A draft Phase 14 prompt added a second app-triggered strategy, which doubled the
code paths. Separately, unaudited API projects are **locked to private**, so neither strategy can publish publicly
until the audit passes.

**Decision.**
- One strategy: at `upload_at = slot_at − channel.upload_lead_time_minutes`, upload as `private` with
  `status.publishAt = slot_at`. Reschedule or unschedule via `videos.update`.
- Only when `youtube.api-audited=true` (a config flag set by the admin after approval) can schedules and "publish now
  as public" be created. Otherwise only *private* uploads are offered.
- **Manual-upload export (fallback, MVP):** for an APPROVED project, the operator can download an "upload package"
  containing the final MP4, the selected thumbnail, and `metadata.txt` (title, description, tags, made-for-kids and
  synthetic-media values). They upload it via YouTube Studio, then paste back the video id to link it
  (`publish_state = MANUAL`). This keeps go-live independent of the audit timeline.
- Schedulers that only create jobs (publishing dispatcher, analytics sync) run on the **web** role (ADR-003).

---

## ADR-025: Encrypted value format and associated data
**Status:** Accepted (architecture review)

**Decision.**
- All encrypted columns (OAuth tokens, upload session URIs) use a self-describing string
  `v1:{kid}:{base64(iv‖ciphertext‖tag)}`.
- AAD = `{table}:{rowPublicIdOrChannelPublicId}:{column}`, which binds the ciphertext to its row and column, so it
  can't be swapped between rows.
- `oauth_credential.key_id` is kept as a denormalised column, so the re-encryption job can find rows that use old
  keys.
- Encryption is applied explicitly in the owning store (`GoogleCredentialStore`, `YouTubeUploadService`), not through
  a JPA `AttributeConverter`, because a converter can't see the row identity needed for the AAD.
- The format replaces the AAD = key-id-only sample in `google-oauth-integration.md`.

---

## ADR-026: Reliable original artwork from a single topic
**Status:** Accepted (architecture review). Amends ADR-005.

**Context.** The central product risk: can an LLM reliably produce a *recognisable, original, tutorial-friendly*
drawing from only a topic? LLMs are weak at precise coordinate geometry, and raw Bézier output is often lumpy or
mis-proportioned. Image models draw well but can't provide stroke order or consistent stages.

**Decision.** The goal is not "the LLM draws anything". It is "the LLM composes simple, kid-tutorial drawings
within a constrained grammar, with human approval":
1. **Constrain the domain:** MVP categories are those suited to simple-shape construction (animals in cartoon style,
   fruit, vehicles, flowers, objects, emoji-style faces). Topics flagged *complex* (realistic people, perspective
   scenes) are rejected or marked HARD and require an uploaded SVG.
2. **Shape-first grammar:** the prompt and schema favour primitives (`CIRCLE`, `ELLIPSE`, `RECT`, `POLYGON`) and
   `PART`s over free paths. A curated **part library** supplies the hard details (eyes, mouths, ears, tails, wheels,
   petals, leaves). Free `PATH` strokes are limited to simple curves (≤ 6 segments each).
3. **Candidates and ranking:** generate N=3 candidate plans (one call with `n` or three calls) and validate them
   deterministically. Render each to PNG, then ask a **vision-capable model** to score it for recognisability and
   kid-appropriateness (1–5 with reasons). This is **advisory**: it ranks candidates, but never auto-approves.
4. **Human artwork gate on by default:** the reviewer picks a candidate, regenerates, or uploads an SVG. The cost of
   a rejected plan is about $0.01–0.05, versus minutes of rendering.
5. **Fallbacks:** admin SVG upload (supported subset) and a curated **seed gallery** of hand-checked plans, which
   provide few-shot examples and can be reused as variations.
6. **Measurable gate:** the Phase 1B spike must reach ≥ 70 % "recognisable" (human-judged) on a 20-topic evaluation
   set with the shape-first grammar. Otherwise, the product pivots before Phase 6: an SVG-upload-first workflow with
   AI only for script, narration and metadata. Both outcomes keep the rest of the architecture unchanged.

**Consequences.** Reliability comes from constraints, ranking and human review, not from assuming that the model is
capable. The docs never claim generated artwork reproduces any source illustration.

---

## ADR-027: Approved publish metadata snapshot
**Status:** Accepted (architecture review)

**Context.** Title, description, tags and flags could be edited after approval, so the published metadata might not
be what the reviewer approved.

**Decision.**
- New table `publish_metadata` (one row per project version): it is drafted from the script, template and channel
  defaults at QUALITY_VALIDATION, and is editable until approval. Editing re-runs only `MetadataCheck` and
  `MadeForKidsFlagCheck`.
- Approval **freezes** it (`frozen_at`, `approval_decision_id`), and the upload uses only the frozen row.
- Post-approval changes require a new approval (the status goes back to PENDING_APPROVAL), but not a re-render.

---

## ADR-028: The timeline is the single source of truth for audio/video alignment
**Status:** Accepted (architecture review)

**Decision.**
- `TimelineBuilder` produces the **full programme timeline**: the template intro, script scenes (INTRO, DRAWING,
  COLOURING, SHOWCASE, OUTRO) and the template outro.
- Transitions are modelled as overlaps: each `xfade` of duration `t` shortens the programme by `t`, and the next
  segment's start time is reduced accordingly.
- `AudioMixService` mixes narration, music and jingles against these absolute programme times, so the mix length
  equals the programme length. `VideoComposer` uses the same offsets for `xfade`.
- Tests assert that the mix duration and the composed video duration match within 1 frame.

---

## ADR-029: No notification table; worker heartbeat table
**Status:** Accepted (architecture review)

**Decision.**
- In-app alerts are **derived by queries**: failed jobs, QC_FAILED projects, pending approvals older than 48 h,
  channels needing re-auth, and quota warnings. They're shown in a top-bar dropdown and on the dashboard, and emailed
  optionally. No notification table is needed for MVP.
- A small `worker_node` table (heartbeat every 30 s: node id, roles, version, free scratch disk, running steps)
  gives the web node visibility into separate worker droplets for the dashboard and health checks.

---

## ADR-030: Login brute-force protection, account lockout and MFA at go-live
**Status:** Accepted (login-hardening update)

**Context.** The admin console holds YouTube OAuth tokens, provider secrets and publishing controls. Online password
guessing, credential stuffing and distributed sprays must be slowed and capped. Lockout alone does not stop an
attacker who already has the correct password (phishing, reuse). User enumeration via different error messages aids
targeted attacks.

**Decision.**
- **`LoginAttemptService`** uses Bucket4j with **three independent limits** (defaults in `SecurityProperties`, overridable
  via `kidsklub.security.lockout.*`):
  1. **Per client IP** — cap `POST /login` at **30 requests / 15 min** (returns HTTP 429 or redirects to login with a
     generic rate message; does not reveal whether the username exists).
  2. **Per (normalized username, IP)** — after **5 failed** authentication attempts in **15 min**, reject further
     attempts from that pair until the window resets (bucket exhausted).
  3. **Per username (global)** — after **10 failed** attempts from **any** IP in **15 min**, set `app_user.locked_until =
     now + 15 min`** (DB time). `JpaUserDetailsService` treats `locked_until > now` as locked.
- **Progressive delay:** before validating credentials, sleep `min(2^(consecutiveFailures-1), 8)` seconds (capped at
  8 s) based on the per-username counter, to slow sprays without locking shared NAT users too aggressively.
- **Generic failure response:** always *"Invalid username or password."* for wrong password, unknown username, disabled
  user, or locked account (until lock expires). Successful login clears per-username and per-(username,IP) counters.
- **Audit:** `LOGIN_FAILURE` (username attempted, client IP hashed or truncated in details JSON), `LOGIN_LOCKOUT`,
  `LOGIN_SUCCESS`, `LOGIN_UNLOCK` (admin action). Optional derived alert when ≥ 3 lockouts in 24 h (reuse ADR-029 alert
  queries).
- **ADMIN unlock:** `UserService.unlockAccount(publicId)` clears `locked_until` and audits `LOGIN_UNLOCK`. Document
  emergency recovery: second ADMIN, or controlled bootstrap env vars only on a blank DB.
- **Password policy:** minimum **12** characters for all users; bcrypt strength **12** (existing). No composition rules
  beyond length (NIST SP 800-63B style).
- **MFA (FR-SEC-08):** before production go-live (Phase 16B), **TOTP** enrolment is mandatory for every user with role
  `ADMIN`. Store `totp_secret_encrypted` on `app_user` (ADR-025 AAD `app_user:{publicId}:totp_secret`). After enrolment,
  prod requires a second factor on each new session. Other roles: MFA optional until enabled. Recovery: ADMIN clears
  the secret; user re-enrols.
- **Optional network control (FR-SEC-09):** Apache `Require ip` or `kidsklub.security.login-allowed-cidrs` (empty = allow
  all) for `/login` only.

**Consequences.** In-memory buckets do not share state across multiple web nodes (see ADR-019 Phase 17 note). MFA adds
a migration and UX in 16B. CAPTCHA is deferred to Phase 17 if MFA plus IP allowlist are insufficient.

**Alternatives.** reCAPTCHA on login (deferred); email-based unlock (no SMTP in MVP); SSO (deferred).

---

## ADR template (for new decisions)

```markdown
## ADR-0NN: <title>
**Status:** Proposed | Accepted | Superseded
**Context.** ...
**Decision.** ...
**Consequences.** ...
**Alternatives.** ...
```
