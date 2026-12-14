# Kids Klub Studio

An AI-powered production platform for **kids drawing and colouring tutorial videos**. It turns a topic (for example
"How to draw a cute elephant") into a finished YouTube video:

script → vector artwork → drawing stages → progressive drawing animation → colouring → AI narration → music →
FFmpeg render → thumbnail → metadata → automated quality checks → **human approval** → YouTube upload and scheduling →
analytics.

It supports YouTube Shorts (9:16), standard videos (16:9) and compilations.

## Status
**Phase 1** complete. **Phase 1B** harness ready — run live spike + human scores ([report](docs/06-implementation/artwork-spike-report.md)); **Phase 2** after GO. Mock smoke test: `mvn -Pspike exec:java -Dexec.args="--mock"`.
Track progress in [phase-status.md](docs/06-implementation/phase-status.md).

## Technology
Full stack by area (architecture, data, UI, AI, media, security, hosting, CI): see
[High-Level Design §1](docs/02-architecture/high-level-design.md#1-technology-stack).

- **Language and framework:** Java 21, Spring Boot 3.5.x (MVC, Data JPA, Security, Actuator), Maven.
- **UI:** [Nimbus theme](docs/05-design/nimbus-theme-integration.md) (`nimbus-theme` Maven lib), Thymeleaf, Bootstrap 5, Animate.css, Chart.js.
- **Data:** H2 (local) and MySQL 8 (production) via Flyway, with ShedLock.
- **AI:** OpenAI for LLM, images and TTS, behind provider abstractions with mock implementations.
- **Media:** FFmpeg and FFprobe, plus a Java2D animation engine.
- **YouTube:** YouTube Data API v3 and Analytics API with Google OAuth 2.0.
- **Storage:** DigitalOcean Spaces (S3-compatible).
- **Hosting:** DigitalOcean VPS with Apache, Certbot and systemd.
- **Testing:** JUnit 5, Mockito, MockMvc, Testcontainers, WireMock, ArchUnit.

## Documentation
Start at [docs/README.md](docs/README.md). Highlights:
- [Architecture review and readiness assessment](docs/architecture-review.md)
- [High-level design](docs/02-architecture/high-level-design.md) and [ADRs](docs/02-architecture/architecture-decisions.md)
- [Database schema](docs/03-database/schema-ddl.md)
- [Video generation workflow](docs/05-design/video-generation-workflow.md)
- [Implementation roadmap](docs/06-implementation/implementation-roadmap.md) and [phase prompts](docs/implementation-prompts/README.md)
- [Production deployment](docs/07-deployment/production-deployment.md)

## Quick start

Requires **JDK 21** and `JAVA_HOME` set.

```powershell
copy .env.example .env.local   # optional for local profile
.\mvnw.cmd verify
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

Open http://localhost:8080/ and http://localhost:8080/actuator/health . Full details:
[local-setup.md](docs/07-deployment/local-setup.md).

## Security
Never commit secrets. All credentials (OpenAI, Google OAuth, Spaces, database, encryption keys) are supplied through
environment variables. See [environment configuration](docs/07-deployment/environment-configuration.md).
