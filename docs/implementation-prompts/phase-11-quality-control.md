# Phase 11: Video Quality Validation and Approval Workflow

## 1. Phase objective
Automatically validate every rendered video against mandatory and advisory checks, block anything that fails
mandatory checks, and provide a human approval workflow (approve, reject, request changes) with a reviewer checklist,
four-eyes option, audit and alerts.

## 2. Scope
**In:**
- `quality` module (checks, service, step handler, report UI);
- `ApprovalService` and UI (queue and review page);
- in-app alerts (`AlertService`, basic) and optional email;
- removal of the Phase 9 QC placeholder;
- dashboard cards (pending approval, QC failures, generation statistics chart).

**Out:** publishing (Phase 12+).

## 3. Prerequisites
Phase 10.

## 4. Dependencies
Phases 9 and 10.

## 5. Detailed implementation tasks
1. `FfmpegFilterAnalysis`: one analysis pass, where possible, producing black segments, silence segments, loudness
   (I, TP, LRA) and freeze segments (a separate pass if needed). Parsers are tested with fixtures.
2. A `QualityCheck` implementation for each row of the table in `class-diagrams.md §3`, with thresholds from
   `AppSettings` (`qc.*`) and the template. Expected-hold windows (showcase, intro or outro holds) come from the
   timeline, so they don't trigger the freeze and black checks.
3. `MetadataCheck`: title, description and tags limits (YouTube rules); the disclosure line and music attribution
   present in the generated description preview; no franchise terms; language set.
4. `MadeForKidsFlagCheck`: resolved from the template and channel defaults, explicit true or false; fails on null.
5. `QualityService.run()`: persist the report and results; `publishable` = no MANDATORY check FAILED or ERROR; the
   project becomes PENDING_APPROVAL or QC_FAILED (state machine); `QualityReportCompletedEvent`.
6. `QualityStepHandler` (`QUALITY_VALIDATION`, HEAVY). Remove the Phase 9 placeholder and update
   `PipelineDefinition` to the full production pipeline.
7. `ApprovalService`:
   - decide APPROVE, REJECT (reason required) or CHANGES_REQUESTED (choose the step to regenerate from);
   - preconditions: status PENDING_APPROVAL; the latest report for the current version is publishable (APPROVE only);
     the checklist is complete (all items ticked for APPROVE); four-eyes when enabled (the job's `requested_by` ≠
     reviewer);
   - effects: `approved_version`, status, `approval_decision` row, audit, events; CHANGES_REQUESTED triggers
     `regenerateFrom`.
8. Reviewer checklist (config list, rendered as checkboxes):
   - Drawing is recognisable and age-appropriate;
   - Narration matches visuals and is clear;
   - No unsafe or scary content;
   - No copyrighted characters or brands;
   - Title, thumbnail and description are accurate (no clickbait);
   - Audio levels comfortable;
   - Made-for-kids designation correct.
   - Synthetic-media flag reviewed against current YouTube policy.
   - The artwork is original and not a copy of an existing character or illustration.
9. UI:
   - Approvals queue (filters: format, category; oldest first);
   - Review page: video player, thumbnail variants, metadata preview exactly as it will be sent, QC report with
     failures highlighted, stage gallery, checklist, decision form;
   - the APPROVE button disabled if not publishable, and the server also enforces it;
   - Project QC tab: report history.
10. `AlertService` (ADR-029: **no table**): alerts are derived by queries (jobs FAILED in the last 7 days,
    QC_FAILED projects, pending approvals older than 48 h, channels needing re-auth, quota warnings). They appear in
    a top-bar dropdown and on the dashboard. State changes are audited. Optional email via `spring.mail` when
    configured.
10b. `PublishMetadataService` (ADR-027):
    - QUALITY_VALIDATION drafts `publish_metadata` for the version (from the script, template and channel defaults,
      plus the disclosure and attribution lines);
    - the review page shows it and allows edits, which re-run only `MetadataCheck` and `MadeForKidsFlagCheck`;
    - APPROVE freezes it (`frozen_at`, `approval_decision_id`);
    - any later edit returns the project to PENDING_APPROVAL.
11. Dashboard: pending approval count, QC failures (7 days), a production statistics chart (Chart.js stacked bar per
    week by final status).

## 6. Classes/packages
`quality.{api.QualityApi, service.QualityService, service.checks.*, service.FfmpegFilterAnalysis (or in media), service.ApprovalService, job.QualityStepHandler, web.ApprovalController, web.QualityReportController}`, `shared.alert.AlertService` (or `audit`), dashboard updates.

## 7. Database changes
None (`publish_metadata` exists in V6; alerts are derived, per ADR-029).

## 8. Integration changes
None new.

## 9. UI changes
Approvals queue and review, QC tab, notifications dropdown in the top bar, dashboard cards and chart.

## 10. Unit testing requirements
Each check passes and fails with synthetic `MediaInfo`/analysis inputs; publishable computation; approval
preconditions (each failure path); four-eyes.

## 11. Integration testing requirements
- FFmpeg-enabled fixtures:
  - a clip with 5 s of black fails BLANK_FRAMES;
  - a silent clip fails AUDIO_PRESENCE and NARRATION_SILENCE;
  - a wrong resolution fails RESOLUTION;
  - a good clip passes everything.
- E2E: mock pipeline → PENDING_APPROVAL → approve → APPROVED. Injected failure → QC_FAILED → approval refused (MockMvc
  POST is rejected even if the UI is bypassed).

## 12. Documentation updates
`phase-status.md`; `class-diagrams.md` (final check list and thresholds); `acceptance-criteria.md` (tick AC-12,
AC-13 when verified); `monitoring.md` (alerts).

## 13. Acceptance criteria
- **Milestone M3 (with real providers on dev):** topic → PENDING_APPROVAL with a QC report.
- A failed mandatory check blocks approval.
- Approval is audited.

## 14. Completion checklist
- [ ] Filter analysis
- [ ] All checks
- [ ] Service + step
- [ ] Placeholder removed
- [ ] Approval service + checklist + four-eyes
- [ ] UI
- [ ] Alerts
- [ ] Dashboard
- [ ] Tests
- [ ] Docs

## 15. Known limitations
No semantic visual correctness check (human review). The loudness check is advisory.

---

## Cursor prompt
```text
Implement PHASE 11 (Quality validation and approval workflow) of Kids Klub Studio.
Read: docs/05-design/class-diagrams.md §3, docs/04-integrations/ffmpeg-integration.md §7.6–7.7, docs/02-architecture/low-level-design.md §3.15,
docs/05-design/sequence-diagrams.md (#8, #9), docs/01-requirements/functional-requirements.md (FR-QC), docs/01-requirements/acceptance-criteria.md (C),
docs/02-architecture/diagrams/state-machines.md, and docs/implementation-prompts/phase-11-quality-control.md.
Inspect existing code first. Implement sections 5–14. Server-side enforcement: never allow approval/publish of a
non-publishable version. Remove the Phase 9 QC placeholder.
Finish: ./mvnw verify results (FFmpeg fixture tests ran?), update phase-status.md, acceptance criteria and docs.
```
