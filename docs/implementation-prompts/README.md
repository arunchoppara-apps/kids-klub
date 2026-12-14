# Implementation Prompts

Each file contains one phase's **self-contained Cursor prompt**, plus its scope, tasks, tests and acceptance
criteria. They all reference the shared architecture documentation.

## Reference prompts (Phase 0)

| File | Purpose |
|---|---|
| [0-master-prompt.md](0-master-prompt.md) | Original product and architecture brief used to generate the `docs/` tree (historical reference) |
| [0-project-architecture-review-and-validation.md](0-project-architecture-review-and-validation.md) | Independent architecture review prompt → [architecture-review.md](../architecture-review.md) (completed 2026-12-07) |

## How to run a phase
1. Make sure the previous phase is ✅ in [phase-status.md](../06-implementation/phase-status.md).
2. Create a branch: `git checkout -b phase-XX/<short-name>`.
3. Open a new Cursor Agent chat, paste the block under **"Cursor prompt"** from the phase file (or type
   `@docs/implementation-prompts/phase-XX-....md execute this phase`).
4. Let the agent inspect, implement, test and update the docs.
5. Review: run `./mvnw verify` yourself, check the diff and the docs, then merge.

## Standard rules included in every prompt
- Read the listed docs and **inspect the existing code before changing anything** (Rules 6–8).
- Do not silently change architecture, the DB design or contracts. If a change is needed, explain it and add an ADR
  (Rules 12–13).
- No secrets in source control. Use mock providers in tests; no real API credits (Rule 18, testing strategy).
- Clearly mark any placeholder (`// PLACEHOLDER(phase-NN): ...`) and list it under known limitations (Rule 15).
- Don't claim an integration works unless it has been tested (Rule 16).
- Finish with: tests run and results reported, `phase-status.md` updated, affected docs updated (Rules 9–11).
- **Names are authoritative in the LLD and the DDL.** If a prompt and `low-level-design.md` or `schema-ddl.md`
  disagree, follow the LLD and DDL, and record the discrepancy (architecture review rule). Every prompt from Phase 2
  onward also requires reading [architecture-review.md](../architecture-review.md).

## Execution order (after the architecture review)
1 → **1B (artwork spike, go/no-go)** → 2 → 3 → 4 → **16A (early dev/staging infrastructure)** → 5 → 6 → 7 → 8 → 9 →
10 → 11 → 12 → 13 → 14 → 15 → **16B (production go-live)** → 17.

## Index

Status values match [phase-status.md](../06-implementation/phase-status.md) (updated at end of each phase).

| Phase | Status | File |
|---|---|---|
| 0 | ✅ | [phase-00-architecture.md](phase-00-architecture.md) |
| 1 | ✅ | [phase-01-project-setup.md](phase-01-project-setup.md) |
| 1B | 🟨 | [phase-01b-artwork-feasibility-spike.md](phase-01b-artwork-feasibility-spike.md) (harness done; GO/NO-GO pending) |
| 2 | ⬜ | [phase-02-database.md](phase-02-database.md) |
| 3 | ⬜ | [phase-03-security-ui.md](phase-03-security-ui.md) |
| 4 | ⬜ | [phase-04-dashboard-content.md](phase-04-dashboard-content.md) |
| 5 | ⬜ | [phase-05-ai-content.md](phase-05-ai-content.md) (5A job engine + 5B AI content) |
| 6 | ⬜ | [phase-06-artwork.md](phase-06-artwork.md) |
| 7 | ⬜ | [phase-07-drawing-animation.md](phase-07-drawing-animation.md) |
| 8 | ⬜ | [phase-08-audio.md](phase-08-audio.md) |
| 9 | ⬜ | [phase-09-video-rendering.md](phase-09-video-rendering.md) |
| 10 | ⬜ | [phase-10-templates-thumbnails.md](phase-10-templates-thumbnails.md) |
| 11 | ⬜ | [phase-11-quality-control.md](phase-11-quality-control.md) |
| 12 | ⬜ | [phase-12-youtube-oauth.md](phase-12-youtube-oauth.md) |
| 13 | ⬜ | [phase-13-youtube-publishing.md](phase-13-youtube-publishing.md) |
| 14 | ⬜ | [phase-14-scheduling.md](phase-14-scheduling.md) |
| 15 | ⬜ | [phase-15-analytics.md](phase-15-analytics.md) |
| 16 | ⬜ | [phase-16-deployment.md](phase-16-deployment.md) (16A early infrastructure, 16B go-live) |
| 17 | ⬜ | [phase-17-optimization.md](phase-17-optimization.md) |
