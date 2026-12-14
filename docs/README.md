# Kids Klub Studio: Documentation

This is the implementation-ready blueprint for the AI-powered kids drawing and colouring video platform. Start here.

**Current status:** Phase **1** (project setup) is complete. **Next:** Phase **1B** artwork go/no-go spike; Phase 2+
requires a GO. Tracker: [06-implementation/phase-status.md](06-implementation/phase-status.md).

## How to read these docs

| If you want to… | Read |
|---|---|
| Understand the product | [product-vision](01-requirements/product-vision.md), [scope-and-exclusions](01-requirements/scope-and-exclusions.md) |
| Know what to build | [functional](01-requirements/functional-requirements.md) and [non-functional](01-requirements/non-functional-requirements.md) requirements, [acceptance-criteria](01-requirements/acceptance-criteria.md) |
| See the architecture review, its corrections and readiness | [architecture-review](architecture-review.md) |
| See the risks, gaps and assumptions | [risks-and-open-questions](01-requirements/risks-and-open-questions.md) |
| Understand the architecture | [high-level-design](02-architecture/high-level-design.md), then [architecture-decisions](02-architecture/architecture-decisions.md) (ADR-001…031), then [low-level-design](02-architecture/low-level-design.md) |
| Admin UI / Nimbus theme | [nimbus-theme-integration](05-design/nimbus-theme-integration.md), [ui-ux-design](05-design/ui-ux-design.md) |
| See the diagrams | [02-architecture/diagrams](02-architecture/diagrams/README.md), [er-diagram](03-database/er-diagram.md), [sequence-diagrams](05-design/sequence-diagrams.md), [class-diagrams](05-design/class-diagrams.md) |
| Work on the database | [database-design](03-database/database-design.md), [schema-ddl](03-database/schema-ddl.md), [migration-strategy](03-database/migration-strategy.md) |
| Integrate an external service | [04-integrations](04-integrations/) (OpenAI, images, TTS, FFmpeg, Google OAuth, YouTube, DigitalOcean Spaces) |
| Understand video generation | [video-generation-workflow](05-design/video-generation-workflow.md) |
| Implement a phase | [implementation-prompts](implementation-prompts/README.md) and [implementation-roadmap](06-implementation/implementation-roadmap.md) |
| Run locally or deploy | [local-setup](07-deployment/local-setup.md), [production-deployment](07-deployment/production-deployment.md) |
| Branding, domains, roadmap | [08-product-roadmap](08-product-roadmap/) |

## Directory structure

```text
docs/
├── 01-requirements/        product vision, FR/NFR, roles & use cases, scope, acceptance criteria, risks
├── 02-architecture/        HLD, LLD, ADRs, components, deployment, module dependencies, diagrams/
├── 03-database/            design, ER, portable DDL (Flyway V1–V8), dictionary, indexes, migrations, seed data
├── 04-integrations/        one document per external integration (14 standard sections each)
├── 05-design/              sequences, video workflow, UI/UX, class diagrams, application flow
├── 06-implementation/      roadmap, phase status tracker, coding standards, testing, decision log
├── 07-deployment/          local/dev/prod setup, environment config, backups, monitoring, troubleshooting
├── 08-product-roadmap/     branding & domains, current release, future enhancements, scalability, monetisation
├── implementation-prompts/ one Cursor prompt per phase (phase-00 … phase-17, plus 01b and the 16A/16B split)
└── architecture-review.md  independent review: findings, corrections, ADR-021…030, readiness
```

## How to execute a phase
1. Check [phase-status.md](06-implementation/phase-status.md): the previous phase must be ✅, and any admin lead-time
   tasks for the phase must be done.
2. Open `implementation-prompts/phase-NN-*.md` and read sections 1–15.
3. Paste the **Cursor prompt** block at the end of that file into a new Cursor agent chat.
4. Review the result against the phase's acceptance criteria and completion checklist.
5. Make sure the agent updated `phase-status.md`, `implementation-decisions.md` and any affected docs.

## Ground rules (apply to every phase)
- Secrets go only in environment variables, never in source control, logs, HTML or error responses.
- No shell command strings: external processes use argument lists only.
- Nothing is published without passing the mandatory QC checks **and** human approval.
- An integration is "verified" only after a real test, recorded in the tracker.
- Architecture, database or API contract changes require an ADR or a decision log entry; never change them silently.
- Placeholders are explicitly marked `PLACEHOLDER(phase-NN)`.
- Unit tests never need real API credits (mock providers and WireMock).
