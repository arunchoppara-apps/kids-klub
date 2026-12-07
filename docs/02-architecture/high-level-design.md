# High-Level Design

## 1. Recommended technology stack (final)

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
| UI | Thymeleaf + Layout Dialect, Bootstrap 5.3, Bootstrap Icons, Animate.css, Chart.js 4 (WebJars) | pinned | Mandated |
| Logging | SLF4J + Logback, `logstash-logback-encoder` (prod JSON) | — | Structured logs |
| Testing | JUnit 5, Mockito, AssertJ, Spring Boot Test, MockMvc, Testcontainers (MySQL), WireMock, ArchUnit, JaCoCo | — | Mandated + boundary tests |

Python helpers: **none in MVP.** vtracer/potrace (for the optional raster-reveal strategy) are CLI tools invoked like
FFmpeg if that feature is enabled in Phase 17.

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
