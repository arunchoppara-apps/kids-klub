# Phase 17: Optimisation, Hardening and Continuous Improvement

## 1. Phase objective
Use production data to improve output quality, throughput, cost and reliability. Close accessibility and security
gaps, reduce technical debt, and prepare for scaling (more channels, languages and workers).

## 2. Scope
**In:**
- performance profiling and tuning (render pipeline, DB queries);
- AI cost optimisation (prompt tuning, caching, model choice per step);
- artwork quality improvements (part library expansion, validator heuristics);
- content variety safeguards;
- accessibility audit (WCAG 2.1 AA);
- dependency and security updates;
- observability improvements;
- multi-worker validation;
- the backlog from `future-enhancements.md`, prioritised.

**Out:** new major products (separate roadmap).

## 3. Prerequisites
Phase 16 live for at least 2–4 weeks, with analytics and production metrics data.

## 4. Dependencies
Phases 15 and 16.

## 5. Detailed implementation tasks
1. Profiling:
   - JFR recording on the worker during renders; find hotspots (frame rendering, PNG/JPEG encoding, GC);
   - optimise (`LayerCache` granularity, reuse of `Path2D` and `BasicStroke`, parallel scene rendering when the
     HEAVY permit allows, FFmpeg presets per format);
   - target from `non-functional-requirements.md` (NFR performance) with before and after numbers recorded.
2. Database:
   - slow query log on MySQL; EXPLAIN on the top 10 queries;
   - add missing indexes via migrations; N+1 checks (Hibernate statistics in dev);
   - archive old `ai_usage_log` and `video_job_step` rows (partitioning or an archive table; document it).
3. AI cost:
   - per-step cost report; A/B prompt versions (prompt_template versions plus a quality rating from reviewers on the
     approval page, 1–5);
   - cheaper models where quality holds; larger `AiResultCache` reuse;
   - adjust spend caps.
4. Artwork quality:
   - review rejection reasons (approval decisions with categories);
   - expand the part library (eyes, mouths, leaves, wheels, …);
   - add validator heuristics (stroke count per stage, overlapping fills, tiny-detail detection);
   - golden test set of 30 topics with a manual quality score tracked per release.
5. Content variety and policy (inauthentic content risk):
   - a similarity check of new scripts against the last N scripts (embedding or n-gram cosine; flag > threshold);
   - template variation rotation (backgrounds, music, intro variants);
   - a QC advisory check "too similar to project X".
6. Accessibility:
   - axe-core run (Playwright or manual) on the main pages; fix contrast, labels, focus order and keyboard operation
     for the calendar;
   - captions: generate SRT from the scene narration timings and upload via `captions.insert` (flag; verify the
     quota cost and scopes).
7. Security:
   - OWASP dependency-check or GitHub Dependabot; update Spring Boot patch versions monthly;
   - ZAP baseline scan against staging; review CSP (remove any remaining inline handlers);
   - rotate the encryption key once (exercise the runbook);
   - review the audit log coverage.
8. Observability: Micrometer timers per step type, a queue-depth gauge, AI spend counter, and a Grafana dashboard
   JSON committed in `deploy/monitoring/` (optional stack).
9. Scaling validation: run 2 worker nodes against the same DB in staging; verify no double-claims (lease logs) and
   that ShedLock jobs run once; document the procedure for adding workers (`scalability-roadmap.md`).
10. Localisation groundwork (if prioritised): i18n message bundles for the UI; a script language field already
    exists, so validate the TTS voice per language.
11. Tech debt: remove all remaining `PLACEHOLDER` markers (grep and fail CI on `PLACEHOLDER(` in `src/main` unless
    allow-listed); raise test coverage on critical modules ≥ 80 % (JaCoCo gate).

## 6. Classes/packages
As required by each improvement (each one is a small, separately reviewable change with its own decision log
entry).

## 7. Database changes
Index migrations and archive tables only via new Flyway migrations with justification.

## 8. Integration changes
Optional: YouTube `captions.insert`. Model changes are configuration-only.

## 9. UI changes
Reviewer quality rating, similarity warning, accessibility fixes, captions tab.

## 10. Unit testing requirements
Similarity scorer; SRT generation timing; new validator heuristics.

## 11. Integration testing requirements
Multi-worker claim test (two engines in one test against MySQL Testcontainers); captions WireMock; performance
regression test (tagged benchmark with thresholds).

## 12. Documentation updates
`phase-status.md`; `implementation-decisions.md` (each optimisation); `scalability-roadmap.md`;
`future-enhancements.md` (move done items); `current-release.md` (release notes).

## 13. Acceptance criteria
- Documented before and after metrics for render time and AI cost per video.
- The accessibility audit has no critical issues.
- No PLACEHOLDER markers remain in production code.
- Two-worker operation verified.

## 14. Completion checklist
- [ ] Profiling + tuning
- [ ] DB tuning
- [ ] AI cost
- [ ] Artwork quality
- [ ] Variety checks
- [ ] Accessibility + captions
- [ ] Security scans
- [ ] Observability
- [ ] Scaling validation
- [ ] Tech-debt gates
- [ ] Docs

## 15. Known limitations
An ongoing phase: run it as recurring improvement cycles (2-week iterations) prioritised by analytics and reviewer
feedback.

---

## Cursor prompt
```text
Execute PHASE 17 (Optimisation and hardening) of Kids Klub Studio — iteration scope: <describe the selected items>.
Read: docs/01-requirements/non-functional-requirements.md, docs/06-implementation/phase-status.md,
docs/06-implementation/implementation-decisions.md, docs/08-product-roadmap/future-enhancements.md,
docs/08-product-roadmap/scalability-roadmap.md, and docs/implementation-prompts/phase-17-optimization.md.
Inspect existing code and recent metrics first. For each selected item: measure before, change, measure after,
add/adjust tests, record a decision entry. Do not change architecture, DB design or API contracts silently — propose
an ADR first if needed. No real API calls in normal tests.
Finish: ./mvnw verify results, before/after numbers, update phase-status.md and docs.
```
