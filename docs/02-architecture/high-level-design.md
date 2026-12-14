# High-Level Design

## 1. Technology stack

Authoritative stack for Kids Klub Studio. Exact dependency versions chosen during implementation are recorded in
[implementation-decisions.md](../06-implementation/implementation-decisions.md). Deeper deployment notes:
[deployment-architecture.md](deployment-architecture.md).

### 1.1 Quick reference

| Layer | Choice | Version policy | Justification |
|---|---|---|---|
| Language | Java 21 LTS | Temurin/OpenJDK 21 | LTS, records, pattern matching, mandated |
| Framework | Spring Boot 3.5.x (MVC, Data JPA, Security, Validation, Actuator, Thymeleaf, Retry) | latest 3.5 patch | Mandated 3.x; most mature 3.x line ([ADR-002](architecture-decisions.md#adr-002-java-21-lts--spring-boot-35x)) |
| Build | Maven 3.9 + Maven Wrapper | — | Mandated |
| ORM | Hibernate 6 (via Boot) | managed | — |
| Migrations | Flyway (core + `flyway-mysql`) | managed | Mandated; portable SQL ([ADR-013](architecture-decisions.md#adr-013-portable-flyway-migrations-h2-mysql-mode-locally-mysql-verified-via-testcontainers)) |
| DB | H2 2.x (local/dev), MySQL 8.4 LTS (prod) | — | Mandated; 8.4 is the current MySQL LTS line |
| Mapping | MapStruct 1.6 | — | Compile-time, explicit |
| Scheduling | Spring Scheduler + ShedLock 5/6 (JDBC) | — | Mandated |
| Rate limiting | Bucket4j | — | Simple, in-memory |
| JSON schema | networknt json-schema-validator | — | Validate AI output |
| HTTP client | Spring `RestClient` | managed | No extra deps; testable with WireMock |
| AI | OpenAI (Chat Completions/Responses, Images, Audio Speech) | models in config | Mandated; abstraction ([ADR-008](architecture-decisions.md#adr-008-ai-integration-through-own-ports-with-spring-restclient-adapters)) |
| Animation | Java2D (headless) | JDK | Deterministic ([ADR-006](architecture-decisions.md#adr-006-java2d-drawing-animation-engine-streaming-raw-frames-to-ffmpeg-svg-for-interchange-and-browser-preview)) |
| SVG parsing/raster (uploads, previews) | JSVG (`com.github.weisj:jsvg`) | — | Lightweight, fast |
| Media | FFmpeg / FFprobe 6.x+ (CLI) | OS package | Mandated |
| YouTube | google-api-services-youtube v3, youtubeAnalytics v2, google-oauth-client | — | Resumable upload support ([ADR-012](architecture-decisions.md#adr-012-youtube-via-google-api-java-client-libraries-custom-oauth-connect-channel-flow)) |
| Object storage | AWS SDK for Java v2 (`s3`) → DigitalOcean Spaces | — | S3-compatible |
| UI | **nimbus-theme** (`com.admintheme:nimbus-theme`) + Thymeleaf, Bootstrap 5.3 WebJars, Animate.css, Chart.js 4 | pinned | [ADR-031](architecture-decisions.md#adr-031-nimbus-theme-maven-dependency-for-admin-ui) |
| Logging | SLF4J + Logback, `logstash-logback-encoder` (prod JSON) | — | Structured logs |
| Testing | JUnit 5, Mockito, AssertJ, Spring Boot Test, MockMvc, Testcontainers (MySQL), WireMock, ArchUnit, JaCoCo | — | Mandated + boundary tests |

### 1.2 Application architecture

| Topic | Choice | Notes |
|---|---|---|
| Deployment unit | **Modular monolith** | One Spring Boot app, one Maven module, package-per-domain ([ADR-001](architecture-decisions.md#adr-001-modular-monolith-single-maven-module-package-by-module)) |
| Artifact | `com.kidsklub:kids-klub` | Root package `com.kidsklub` |
| Module boundaries | `*.api` facades + **ArchUnit** | Cross-module calls only through public `api` subpackages |
| Node roles | `web`, `worker`, or both | Same JAR; `kidsklub.node.roles` activates controllers vs job handlers ([ADR-003](architecture-decisions.md#adr-003-one-artefact-role-based-nodes-web--worker)) |
| Job orchestration | DB lease queue + ShedLock | Tables `video_job` / `video_job_step`; singleton schedulers use JDBC ShedLock ([ADR-004](architecture-decisions.md#adr-004-database-backed-job-queue-with-lease-based-claiming-shedlock-for-singleton-schedulers)) |
| Virtual threads | Off (MVP) | CPU-bound render workers; I/O pollers may revisit in Phase 17 ([ADR-002](architecture-decisions.md#adr-002-java-21-lts--spring-boot-35x)) |
| Code style | Lombok (limited), Spotless | Palantir Java Format; constructor injection — see [coding-standards.md](../06-implementation/coding-standards.md) |

### 1.3 Application core

| Component | Technology |
|---|---|
| Runtime | Java 21 LTS (Temurin/OpenJDK) |
| Framework | Spring Boot 3.5.x: Web MVC, Data JPA, Security, Validation, Actuator, Thymeleaf, Retry |
| Persistence API | Hibernate 6, Spring Data JPA |
| DTO mapping | MapStruct 1.6 (+ Lombok on entities/handlers per coding standards) |
| Build | Maven 3.9+, Maven Wrapper, `maven-enforcer-plugin` (Java 21) |
| Configuration | `application.yml` profiles, `@ConfigurationProperties` records, environment variables |
| Scheduling | `@Scheduled` + ShedLock 5/6 (JDBC provider, `shedlock` table) |
| HTTP to providers | Spring `RestClient` |
| Login rate limits | Bucket4j (in-memory; ADR-030) |
| AI output validation | networknt `json-schema-validator` |

### 1.4 Data and persistence

| Environment | Database | Notes |
|---|---|---|
| Local / dev (default) | **H2 2.x** file | `MODE=MySQL`, `./data/`; console `/h2-console` local only |
| Production | **MySQL 8.4 LTS** | On web VPS or DigitalOcean Managed MySQL; JDBC over VPC from worker |
| CI / parity | H2 (unit) + **Testcontainers MySQL 8.4** | **MySQL is authoritative** for dialect, guards, and claim SQL |
| Migrations | **Flyway** | Portable SQL under `classpath:db/migration`; local seed via `db/seed/local` |
| JPA policy | `ddl-auto=validate`, `open-in-view=false`, UTC `Instant` timestamps | See [database-design.md](../03-database/database-design.md) |

### 1.5 Web UI (server-rendered admin)

| Layer | Technology |
|---|---|
| Theme library | **`com.admintheme:nimbus-theme`** (sibling `admin-theme/nimbus-theme` module) — layouts, components, base CSS/JS ([ADR-031](architecture-decisions.md#adr-031-nimbus-theme-maven-dependency-for-admin-ui), [integration guide](../05-design/nimbus-theme-integration.md)) |
| Views | **Thymeleaf** + **Layout Dialect**; pages `layout:decorate` Nimbus layouts |
| CSS / icons / motion | **Bootstrap 5.3** + **Bootstrap Icons** (WebJars, versions aligned with Nimbus), **Animate.css** |
| Charts | **Chart.js 4** via WebJar + `Nimbus.charts.create` |
| Host assets | `static/css/kidsklub-theme.css` (brand tokens), `static/js/*` domain scripts; WebJars Locator Lite |
| Rendering fonts | **Baloo 2**, **Nunito** under `fonts/` for Java2D; admin UI uses Nimbus Inter unless overridden in host CSS |
| Navigation | App implements **`NavigationRegistry`** (`KidsKlubNavigation`) |
| Interaction model | Spring MVC forms, flash messages, server-side validation — no SPA in MVP |

### 1.6 AI and artwork

| Area | Technology |
|---|---|
| Primary provider | **OpenAI** — structured text, images, speech |
| Integration pattern | Port interfaces + **mock** + OpenAI adapters ([ADR-008](architecture-decisions.md#adr-008-ai-integration-through-own-ports-with-spring-restclient-adapters)) |
| Model IDs | Config / `ai_provider_configuration` (not hard-coded) |
| Lesson artwork | LLM **drawing-plan JSON** → validate → sanitised SVG; stages are cumulative subsets of one plan ([ADR-005](architecture-decisions.md#adr-005-artwork-strategy-hybrid-structured-vector-drawing-plan)) |
| SVG handling | **JSVG** for uploads and previews; export is server-generated, whitelisted markup |
| Raster AI images | Optional hero/thumbnail backgrounds only — not stroke animation source |

### 1.7 Media pipeline

| Stage | Technology |
|---|---|
| Frame drawing | **Java2D** headless; stream raw frames to encoders ([ADR-006](architecture-decisions.md#adr-006-java2d-drawing-animation-engine-streaming-raw-frames-to-ffmpeg-svg-for-interchange-and-browser-preview)) |
| Process execution | `ProcessBuilder` with argument lists only (no shell strings) |
| Encode / probe / filter | **FFmpeg** and **FFprobe 6.x+** (`media` module) |
| Worker scratch | Local disk (`./scratch` locally; `/var/lib/kidsklub/scratch` in prod) |

Optional Phase 17: **vtracer** / **potrace** as CLI for raster-reveal only. **No Python** application code in MVP.

### 1.8 YouTube, Google, and storage

| Concern | Technology |
|---|---|
| Channel auth | **Google OAuth 2.0** (authorization code flow, encrypted refresh tokens) |
| Publishing | **YouTube Data API v3** (resumable upload, metadata, thumbnails) |
| Metrics | **YouTube Analytics API v2** |
| Client libraries | Google API Java Client (`google-api-services-youtube`, Analytics, OAuth) ([ADR-012](architecture-decisions.md#adr-012-youtube-via-google-api-java-client-libraries-custom-oauth-connect-channel-flow)) |
| Object storage (prod) | **AWS SDK for Java v2 (S3)** → **DigitalOcean Spaces** |
| Object storage (local) | Filesystem under `./storage` |
| S3 contract tests | **Testcontainers MinIO** |

### 1.9 Security

| Control | Technology / approach | Phase |
|---|---|---|
| Web authZ/authN | Spring Security: form login, session, CSRF, role-based URLs | 3+ |
| Passwords | BCrypt (strength 12), `DelegatingPasswordEncoder` | 3 |
| OAuth token storage | AES-GCM key ring; keys from env only | 12 |
| Login abuse | Bucket4j + progressive delay + per-username lockout (ADR-030) | 3 |
| Admin MFA (prod) | **TOTP (RFC 6238)** mandatory for ADMIN | 16B |
| Optional network hardening | Login IP allowlist (Apache `Require ip` or app filter) | 16B |
| Secrets | Environment variables and systemd env files only — never in git or logs | all |

### 1.10 Hosting and operations

| Topic | Choice |
|---|---|
| Cloud region | **DigitalOcean** (recommended **BLR1**), private VPC between nodes |
| OS | **Ubuntu 24.04 LTS** |
| Web tier | **Apache 2** + **Certbot** → Spring Boot on `127.0.0.1` |
| Process manager | **systemd** (`kidsklub-web`, `kidsklub-worker`) |
| Topology | VPS-1: `web` + MySQL + Apache; VPS-2: `worker` + FFmpeg |
| Logging | Logback; prod **JSON** via `logstash-logback-encoder` + rolling files |
| Health / metrics | Spring Actuator (`health`, `info`, `metrics`; Prometheus optional Phase 17) |
| Backups | `mysqldump` and artefacts → Spaces — [production-deployment.md](../07-deployment/production-deployment.md) |

### 1.11 Testing, quality, and CI

| Level | Tooling |
|---|---|
| Unit / slice | JUnit 5, Mockito, AssertJ, `@WebMvcTest`, `@DataJpaTest` |
| Integration | `@SpringBootTest`, Testcontainers (MySQL, MinIO), WireMock |
| Media | Real FFmpeg in CI (`apt install ffmpeg`); `@EnabledIf` locally if missing |
| Architecture | ArchUnit (layers, no cycles, module APIs) |
| Coverage | JaCoCo (gates increase after Phase 2) |
| Formatting | Spotless + Palantir Java Format |
| CI | **GitHub Actions** (Ubuntu 24.04, Temurin 21, `./mvnw verify`) |
| Dependencies | **Dependabot** for Maven and Actions |

Details: [testing-strategy.md](../06-implementation/testing-strategy.md).

### 1.12 Runtime profiles

| Profile | Database | Storage | AI | Node roles | Typical host |
|---|---|---|---|---|---|
| `local` | H2 file | `./storage` | mock (switchable) | `web,worker` | Developer PC |
| `dev` | H2 or optional MySQL | local or Spaces `dev/` | real (capped) | `web,worker` | Dev VPS |
| `prod` | MySQL 8.4 | Spaces `prod/` | real | split `web` / `worker` | DigitalOcean |
| `test` | H2 in-memory (+ Testcontainers in ITs) | temp dir | mock + WireMock | — | CI |

See [environment-configuration.md](../07-deployment/environment-configuration.md).

### 1.13 Out of scope for MVP

Deferred unless an ADR says otherwise:

- Microservices, message brokers (Redis/RabbitMQ/SQS) — Phase 17 behind `JobQueue`
- Maven multi-module / Spring Modulith
- Python services; AI-generated music (curated licensed library instead)
- Admin SSO; SPA front end
- Automated captions (Phase 17)
- Distributed rate-limit store and CAPTCHA on login (Phase 17 backlog)

## 2. System context

```mermaid
flowchart LR
    subgraph Users["Adult operators"]
        A[Admin]
        CM[Content Manager]
        RV[Reviewer]
    end
    KKS["Kids Klub Studio<br/>(Spring Boot modular monolith)"]
    OAI["OpenAI API<br/>(LLM, Images, TTS)"]
    YT["YouTube Data API v3<br/>+ Analytics API v2"]
    GO["Google OAuth 2.0"]
    DOS["DigitalOcean Spaces<br/>(S3-compatible)"]
    DB[("MySQL 8.4 / H2")]
    FF["FFmpeg / FFprobe<br/>(local processes)"]
    Viewers["YouTube audience<br/>(children & parents)"]

    A & CM & RV -->|HTTPS, browser| KKS
    KKS -->|REST/JSON| OAI
    KKS -->|REST, resumable upload| YT
    KKS -->|OAuth code flow| GO
    KKS -->|S3 API| DOS
    KKS -->|JDBC| DB
    KKS -->|ProcessBuilder| FF
    YT --> Viewers
```

## 3. Logical architecture (layers and modules)

```mermaid
flowchart TB
    subgraph Presentation["1. Web Presentation Layer"]
        UI["Thymeleaf views + controllers<br/>(dashboard, catalog, projects, jobs, approvals, calendar, analytics, settings)"]
    end
    subgraph Application["2. Application / Orchestration Layer"]
        ORCH["VideoProductionOrchestrator<br/>JobEngine (dispatcher, step registry)"]
    end
    subgraph Domain["Domain modules"]
        CAT["3. Content Mgmt<br/>catalog + script"]
        AIM["4. AI Integration<br/>ai"]
        ART["5. Artwork<br/>artwork"]
        ANI["6. Drawing Animation<br/>animation"]
        AUD["7. Audio<br/>audio"]
        VID["8. Video Rendering<br/>video + thumbnail + quality"]
        PUB["9. Publishing<br/>publishing"]
        ANL["10. Analytics<br/>analytics"]
        SCH["11. Scheduling<br/>calendar + schedulers"]
    end
    subgraph Infra["Infrastructure"]
        PER["12. Persistence<br/>JPA repositories, Flyway"]
        EXT["13. External Integration<br/>OpenAI, Google, S3, FFmpeg adapters"]
        STO["storage"]
        MED["media (process runner, ffmpeg, ffprobe)"]
    end
    UI --> ORCH
    UI --> CAT & PUB & ANL & SCH
    ORCH --> CAT & ART & ANI & AUD & VID & PUB
    CAT & ART & AUD --> AIM
    ANI & AUD & VID --> MED
    ART & ANI & AUD & VID & PUB --> STO
    AIM & PUB & ANL & STO --> EXT
    CAT & ART & AUD & VID & PUB & ANL & SCH --> PER
```

### Module responsibilities and boundaries

| # | Logical component | Packages | Responsibility | Must NOT |
|---|---|---|---|---|
| 1 | Web Presentation | `*.web` in each module, `shared.web` | HTTP, forms, validation, view models, flash messages | Contain business logic, call repositories |
| 2 | Orchestration | `job`, `video.production` | Job lifecycle, step sequencing, retries, leases, resource guards | Know provider details |
| 3 | Content Management | `catalog`, `script` | Categories, topics, keywords, scripts, scenes, metadata | Call OpenAI directly (uses `ai.api`) |
| 4 | AI Integration | `ai` | Provider ports, OpenAI/mock adapters, prompt templates, schemas, usage/cost logging, spend caps | Persist domain entities of other modules |
| 5 | Artwork Processing | `artwork` | Drawing plan generation, validation, SVG export, part library, raster hero images | Render video |
| 6 | Drawing Animation | `animation` | Timeline computation, Java2D frame rendering, preview clips | Mix audio |
| 7 | Audio Processing | `audio` | Voice profiles, TTS orchestration, music/SFX library + licences, mixing, normalisation | Render video |
| 8 | Video Rendering | `video`, `thumbnail`, `quality` | Templates, composition, encoding, compilations, thumbnails, QC | Upload to YouTube |
| 9 | Publishing | `publishing` | Channels, OAuth, tokens, uploads, publishing history, quota | Change production artefacts |
| 10 | Analytics | `analytics` | Metric sync, snapshots, roll-ups | Modify videos |
| 11 | Scheduling | `calendar`, `shared.scheduling` | Publishing rules, slots, schedules, ShedLock config | — |
| 12 | Persistence | `*.repository`, `db/migration` | JPA repositories, migrations | Be accessed across module boundaries |
| 13 | External Integration | `*.integration` | Adapters for HTTP/SDK/CLI | Leak vendor DTOs outside adapter |

Cross-cutting modules: `shared` (base entity, exceptions, IDs, time, crypto, web utilities), `security` (users,
auth), `audit`, `settings` (configuration, feature flags, secret resolution), `storage`, `media`.

## 4. Container / deployment view (production)

```mermaid
flowchart LR
    Browser -->|443 HTTPS| AP
    subgraph VPS1["VPS-1 web (2 vCPU / 4 GB, Ubuntu 24.04)"]
        AP["Apache2 + Certbot<br/>reverse proxy"] -->|127.0.0.1:8081| WEB["kidsklub-web.service<br/>roles=web"]
        MY[("MySQL 8.4<br/>(or DO Managed MySQL)")]
    end
    subgraph VPS2["VPS-2 worker (4 vCPU / 8 GB, CPU-optimised)"]
        WRK["kidsklub-worker.service<br/>roles=worker"] --> FFM["ffmpeg/ffprobe"]
        SCR[("/var/lib/kidsklub/scratch")]
    end
    WEB -->|JDBC over VPC| MY
    WRK -->|JDBC over VPC| MY
    WEB & WRK -->|S3 API| SP[("DO Spaces bucket")]
    WRK -->|HTTPS| OAI[OpenAI]
    WEB -->|HTTPS| GOOG[Google APIs]
```

Details: [deployment-architecture.md](deployment-architecture.md).

## 5. Key runtime flow (summary)

1. The UI creates a `VideoProject` and asks `VideoProductionService.startProduction(projectId, options)`.
2. That creates a `VideoJob` (PRODUCTION) and its `VideoJobStep`s (the first one `READY`, the rest `PENDING`) in one
   transaction, then returns.
3. On a worker node, `JobDispatcher` polls for `READY` steps, claims one under its lease and concurrency guard, and
   invokes the `JobStepHandler` for that `stepType`.
4. The handler loads inputs (DB and storage), calls providers, writes outputs (storage + DB) idempotently, and
   returns a `StepResult`.
5. The engine marks the step `SUCCEEDED`, promotes the next step to `READY`, and updates job progress. On failure it
   either schedules a retry (`READY` with `not_before`) or marks the step and job `FAILED`.
6. The last production step (`QUALITY_VALIDATION`) moves the project to `PENDING_APPROVAL` or `QC_FAILED`.
7. After human approval, the calendar or a manual action creates a `PublishingSchedule`. The `PublishingScheduler`
   (ShedLock) creates a PUBLISH job at lead time, and the upload sets `publishAt`.
8. `AnalyticsSyncScheduler` pulls metrics daily.

## 6. Quality attributes and how they are met

| Attribute | Mechanism |
|---|---|
| Reliability | DB queue + leases + idempotent steps + recovery scheduler |
| Scalability | Stateless web; N workers; storage via S3; future broker behind `JobQueue` |
| Security | Spring Security, RBAC, CSRF, encrypted tokens, env secrets, ProcessBuilder argument lists, path normalisation |
| Maintainability | Module APIs, ArchUnit, small services, ADRs, docs-as-code |
| Cost control | Usage log, spend caps, idempotent caching |
| Observability | MDC-enriched JSON logs, Actuator metrics/health (custom indicators: FFmpeg, storage, disk, queue) |
