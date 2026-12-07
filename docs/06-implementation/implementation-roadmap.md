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
| **Phase 16 deployment can start early** (server provisioning after Phase 4) | De-risks infrastructure; dev environment available for real API tests |
| **Google OAuth verification and YouTube API audit started as admin tasks at Phase 3 time** | Google review takes weeks; long lead time |
| Phase 17 is a backlog phase, not a fixed scope | Prioritised by real usage data |

Split candidates if a phase overruns: Phase 7 → 7A (timeline + frame renderer) and 7B (clip encoding + preview UI).
Phase 13 → 13A (upload) and 13B (verify, history, resume).

## 2. Phase list and dependencies

| # | Phase | Depends on | Est. (dev-days) | MVP? |
|---|---|---|---|---|
| 0 | Requirement analysis & architecture (**this documentation**) | — | done | ✔ |
| 1 | Project initialisation & dev environment | 0 | 2 | ✔ |
| 2 | Database, entities, repositories | 1 | 4 | ✔ |
| 3 | Security, admin auth, UI framework | 2 | 4 | ✔ |
| 4 | Dashboard (shell), categories, topics, settings/flags | 3 | 4 | ✔ |
| 5 | Job engine (5A) + AI content & script generation (5B) | 4 | 7 | ✔ |
| 6 | Storage + vector artwork generation & asset management | 5 | 7 | ✔ |
| 7 | Drawing stages, timeline & animation engine (+ media module) | 6 | 8 | ✔ |
| 8 | Voiceover & audio processing | 7 (media), 5 | 4 | ✔ |
| 9 | FFmpeg video composition engine | 7, 8 | 6 | ✔ |
| 10 | Templates, intro/outro, thumbnails, (compilations) | 9 | 5 | ✔ (compilation: S) |
| 11 | Quality validation & approval workflow | 9, 10 | 4 | ✔ |
| 12 | YouTube OAuth & channel integration | 3 (security), 11 (for flow) | 3 | ✔ |
| 13 | YouTube upload & publishing automation | 12, 11 | 5 | ✔ |
| 14 | Content calendar & scheduling | 13 | 4 | ✔ |
| 15 | Analytics & reporting | 13 | 3 | S (MVP-lite) |
| 16 | Production deployment & monitoring | 1 (infra), 14 (go-live) | 4 | ✔ |
| 17 | Optimisation, scalability, future enhancements | 16 | ongoing | — |

```mermaid
flowchart LR
    P0 --> P1 --> P2 --> P3 --> P4 --> P5 --> P6 --> P7 --> P8 --> P9 --> P10 --> P11 --> P13
    P3 --> P12 --> P13 --> P14 --> P16
    P13 --> P15 --> P16
    P1 -. infra early .-> P16
    P16 --> P17
```

## 3. Timeline (one full-time developer with Cursor; ~5 productive days/week)

```mermaid
gantt
    title Kids Klub Studio — MVP plan (working days)
    dateFormat  YYYY-MM-DD
    excludes    weekends
    section Foundation
    P1 Project setup            :p1, 2026-12-08, 2d
    P2 Database                 :p2, after p1, 4d
    P3 Security & UI            :p3, after p2, 4d
    P4 Catalog & dashboard      :p4, after p3, 4d
    section Production engine
    P5 Job engine + AI scripts  :p5, after p4, 7d
    P6 Storage + artwork        :p6, after p5, 7d
    P7 Animation engine         :p7, after p6, 8d
    P8 Audio                    :p8, after p7, 4d
    P9 Video composition        :p9, after p8, 6d
    P10 Templates & thumbnails  :p10, after p9, 5d
    P11 QC & approval           :p11, after p10, 4d
    section Publishing
    P12 YouTube OAuth           :p12, after p11, 3d
    P13 Upload & publish        :p13, after p12, 5d
    P14 Calendar                :p14, after p13, 4d
    P15 Analytics               :p15, after p14, 3d
    section Go-live
    P16 Deployment & monitoring :p16, after p15, 4d
    section Admin lead-time tasks
    Google OAuth verification + YouTube API audit :crit, adm, 2026-12-21, 40d
```

**Total: about 78 working days, roughly 16 weeks** for one full-time developer. Add a 20–30 % contingency for the
artwork-quality iteration (R1) and Google approvals (R3, R4), which gives an **MVP go-live in about 19–21 weeks**,
around **late April / early May 2027** if started on 8 Dec 2026 (adjust for holidays).

### Milestones

| Milestone | After phase | Demo |
|---|---|---|
| M1 Foundation | 4 | Log in, manage categories and topics, dashboard shell |
| M2 "First video" (mock providers, local) | 9 | Topic → MP4 with drawing animation and narration, offline |
| M3 Review-ready | 11 | Real providers on dev; QC and approval |
| M4 Publishing | 14 | Scheduled private/public uploads to the test channel |
| M5 Production launch | 16 | Live on DigitalOcean with backups and monitoring |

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
