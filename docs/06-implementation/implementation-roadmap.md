# Implementation Roadmap

## 1. Phase evaluation (combine or split?)

The 18 recommended phases are kept, with numbering unchanged so they match the prompt files. Scope was adjusted as
follows:

| Change | Reason |
|---|---|
| **Job engine added to Phase 5** (part 5A) before AI content (5B) | Script generation is the first asynchronous workload. The engine is foundational for Phases 6–13. Phase 5 can be run as two Cursor executions (5A, 5B) from the same prompt file |
| **Storage abstraction placed in Phase 6** | The first binary artefacts (SVG/PNG) appear there |
| **`media` module (ProcessRunner, FFmpeg/FFprobe clients) placed in Phase 7** | First FFmpeg consumer (scene clip encoding). Phases 8, 9 and 11 extend it |
| **Compilation videos in Phase 10** (behind a feature flag) | They reuse templates and composition; optional for MVP |
| **Phase 1B artwork feasibility spike added** (architecture review, ADR-026) | Tests the highest risk (R1) before the bulk of the build. A NO-GO pivots to SVG-upload-first without changing the rest of the architecture |
| **Phase 16 split into 16A (early dev/staging infrastructure after Phase 4) and 16B (go-live)** (architecture review) | A real MySQL and HTTPS host early: privacy policy, OAuth redirect URIs, and real-provider tests for M3 |
| **Admin tasks re-timed** (architecture review) | Privacy policy, terms and consent screen at Phase 4 (16A host). Consent screen *In production* before Phase 12 (ADR-023). The **YouTube API audit is submitted after the Phase 13 dry-run**, because the audit reviews a working client. Go-live doesn't wait for it, thanks to the manual-upload export (ADR-024) |
| Phase 17 is a backlog phase, not a fixed scope | Prioritised by real usage data |

Split candidates if a phase overruns: Phase 7 → 7A (timeline + frame renderer) and 7B (clip encoding + preview UI).
Phase 13 → 13A (upload) and 13B (verify, history, resume).

## 2. Phase list and dependencies

| # | Phase | Depends on | Est. (dev-days) | MVP? |
|---|---|---|---|---|
| 0 | Requirement analysis & architecture (**this documentation**) | — | done | ✔ |
| 1 | Project initialisation & dev environment | 0 | 2 | ✔ |
| 1B | Artwork feasibility spike (go/no-go) | 1 | 3 | ✔ (gate) |
| 2 | Database, entities, repositories | 1, 1B decision | 4 | ✔ |
| 3 | Security, admin auth, UI framework | 2 | 4 | ✔ |
| 4 | Dashboard (shell), categories, topics, settings/flags | 3 | 4 | ✔ |
| 5 | Job engine (5A) + AI content & script generation (5B) | 4 | 7 | ✔ |
| 6 | Storage + vector artwork generation & asset management (+ candidates, critic) | 5 | 8 | ✔ |
| 7 | Drawing stages, timeline & animation engine (+ media module) | 6 | 8 | ✔ |
| 8 | Voiceover & audio processing | 7 (media), 5 | 4 | ✔ |
| 9 | FFmpeg video composition engine | 7, 8 | 6 | ✔ |
| 10 | Templates, intro/outro, thumbnails, (compilations) | 9 | 5 | ✔ (compilation: S) |
| 11 | Quality validation & approval workflow | 9, 10 | 4 | ✔ |
| 12 | YouTube OAuth & channel integration | 3 (security), 11 (for flow) | 3 | ✔ |
| 13 | YouTube upload & publishing automation (+ resumable client, manual export) | 12, 11 | 6 | ✔ |
| 14 | Content calendar & scheduling | 13 | 4 | ✔ |
| 15 | Analytics & reporting | 13 | 3 | S (MVP-lite) |
| 16A | Early dev/staging infrastructure | 4 | 1.5 | ✔ |
| 16B | Production deployment & monitoring (go-live) | 16A, 14 | 3 | ✔ |
| 17 | Optimisation, scalability, future enhancements | 16 | ongoing | — |

```mermaid
flowchart LR
    P0 --> P1 --> P1B{{"1B spike<br/>GO / NO-GO"}} --> P2 --> P3 --> P4 --> P5 --> P6 --> P7 --> P8 --> P9 --> P10 --> P11 --> P12 --> P13 --> P14 --> P16B
    P4 --> P16A["16A dev/staging infra"] --> P16B["16B go-live"]
    P16A -. real-provider tests .-> P11
    P13 --> P15 --> P16B
    P16B --> P17
```
Phase 12 is sequenced after 11 for simplicity. Technically it only needs Phase 3, so it can run in parallel with
7–11 if a second developer is available.

## 3. Timeline (one full-time developer with Cursor; ~5 productive days/week)

```mermaid
gantt
    title Kids Klub Studio — MVP plan (working days)
    dateFormat  YYYY-MM-DD
    excludes    weekends
    section Foundation
    P1 Project setup            :p1, 2026-12-08, 2d
    P1B Artwork spike (gate)    :crit, p1b, after p1, 3d
    P2 Database                 :p2, after p1b, 4d
    P3 Security & UI            :p3, after p2, 4d
    P4 Catalog & dashboard      :p4, after p3, 4d
    P16A Dev/staging infra      :p16a, after p4, 2d
    section Production engine
    P5 Job engine + AI scripts  :p5, after p16a, 7d
    P6 Storage + artwork        :p6, after p5, 8d
    P7 Animation engine         :p7, after p6, 8d
    P8 Audio                    :p8, after p7, 4d
    P9 Video composition        :p9, after p8, 6d
    P10 Templates & thumbnails  :p10, after p9, 5d
    P11 QC & approval           :p11, after p10, 4d
    section Publishing
    P12 YouTube OAuth           :p12, after p11, 3d
    P13 Upload & publish        :p13, after p12, 6d
    P14 Calendar                :p14, after p13, 4d
    P15 Analytics               :p15, after p14, 3d
    section Go-live
    P16B Go-live                :p16b, after p15, 3d
    section Admin lead-time tasks
    Privacy policy + consent screen (In production) :adm1, after p4, 5d
    Google OAuth verification (off critical path)   :adm2, after adm1, 40d
    YouTube API audit (after P13 dry-run)            :crit, adm3, after p13, 30d
```

**Total: about 80 working days (the sum of the table above), roughly 16 weeks** for one full-time developer.

The previous plan stated 78 days, but its table actually summed to 74. The review adds:
- 3 days for the 1B spike;
- 0.5 day for splitting Phase 16 into 16A and 16B;
- 1 day in Phase 6 for candidates and the critic;
- 1 day in Phase 13 for the resumable client and the manual export.

Some scope was also removed: the second scheduling strategy, playlists and the notification table.

Add a 20–30 % contingency for the artwork-quality iteration (R1) and Google approvals (R3, R4). That gives an **MVP
go-live in about 20–22 weeks**, around **early-to-mid May 2027** if started on 8 Dec 2026 (adjust for holidays).

Public API uploads depend on the audit (about 30+ days after Phase 13). Until it's approved, releases go out via
the manual-upload export.

### Milestones

| Milestone | After phase | Demo |
|---|---|---|
| M0 Artwork GO/NO-GO | 1B | Contact sheet of 20 topics × 3 candidates, with metrics and a decision |
| M1 Foundation | 4 (+16A) | Log in, manage categories and topics, dashboard shell; deployed on dev/staging with MySQL |
| M2 "First video" (mock providers, local) | 9 | Topic → MP4 with drawing animation and narration, offline |
| M3 Review-ready | 11 | Real providers on dev; QC and approval |
| M4 Publishing | 14 | Scheduled private/public uploads to the test channel |
| M5 Production launch | 16B | Live on DigitalOcean with backups and monitoring. Publishing via the API (if audited) or the manual-upload export |

## 4. MVP cut line
If the schedule slips, defer in this order:
1. Compilation videos.
2. Analytics beyond basic views and watch time.
3. Calendar auto-fill.
4. Thumbnail variants.
5. Sound effects.
6. Raster hero images.

**Never defer** QC mandatory checks, human approval, token encryption or backups.

## 5. How to execute a phase
1. Open `docs/implementation-prompts/phase-XX-*.md`.
2. Paste the **Cursor prompt** section into a new Cursor Agent chat (or reference the file with `@`).
3. The agent must inspect the existing code and docs first (Rules 6–8), implement, run the tests, and update
   `phase-status.md` plus the affected docs.
4. Review the diff, then commit with the message `phase-XX: <summary>`.
