# Master Project Status Tracker

> Update this file at the end of every phase (Rule 10). Status values: ⬜ Not started · 🟨 In progress ·
> ✅ Done · ⛔ Blocked · ⏸ Deferred.
> "Integrations verified" means tested against the real external service, not mocks (Rule 16).

**Current phase:** Phase 4 complete — **Phase 5A** (job engine) is next. Phase 1B GO/NO-GO still **pending** (deferred).
**Last updated:** 2026-12-13

## 1. Phase status

| # | Phase | Status | Started | Completed | Tests (unit / integ.) | Notes |
|---|---|---|---|---|---|---|
| 0 | Requirement analysis & architecture | ✅ | 2026-12-07 | 2026-12-07 | n/a (docs) | Full documentation set created; architecture review completed, with ADR-021 to ADR-029 |
| 1 | Project initialisation & dev environment | ✅ | 2026-12-10 | 2026-12-10 | 10 / 0 (1 IT skipped) | Spring Boot 3.5.7; `KidsKlubInfoContributor` (custom actuator info) |
| 1B | Artwork feasibility spike (go/no-go) | 🟨 | 2026-12-10 | | 6 spike unit / n/a live | Checklist: harness/assets/tests/docs ✅; live run, human scores, GO/NO-GO ⬜ ([report](artwork-spike-report.md)) |
| 2 | Database, entities, repositories | ✅ | 2026-12-10 | 2026-12-12 | 35+ unit / 7 H2 repo + Flyway (MySQL IT with Docker) | V1–V8 + `R__local_seed_data`; 43 tables; state machines; `FlywaySchemaGuard`; [D-011](implementation-decisions.md) H2 validate |
| 3 | Security, admin auth, UI framework | ✅ | 2026-12-12 | 2026-12-12 | 20+ unit / MockMvc security matrix | Nimbus theme, ADR-030 lockout, AES-GCM, settings/audit shell |
| 4 | Dashboard, categories, topics | ✅ | 2026-12-13 | 2026-12-13 | unit + MockMvc catalog / dashboard | Catalog CRUD, duplicates, CSV import, feature flags, live dashboard |
| 5A | Job engine | ⬜ | | | | |
| 5B | AI content & script generation | ⬜ | | | | |
| 6 | Storage + artwork generation | ⬜ | | | | |
| 7 | Drawing stages & animation engine | ⬜ | | | | |
| 8 | Voiceover & audio | ⬜ | | | | |
| 9 | FFmpeg video composition | ⬜ | | | | |
| 10 | Templates & thumbnails (& compilations) | ⬜ | | | | |
| 11 | Quality validation & approval | ⬜ | | | | |
| 12 | YouTube OAuth & channels | ⬜ | | | | |
| 13 | YouTube upload & publishing | ⬜ | | | | |
| 14 | Content calendar & scheduling | ⬜ | | | | |
| 15 | Analytics & reporting | ⬜ | | | | |
| 16A | Early dev/staging infrastructure | ⬜ | | | | After Phase 4 |
| 16B | Production deployment & monitoring | ⬜ | | | | |
| 17 | Optimisation & future enhancements | ⬜ | | | | Backlog |

## 2. Integration verification status

| Integration | Mock implemented | Contract-tested (WireMock/MinIO) | Verified live (dev) | Verified live (prod) |
|---|---|---|---|---|
| OpenAI text (structured) | ⬜ | ⬜ | ⬜ | ⬜ |
| OpenAI image | ⬜ | ⬜ | ⬜ | ⬜ |
| OpenAI TTS | ⬜ | ⬜ | ⬜ | ⬜ |
| FFmpeg/FFprobe | n/a | ⬜ (local binary tests) | ⬜ | ⬜ |
| DigitalOcean Spaces | ⬜ (local FS) | ⬜ | ⬜ | ⬜ |
| Google OAuth | ⬜ | ⬜ | ⬜ | ⬜ |
| YouTube Data API upload | ⬜ | ⬜ | ⬜ | ⬜ |
| YouTube Analytics API | ⬜ | ⬜ | ⬜ | ⬜ |

## 3. Administrative / external tasks (long lead time)

| Task | Owner | Status | Notes |
|---|---|---|---|
| Choose brand and register domain | Product owner | ⬜ | See branding doc; RDAP check done 2026-12-07 |
| Create/verify YouTube channel (phone verification, custom thumbnails) | Product owner | ⬜ | |
| Create Google Cloud projects (dev/prod), enable APIs | Admin | ⬜ | |
| OAuth consent screen + privacy policy and terms pages | Admin | ⬜ | At Phase 4, on the 16A host. Set the consent screen to *In production* before Phase 12 (ADR-023) |
| Submit Google OAuth verification (sensitive scopes) | Admin | ⬜ | Weeks; off the critical path (ADR-023) |
| Submit YouTube API Services audit / quota extension | Admin | ⬜ | **After the Phase 13 dry-run** (needs a working demo). Required for public API uploads; until approved, use the manual-upload export (ADR-024) and keep `youtube.api-audited=false` |
| Phase 1B spike harness (dev) | Dev | ✅ | 2026-12-10; `-Pspike`, mock contact sheet |
| Human reviewers for the Phase 1B spike scoring | Product owner | ⬜ | After live run; 1–2 people, ~2 h; fill `spike/artwork/scores.csv` |
| OpenAI projects + budget limits | Admin | ⬜ | Required before live spike run |
| Store the encryption key ring offline, separately from DB backups | Admin | ⬜ | Without it, restored OAuth tokens are unusable |
| DigitalOcean account, VPC, droplets, Spaces | Admin | ⬜ | Phase 16 (can start early) |
| Licensed music library (≥ 10 tracks) with proofs | Product owner | ⬜ | |
| Brand assets: logo, intro jingle | Product owner | ⬜ | Placeholders in Phase 10 |

## 4. Open risks (top 5; full list in [risks-and-open-questions.md](../01-requirements/risks-and-open-questions.md))

| Risk | Status | Next action |
|---|---|---|
| R1 Vector plan quality | Open | Harness ready; run live spike + human scores → GO/NO-GO ([artwork-spike-report.md](../06-implementation/artwork-spike-report.md)) |
| R3 YouTube API audit | Open | Submit after the Phase 13 dry-run; manual-upload export fallback (ADR-024) |
| R4 OAuth testing-mode token expiry | Open | Consent screen *In production* (unverified is acceptable) before Phase 12 (ADR-023) |
| R6 Inauthentic content policy | Open | Variety and originality rules in Phase 5; human review |
| R9 Render resource exhaustion | Open | ResourceGuard plus benchmarks in Phase 9 |

## 5. Change log

| Date | Phase | Change |
|---|---|---|
| 2026-12-07 | 0 | Initial architecture, database design, integration docs, phase prompts |
| 2026-12-07 | 0 | Architecture review ([architecture-review.md](../architecture-review.md)): ADR-021 to ADR-029; DDL (`publish_metadata`, `worker_node`, channel columns, `youtube_video` uniqueness, MISSED status); Phase 1B and the 16A/16B split added; Phases 12–15 prompts realigned with the LLD and DDL; new sequence diagrams 16–21; timeline about 80 dev-days |
| 2026-12-10 | 1 | Spring Boot skeleton, shared config, CI, tests (`mvnw verify` green; MySQL IT skipped without Docker) |
| 2026-12-10 | 1B | Spike assets + harness (`-Pspike`); mock 60/60 valid; decision pending live eval ([artwork-spike-report.md](artwork-spike-report.md)) |
| 2026-12-12 | 2 | Flyway V1–V8, entities/repos all modules, guard columns ITs, `mvnw verify` green; H2 `ddl-auto=none` ([D-011](implementation-decisions.md)) |
| 2026-12-13 | 4 | Catalog services/APIs/UI, dashboard metrics, feature flags, tests; [D-015](implementation-decisions.md) Commons Text Jaro-Winkler |
