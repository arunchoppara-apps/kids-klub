# Master Project Status Tracker

> Update this file at the end of every phase (Rule 10). Status values: ⬜ Not started · 🟨 In progress ·
> ✅ Done · ⛔ Blocked · ⏸ Deferred.
> "Integrations verified" means tested against the real external service, not mocks (Rule 16).

**Current phase:** Phase 0 complete. **Next:** Phase 1, project initialisation.
**Last updated:** 2026-12-07

## 1. Phase status

| # | Phase | Status | Started | Completed | Tests (unit / integ.) | Notes |
|---|---|---|---|---|---|---|
| 0 | Requirement analysis & architecture | ✅ | 2026-12-07 | 2026-12-07 | n/a (docs) | Full documentation set created |
| 1 | Project initialisation & dev environment | ⬜ | | | | |
| 2 | Database, entities, repositories | ⬜ | | | | |
| 3 | Security, admin auth, UI framework | ⬜ | | | | |
| 4 | Dashboard, categories, topics | ⬜ | | | | |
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
| 16 | Production deployment & monitoring | ⬜ | | | | |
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
| OAuth consent screen + privacy policy and terms pages | Admin | ⬜ | Needs a public website page |
| Submit Google OAuth verification (sensitive scopes) | Admin | ⬜ | Weeks |
| Submit YouTube API Services audit / quota extension | Admin | ⬜ | Required for public uploads via API |
| OpenAI projects + budget limits | Admin | ⬜ | |
| DigitalOcean account, VPC, droplets, Spaces | Admin | ⬜ | Phase 16 (can start early) |
| Licensed music library (≥ 10 tracks) with proofs | Product owner | ⬜ | |
| Brand assets: logo, intro jingle | Product owner | ⬜ | Placeholders in Phase 10 |

## 4. Open risks (top 5; full list in [risks-and-open-questions.md](../01-requirements/risks-and-open-questions.md))

| Risk | Status | Next action |
|---|---|---|
| R1 Vector plan quality | Open | Prototype prompts and the part library early in Phase 6; build an evaluation set of 20 topics |
| R3 YouTube API audit | Open | Submit as soon as the privacy policy is live |
| R4 OAuth testing-mode token expiry | Open | Publish the consent screen before Phase 13 testing |
| R6 Inauthentic content policy | Open | Variety and originality rules in Phase 5; human review |
| R9 Render resource exhaustion | Open | ResourceGuard plus benchmarks in Phase 9 |

## 5. Change log

| Date | Phase | Change |
|---|---|---|
| 2026-12-07 | 0 | Initial architecture, database design, integration docs, phase prompts |
