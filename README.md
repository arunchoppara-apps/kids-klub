# Kids Klub Studio

An AI-powered production platform for **kids drawing and colouring tutorial videos**. It turns a topic (for example
"How to draw a cute elephant") into a finished YouTube video:

script → vector artwork → drawing stages → progressive drawing animation → colouring → AI narration → music →
FFmpeg render → thumbnail → metadata → automated quality checks → **human approval** → YouTube upload and scheduling →
analytics.

It supports YouTube Shorts (9:16), standard videos (16:9) and compilations.

## Status
**Phase 0, architecture and documentation, is complete.** No application code exists yet. Implementation starts with
[Phase 1: project setup](docs/implementation-prompts/phase-01-project-setup.md).

Progress is tracked in [docs/06-implementation/phase-status.md](docs/06-implementation/phase-status.md).

## Technology
- **Language and framework:** Java 21, Spring Boot 3.5.x (MVC, Data JPA, Security, Actuator), Maven.
- **UI:** Thymeleaf, Bootstrap 5, Animate.css, Chart.js.
- **Data:** H2 (local) and MySQL 8 (production) via Flyway, with ShedLock.
- **AI:** OpenAI for LLM, images and TTS, behind provider abstractions with mock implementations.
- **Media:** FFmpeg and FFprobe, plus a Java2D animation engine.
- **YouTube:** YouTube Data API v3 and Analytics API with Google OAuth 2.0.
- **Storage:** DigitalOcean Spaces (S3-compatible).
- **Hosting:** DigitalOcean VPS with Apache, Certbot and systemd.
- **Testing:** JUnit 5, Mockito, MockMvc, Testcontainers, WireMock, ArchUnit.

## Documentation
Start at [docs/README.md](docs/README.md). Highlights:
- [High-level design](docs/02-architecture/high-level-design.md) and [ADRs](docs/02-architecture/architecture-decisions.md)
- [Database schema](docs/03-database/schema-ddl.md)
- [Video generation workflow](docs/05-design/video-generation-workflow.md)
- [Implementation roadmap](docs/06-implementation/implementation-roadmap.md) and [phase prompts](docs/implementation-prompts/README.md)
- [Production deployment](docs/07-deployment/production-deployment.md)

## Quick start
Local build and run instructions arrive with Phase 1, in [docs/07-deployment/local-setup.md](docs/07-deployment/local-setup.md).

## Security
Never commit secrets. All credentials (OpenAI, Google OAuth, Spaces, database, encryption keys) are supplied through
environment variables. See [environment configuration](docs/07-deployment/environment-configuration.md).
