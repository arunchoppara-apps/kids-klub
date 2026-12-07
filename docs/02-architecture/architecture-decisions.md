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

---

## ADR-018: Mock providers and feature flags
**Status:** Accepted

**Decision.** Each provider type has a `mock` implementation that is active by default in the `local` profile and in
tests. Feature flags live in `application_configuration` (key `feature.*`) with defaults in YAML, read through
`FeatureFlags`. Initial flags: `feature.gate.script-review`, `feature.gate.artwork-review`,
`feature.raster-hero-image`, `feature.compilation`, `feature.auto-publish` (channel-level as well), and
`feature.sound-effects`.

---

## ADR-019: Rate limiting with Bucket4j (in-memory, per node)
**Status:** Accepted

**Decision.** Apply rate limits to the login endpoint, generation triggers, AI suggestion requests and OAuth
endpoints. In-memory buckets are sufficient while there is a single web node. A distributed (JDBC/Redis) backend can
be added in Phase 17.

---

## ADR-020: Bundled OFL fonts and brand assets
**Status:** Accepted

**Decision.** Bundle open-licence fonts (Baloo 2 for headings, Nunito for body, both SIL OFL) under
`resources/fonts` with their licence files, so text renders identically on Windows and Linux.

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
