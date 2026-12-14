# Architecture Review and Validation

| | |
|---|---|
| **Date** | 2026-12-07 |
| **Reviewer role** | Independent principal software architect |
| **Scope** | Every document under `docs/` (requirements, HLD, LLD, ADRs, DDL, ER diagrams, integrations, sequences, roadmap, phase prompts, deployment) |
| **Code reviewed** | None exists; this is a design-only review. No application code was written |
| **Outcome** | **Ready for Phase 1.** Phase 2 onward is conditional on a GO from the Phase 1B artwork spike. All critical issues found are corrected in the docs |

---

## 1. Executive summary

The blueprint is fundamentally sound:
- a modular monolith with web and worker roles;
- a DB-backed lease queue;
- vector drawing plans rendered by Java2D and streamed to FFmpeg;
- strict QC plus human approval before publishing;
- secrets kept in the environment, and tokens encrypted.

The technology choices fit a single-developer team and a small DigitalOcean footprint.

The review found **9 critical issues** and **17 significant issues**. They fall into three themes:
1. **Unrealistic or unverified assumptions:** artwork generation reliability; cross-process resume with
   `MediaHttpUploader`; "make locked private videos public manually"; YouTube audit timing.
2. **Correctness gaps under failure:** duplicate step execution after lease loss; duplicate YouTube uploads after a
   crash; published metadata that could differ from what was approved; regeneration racing a publish.
3. **Documentation drift:** the Phase 12–15 prompts used module, class, table and strategy names that contradicted
   the LLD and DDL.

All of them are resolved by **ADR-021 to ADR-029**, with DDL changes, two new or split phases (1B, 16A/16B), rewritten
Phase 12–14 prompts, six new sequence diagrams and extended testing requirements. The revised plan is **about 80
dev-days** (16 weeks), giving a go-live in **early-to-mid May 2027** with contingency.

---

## 2. Can the system generate an original drawing tutorial from a single topic?

This was the review's primary question.

**Short answer:** yes for a constrained domain of simple, cartoon-style subjects, with human approval of the artwork.
No, if the expectation is fully unattended generation of arbitrary subjects at consistent quality.

| Capability required | Realistic today? | How the design handles it |
|---|---|---|
| Lesson script (steps, narration, metadata) from a topic | **Yes.** LLM structured output is reliable | JSON schema plus domain validators, with up to 2 re-prompts (ADR-009) |
| A recognisable drawing as exact coordinates | **Partially.** LLMs are weak at precise geometry; free Bézier output is often lumpy or mis-proportioned | **Shape-first grammar** (circles, ellipses, rects, polygons, library **parts**), free paths limited to 6 segments or fewer (ADR-026) |
| Natural tutorial stroke order (big shapes, then details, then face) | **Mostly.** Ordering is a language-level skill that LLMs handle well | Stage keys come from the script; few-shot examples; validator heuristics |
| Consistent intermediate stages | **Yes, by construction** | Stages are cumulative subsets of one plan, never separate generations (ADR-005) |
| Detecting "this doesn't look like an elephant" | **Partially.** Vision models can judge recognisability, but not reliably enough to auto-approve | `ArtworkCritic` is **advisory** and only ranks candidates. A **human artwork gate is on by default** |
| Raster image to animatable strokes | **No** (no reliable centre-line stroke order) | Rejected for stroke animation; raster is optional and used only for thumbnail backgrounds |
| Originality (not copying characters) | **Yes, with guards** | Franchise blocklist, prompt rules, reviewer checklist item |

**What changed:**
- **Phase 1B, a go/no-go spike:** 20 topics × 3 candidates with real models. GO requires ≥ 70 % of topics with a
  best-of-3 candidate scoring ≥ 4 for recognisability, ≥ 90 % schema validity and ≤ $0.10 per topic. A NO-GO pivots
  to SVG-upload-first, with AI for script, narration and metadata; the rest of the architecture is unchanged.
- **Best-of-3 candidates** plus an advisory critic plus a **default-on artwork gate**. A reviewer picking a candidate
  costs seconds, and a bad plan costs cents rather than minutes of rendering.
- The **SVG upload is promoted to MVP-mandatory** as the primary fallback, and topics too complex for the grammar
  are flagged HARD.
- The stage-key match is now **exact** (the earlier "±1 stage" tolerance was incompatible with the scene and stage
  mapping).

**Verdict:** the architecture no longer depends on unrealistic AI capabilities. Its reliability comes from
constraints, ranking and human review, and the docs never claim that generated artwork reproduces a source
illustration.

---

## 3. Review findings by area

Severity: 🔴 critical (would cause incorrect behaviour, policy violations or project failure) · 🟠 significant ·
🟡 minor. Every 🔴 and 🟠 finding is **resolved** in the docs unless it's marked as open.

### 3.1 Missing requirements
| # | Finding | Sev. | Resolution |
|---|---|---|---|
| MR-1 | No go-live path if the YouTube API audit is delayed (unaudited uploads are locked private) | 🔴 | FR-YT-11 manual-upload export plus video linking (ADR-024) |
| MR-2 | No requirement that published metadata equals the approved metadata | 🔴 | FR-QC-11 and the `publish_metadata` freeze (ADR-027) |
| MR-3 | No crash-safe, no-duplicate upload requirement | 🔴 | FR-YT-10 (ADR-022) |
| MR-4 | Artwork candidates and the default-on gate were not required; SVG upload was "Should" | 🟠 | FR-ART-08/09 raised to M; FR-ART-10/11 added |
| MR-5 | Public privacy policy and terms pages (needed for OAuth and the audit) not listed | 🟠 | FR-SEC-05, 16A host |
| MR-6 | Key rotation runbook not a requirement | 🟠 | FR-SEC-04 |
| MR-7 | Retention of intermediate artefacts (storage cost grows per regeneration) | 🟠 | FR-VID-11 |
| MR-8 | Password change and reset was in the Phase 3 prompt but missing from the FRs | 🟡 | FR-SEC-03 |
| MR-9 | Captions (accessibility, reach) | 🟡 | FR-VID-10 (S, Phase 17) |
| MR-10 | Feature flag to gate public publishing on audit status | 🟠 | FR-YT-12 and `youtube.api-audited` |

COPPA note: the system collects no data from children (there are no child users), so COPPA obligations are met
through the made-for-kids designation and content rules, which the docs already cover.

### 3.2 Conflicting architectural decisions
| # | Conflict | Sev. | Resolution |
|---|---|---|---|
| CF-1 | The DDL and sequence #12 assume upload in advance with `publishAt`; the Phase 14 prompt added an "APP_TRIGGERED" default strategy | 🔴 | A single strategy (ADR-024); Phase 14 rewritten |
| CF-2 | The Phase 12 prompt created a `channel` module and its own class names; the LLD puts OAuth in `publishing` (`GoogleCredentialStore`, `YouTubeOAuthController`) | 🟠 | Phase 12 rewritten to the LLD; rule added: **LLD and DDL names are authoritative** |
| CF-3 | Phases 13–15 referenced non-existent tables (`youtube_upload`, `schedule_slot_rule`, `video_stats_snapshot`, `channel_daily_stats`, `ai_request_log`) | 🟠 | Prompts realigned to the V7 names and `ai_usage_log` |
| CF-4 | `containsSyntheticMedia` default: TRUE in Phase 13, FALSE in the DDL and the YouTube doc | 🟠 | Template default FALSE, explicit, frozen in metadata, on the reviewer checklist (YouTube doc §4) |
| CF-5 | OAuth scopes (`upload`, `readonly`) couldn't call `videos.update` or `playlistItems.insert`, which Phases 13–14 required | 🔴 | ADR-023: add `youtube.force-ssl`, drop `readonly`; playlists deferred |
| CF-6 | ADR-012 and Phase 13 relied on `MediaHttpUploader` to persist and resume a session URI across processes, which it doesn't support | 🔴 | ADR-022: own resumable-protocol client |
| CF-7 | Artwork validator "stage count ±1" vs the 1:1 `drawing_stage.stage_key` mapping | 🟠 | Exact match (ADR-026) |
| CF-8 | The roadmap said Phase 16 can start after Phase 4, but the Phase 16 prompt required Phases 1–15 | 🟠 | Split into 16A (after Phase 4) and 16B (go-live) |
| CF-9 | Publishing and analytics schedulers placed on the **worker** in the prompts, on **web** in ADR-003 and the LLD | 🟡 | Web role (ADR-024 note); prompts fixed |
| CF-10 | Encryption: the AAD was the key id only in the code sample, `v1:{kid}:` in Phase 12, a separate `key_id` column in the DDL; a JPA converter in the LLD can't supply a row-bound AAD | 🟠 | ADR-025: one format, row and column AAD, explicit encryption in stores, no converter. Phase 3 and Phase 12 aligned (Phase 3 builds it, Phase 12 verifies it) |
| CF-11 | YouTube audit "submit early in Phase 12 / at Phase 3" vs the audit needing a working client | 🟠 | Submit after the Phase 13 dry-run; manual export covers the gap |
| CF-12 | M4 milestone attributed to both Phase 13 and Phase 14 | 🟡 | M4 part 1 (Phase 13) and M4 complete (Phase 14) |
| CF-13 | Alerts: a notification table in Phase 11 vs none in the DDL; worker heartbeat "maybe a table" in Phase 9 | 🟡 | ADR-029: derived alerts, a `worker_node` table |
| CF-14 | Roadmap total "78 days" vs a table summing to 74 | 🟡 | Recomputed: about 80 days, all allocated |

### 3.3 Database relationships
The relationships are valid overall. Projects own versioned artefacts; scripts own scenes and stages; artwork owns
paths that reference stages; jobs own steps; reports own results; channels own credentials, videos, rules and
schedules. There's no cascade delete, which is deliberate (the deletion strategies are documented).

| # | Finding | Sev. | Resolution |
|---|---|---|---|
| DB-1 | `youtube_video` had no uniqueness per (project, version, channel), so retries could create rows and uploads | 🔴 | `uk_youtube_video_target` |
| DB-2 | No storage for approved metadata | 🔴 | `publish_metadata` (V6) |
| DB-3 | `youtube_channel` lacked `last_verified_at` and `uploads_playlist_id`, which the prompts needed | 🟠 | Added to V4 |
| DB-4 | The `publishing_schedule` status had no state for missed slots | 🟠 | `MISSED` (DDL, state machine, sequence #12) |
| DB-5 | Worker visibility across droplets | 🟡 | `worker_node` (V6) |
| DB-6 | Regeneration clones script, scene, stage and path rows per version, so row counts grow (about 150 rows per regeneration) | 🟡 | Accepted. Volume is small; FR-VID-11 retention covers binaries |
| DB-7 | `ai_usage_log.project_id` and `job_step_id` are soft references | 🟡 | Intentional (the logs outlive projects); documented |
| DB-8 | `video_job.active_project_guard` uses negative values for the publish family | 🟡 | Accepted (clever but documented); cheaper than a second column |

The total is now **43 tables**.

### 3.4 H2 ↔ MySQL compatibility
They're compatible within the portable subset (ADR-013), with these validated caveats:

| # | Item | Status |
|---|---|---|
| H-1 | Multiple NULLs in UNIQUE guard columns | Allowed in both engines. **Tests are now mandatory on both** (Phase 2) |
| H-2 | `TEXT`/`LONGTEXT` vs Hibernate `validate`: H2 reports CLOB, MySQL reports LONGVARCHAR | Rule: MySQL validation is authoritative; H2 may use `ddl-auto=none` with a recorded decision (`database-design.md §6`) |
| H-3 | `INSERT … SELECT … WHERE NOT EXISTS` in repeatable seeds | MySQL needs `FROM DUAL`, which H2 accepts. Documented in Phase 2 |
| H-4 | Date arithmetic in SQL (`DATE_ADD` vs `DATEADD`) | Avoided: lease times use the DB clock read once, with arithmetic in Java (ADR-021) |
| H-5 | `BOOLEAN` as MySQL `TINYINT(1)` | Fine with Connector/J's default `tinyInt1isBit=true` |
| H-6 | Identifier case | All lowercase; `DATABASE_TO_LOWER=TRUE`. Safe with Linux MySQL's case sensitivity |
| H-7 | MySQL version: Ubuntu 24.04 ships 8.0, CI uses 8.4 | Already documented: install 8.4 from the MySQL APT repo, or pin CI to 8.0 |
| H-8 | ShedLock `TIMESTAMP(3)` has a 2038 range | Accepted (library convention); revisit before 2037 |
| H-9 | Skip-locked claims | Not used (conditional UPDATE); portable |

### 3.5 Migration issues
| # | Finding | Resolution |
|---|---|---|
| MG-1 | No migration has been applied yet, so the review's DDL changes are edited **in place** in the V4, V6 and V7 design reference. After Phase 2, applied migrations are immutable (checksums) | `migration-strategy.md` rule 10; new changes need new `V` files |
| MG-2 | Rolling deploys: web runs Flyway, workers have `FlywaySchemaGuard`. A worker on an old build briefly sees a new schema | `migration-strategy.md` rule 9: **expand/contract** migrations (add nullable columns first, drop later). Deploy order: web (migrate), then worker |
| MG-3 | `R__local_seed_data.sql` re-runs on every checksum change | It must be idempotent (Phase 2) |
| MG-4 | V8 reference data with fixed `public_id`s | Fine. Changes go in new V files, never edits |
| MG-5 | Large-table ALTERs later (`ai_usage_log`, `audit_log`) | MySQL 8 online DDL (`ALGORITHM=INSTANT/INPLACE`), checked in Phase 17 |

### 3.6 External integration boundaries
- **Clean:**
  - AI behind `ai.api` ports;
  - YouTube and Google only in `publishing` (analytics gets clients through the publishing API);
  - storage behind `StorageService`;
  - processes only via `media.ProcessRunner`;
  - ArchUnit enforces the boundaries.
- 🟠 **IB-1:** the advisory vision critic needs image input. `StructuredRequest` was extended with `imageAttachments`
  (LLD §3.7).
- 🟠 **IB-2:** automatic cross-provider failover for structured content would silently change style and schema
  behaviour. Rule: no mid-job failover; fail and retry (LLD §3.7).
- 🟡 **IB-3:** OpenAI strict structured outputs support a JSON Schema subset, so numeric bounds and grammar are
  enforced server-side (LLD §3.7).

### 3.7 YouTube OAuth and upload workflows
| # | Finding | Sev. | Resolution |
|---|---|---|---|
| YT-1 | Scopes didn't cover reschedule or unschedule | 🔴 | ADR-023 |
| YT-2 | Cross-process resume and duplicate prevention were impossible with the chosen library approach | 🔴 | ADR-022, sequence #19 |
| YT-3 | The claim "operator can make API-uploaded private videos public in Studio" is unverified and contradicts Google's "locked" wording | 🔴 | Removed. Manual-upload export instead (ADR-024); verify with a test upload |
| YT-4 | Testing-mode consent screen means 7-day token expiry; verification takes weeks | 🟠 | *In production* while unverified (warning screen, owner only); verification off the critical path |
| YT-5 | The audit needs a working demo, so it can't be submitted at Phase 3 | 🟠 | Submit after the Phase 13 dry-run |
| YT-6 | Duplicate-detection "marker in public description" pollutes kids' descriptions | 🟡 | Replaced by the session-status query, with an uploads-playlist title match as a last resort |
| YT-7 | YouTube can override made-for-kids | 🟡 | Verify step reads back `status.madeForKids` and warns on a mismatch |
| YT-8 | Quota charged again when a session expires and restarts | 🟡 | Documented; recorded in the ledger |
| YT-9 | Verify polling blocked a thread | 🟠 | `DEFERRED` outcome (ADR-021) |

### 3.8 AI provider abstractions
They're sound: own ports, `RestClient` adapters, schemas plus validators, versioned prompts, idempotent result cache,
spend guard, `BigDecimal` costs, and mocks by default. The additions are IB-1 to IB-3 above. Model names stay in
configuration, and they're examples to verify at implementation time.

### 3.9 Artwork-to-drawing-stage conversion feasibility
Covered in §2. The **stage conversion itself** (plan → `DrawingPath` rows → cumulative stage SVGs → timeline) is
deterministic and low risk once a valid plan exists: arc lengths via `FlatteningPathIterator`, fills from closed
shapes, parts expanded before persistence. The risk is concentrated entirely in **plan quality**, which is now gated
by Phase 1B, candidates and the human gate.

### 3.10 SVG and FFmpeg rendering architecture
It's sound: a Java2D frame renderer with a layer cache, `TYPE_3BYTE_BGR` matching `bgr24`, raw frames piped to x264,
argument-list-only processes, `textfile=` overlays and bundled fonts.

| # | Finding | Sev. | Resolution |
|---|---|---|---|
| RN-1 | Audio and video alignment were ambiguous: the template intro, outro and `xfade` overlaps vs scene-relative narration offsets | 🔴 | ADR-028: a single full-programme timeline with transitions as overlaps, and a duration-parity test |
| RN-2 | Double encoding (scene clips, then the final) causes generation loss | 🟡 | Encode scene clips as high-quality intermediates (`crf` 16–18, `veryfast`); the final encode is from the template. This is already in the scalability-roadmap optimisation backlog; Phase 9 applies it |
| RN-3 | Golden-frame tests depend on the FFmpeg and JDK versions | 🟡 | Pin the FFmpeg build (static) in CI and on the worker; compare with tolerance |
| RN-4 | Pipe throughput (1080×1920×3 at 30 fps is about 187 MB/s) | 🟡 | Fine on a local pipe; x264 is the bottleneck, measured by the Phase 9 benchmark |
| RN-5 | The SVG/CSS preview can differ slightly from the Java2D render | 🟡 | Documented (ADR-006) |

### 3.11 Asynchronous job processing
The design is solid: a single-table claim index, resource-class permits, `ResourceGuard`, backoff with jitter,
gates through `AWAITING_INPUT`, regeneration with artefact carry-over. The additions:
- fencing and self-abort on heartbeat loss (ADR-021);
- the `DEFERRED` outcome (ADR-021);
- cancellation during recovery (sequence #21);
- a `worker_node` heartbeat (ADR-029).

🟡 A gate left in `AWAITING_INPUT` holds the project's production guard, which is intended. Derived alerts show
gates older than 48 h.

### 3.12 Race conditions and duplicate job risks
| # | Race | Before | Now |
|---|---|---|---|
| RC-1 | Two workers claim the same step | Safe (conditional UPDATE) | Safe; tested on MySQL too |
| RC-2 | A lease expires while the step is still running, and two executions follow | 🔴 Stale worker could overwrite the outcome | Fenced completion; DB-time leases; self-abort (ADR-021, seq #16) |
| RC-3 | Crash after the YouTube upload completes but before the id is persisted | 🔴 Duplicate public video | Session persisted before the first byte; status query (ADR-022, seq #19) |
| RC-4 | Two active production jobs for one project | Safe (guard) | Safe |
| RC-5 | Regeneration during a SCHEDULED or PUBLISHING state (different guard families) | 🟠 Version could change mid-publish | `ProjectStatusMachine` rejects it; uploads use `approved_version` only |
| RC-6 | Scheduler and "publish now" at the same moment | Safe (publish guard `-projectId`) | Safe |
| RC-7 | Double-booking a slot or double-scheduling a project | Safe (unique guards) | Safe; concurrent test on both DBs |
| RC-8 | Concurrent token refresh on web and worker nodes | 🟡 A JVM lock doesn't span nodes | The optimistic `version` on `oauth_credential` resolves it; re-read on conflict (seq #17) |
| RC-9 | Concurrent quota reservations | 🟠 Read-modify-write could overspend | Atomic conditional `UPDATE … units_used + :u <= units_budget` |
| RC-10 | Metadata edited during upload | 🔴 Possible mismatch | Upload uses the frozen row only (ADR-027) |
| RC-11 | Two reviewers decide at once | Safe (optimistic lock) | Safe |
| RC-12 | Duplicate scheduled jobs across nodes | Safe (ShedLock with `usingDbTime()`) | Safe |

### 3.13 Security and credential management
**Strong:**
- secrets only in environment variables, with references in the DB;
- AES-GCM tokens;
- CSRF and CSP;
- SVG sanitisation and XXE hardening;
- a path-traversal guard;
- no shell processes;
- log masking;
- the H2 console local-only;
- actuator restricted;
- rate limiting;
- RBAC with a four-eyes option.

| # | Finding | Sev. | Resolution |
|---|---|---|---|
| SE-1 | Row-unbound AAD allowed ciphertext swapping between rows | 🟠 | ADR-025 |
| SE-2 | Restoring DB backups without the key ring leaves tokens unusable; the ring wasn't in the backup plan | 🟠 | Admin task: store the key ring offline, separately (Phase 16, R23) |
| SE-3 | Dependency scanning was only in Phase 17 | 🟠 | Dependabot from Phase 1 |
| SE-4 | The resumable session URI is a bearer credential | 🟡 | Already encrypted; now in ADR-025 format |
| SE-5 | Secret-leak regression tests only ad hoc | 🟡 | Cross-cutting security suite (testing strategy §5b) |
| SE-6 | Presigned or signed media URLs | 🟡 | Keep lifetimes at 15 minutes or less (already in the storage doc); never log the URLs |
| SE-7 | Login brute-force originally a single username+IP bucket only | 🟠 | **ADR-030** (triple limits, generic errors, progressive delay, MFA at go-live); see §9 |

### 3.14 Deployment resource requirements
| # | Finding | Sev. | Resolution |
|---|---|---|---|
| DP-1 | Web droplet (4 GB) running a JVM with `-Xmx1536m`, MySQL with a 1 GB buffer pool and Apache exceeds the 85 % rule | 🟠 | `-Xmx1g`, buffer pool 768M, 2 GB swap; or 8 GB or Managed MySQL (`production-deployment.md`) |
| DP-2 | Worker (CPU-Optimised 4 vCPU, 8 GB) | OK | `-Xmx3g` plus FFmpeg peaks fit. Shared-vCPU Basic plans may throttle sustained renders, so it's the cheaper option with slower renders |
| DP-3 | No real MySQL or HTTPS host until the end | 🟠 | 16A after Phase 4 |
| DP-4 | Clock skew between nodes | 🟡 | chrony plus DB-time leases |

### 3.15 Scalability
Fit for the target, which is tens of videos per day.
- **The real ceiling is YouTube quota** (about 6 uploads per day at the default), not compute.
- The DB-polling queue scales to about 10 workers before polling load matters (`JobQueue` interface for a later
  broker).
- Adding web nodes would need shared sessions (Spring Session JDBC or sticky sessions) and a distributed rate-limit
  store (ADR-019). Neither is needed for MVP. Both are now recorded in `08-product-roadmap/scalability-roadmap.md`.
- Worker scale-out is validated in Phase 17 with two workers.

### 3.16 Phase dependencies
| # | Finding | Resolution |
|---|---|---|
| PD-1 | The highest risk (artwork) was tested only in Phase 6, after about 35 dev-days | Phase 1B gate after Phase 1 |
| PD-2 | Phase 16 dependency contradiction | 16A and 16B |
| PD-3 | Phase 12 only needs Phase 3 | Documented as parallelisable; sequenced after 11 for one developer |
| PD-4 | M3 needs real-provider tests on dev | Enabled by 16A |
| PD-5 | The encryptor is built in Phase 3 but was re-specified in Phase 12 | Phase 12 now verifies and extends it |
| PD-6 | Placeholders: the Phase 7 estimated durations (removed in Phase 8), the Phase 9 QC placeholder (removed in Phase 11), the Phase 10 brand assets | All explicitly marked, each with a removal phase |

### 3.17 Prompt completeness
| Phase | 15 sections + prompt | Assessment after the review |
|---|---|---|
| 0 | ✔ | Docs phase (complete) |
| 1, 1B | ✔ | Detailed and executable. 1B is new |
| 2–6 | ✔ | Detailed. Updated for 43 tables, `FROM DUAL`, H2 validate, fencing, `DEFERRED`, candidates and critic |
| 7–11 | ✔ | Detailed. Updated for ADR-028, the `worker_node` table, derived alerts and frozen metadata |
| 12–14 | ✔ | **Rewritten** to match the LLD and DDL and ADR-022 to ADR-025 and ADR-027 |
| 15 | ✔ | Names fixed |
| 16 | ✔ | Split into 16A and 16B; memory budget; key ring backup |
| 17 | ✔ | A backlog phase by design; requires an iteration scope per run |

A rule was added to the prompt README: the LLD and DDL are authoritative for names, and every prompt from Phase 2
onward reads this review.

### 3.18 Missing sequence diagrams
These were added to `sequence-diagrams.md`:
- **#16** lease loss and fenced completion;
- **#17** token refresh and re-authorisation;
- **#18** artwork candidates and the gate;
- **#19** crash-safe resumable upload;
- **#20** manual-upload export;
- **#21** cancellation during a render.

Key rotation and backup or restore are covered as runbooks (Phase 12 and 16) rather than diagrams.

### 3.19 Testing coverage
The plan was already good: a pyramid, Testcontainers, WireMock, golden frames, ArchUnit, and no real credits in
ordinary tests. The additions (testing strategy §5b and the per-phase table) are:
- fencing and `DEFERRED` tests;
- claim races repeated on MySQL;
- the dialect-parity rule;
- resumable-protocol contract tests, including completed-on-retry;
- publish refused when the metadata isn't frozen;
- an A/V duration-parity invariant;
- a security regression suite (role matrix, headers, secret patterns in logs, HTML and errors);
- a manual artwork-evaluation regression;
- a note that Windows developers need Docker for the MySQL integration tests.

### 3.20 Unnecessary complexity (removed or deferred)
| Item | Decision |
|---|---|
| Second scheduling strategy (APP_TRIGGERED) | **Removed** (ADR-024) |
| Notification table | **Removed**; alerts are derived (ADR-029) |
| Playlist assignment | **Deferred** (FR-YT-13) |
| Third-party calendar library | **Not used**; a server-rendered grid with vanilla JS |
| Compilations, raster hero, sound effects, extra art styles, CSV import, drag-and-drop calendar, auto-fill | Kept behind flags or as Should items; first in the MVP cut line |
| Kept on purpose | MapStruct (cheap, safe), the four-eyes flag (config only), negative guard values (one column), `REGENERATION` as a separate job type (clear history) |

---

## 4. Critical issues (summary)

| ID | Issue | Fixed by |
|---|---|---|
| C-1 | Artwork reliability was assumed rather than validated | ADR-026, Phase 1B, candidates and critic, default-on gate |
| C-2 | Duplicate step execution after lease loss could corrupt outcomes | ADR-021 |
| C-3 | Duplicate YouTube uploads after a crash | ADR-022 |
| C-4 | Missing OAuth scope for reschedule and unschedule | ADR-023 |
| C-5 | No go-live path while the audit is pending; an unverified "make public" claim | ADR-024 |
| C-6 | Published metadata could differ from what was approved | ADR-027 |
| C-7 | A/V alignment was undefined with intro, outro and transitions | ADR-028 |
| C-8 | Conflicting scheduling strategies (DDL vs prompt) | ADR-024; Phase 14 rewritten |
| C-9 | Prompt drift from the LLD and DDL in Phases 12–15 (would have produced the wrong schema and modules) | Prompts rewritten; the authority rule |

---

## 5. Recommended corrections (applied)

| Document | Change |
|---|---|
| `02-architecture/architecture-decisions.md` | ADR-021 to ADR-029 added; ADR-004, 005, 012 and 018 amended |
| `02-architecture/low-level-design.md` | `StepResult.DEFERRED`; fencing; `StepCompletionService`, `WorkerNodeHeartbeat`; artwork candidate and critic classes; resumable client, metadata and manual export services; AI port attachments, fallback and strict-mode rules; no JPA crypto converter |
| `02-architecture/diagrams/state-machines.md` | Re-approval, manual-publish, DEFERRED, cancel-on-recovery and MISSED transitions; the regeneration concurrency rule |
| `03-database/*` | `publish_metadata` and `worker_node` tables; channel columns; `youtube_video` uniqueness and metadata FK; MISSED; 43-table inventory; H2 validate rule; MySQL buffer pool; seed flags (`artwork-review` ON, `artwork-critic`, `youtube-publish`, `youtube.api-audited`) |
| `04-integrations/youtube-integration.md`, `google-oauth-integration.md` | Audit wording and fallback; synthetic-media policy; resumable client; scopes; consent status; encryption format and AAD |
| `05-design/sequence-diagrams.md`, `video-generation-workflow.md` | Diagrams #16–#21; #11 and #12 failure flows; exact stage keys; the programme timeline |
| `01-requirements/*` | New FRs (ART-10/11, QC-11, YT-10..13, SEC-03..05, VID-10/11); risks R19–R24; R1, R3 and R4 updated |
| `06-implementation/*` | Roadmap (1B, 16A/16B, audit timing, about 80 days, milestones); tracker rows, admin tasks and change log; testing additions |
| `07-deployment/production-deployment.md` | Web memory budget and JVM flags |
| `implementation-prompts/*` | New Phase 1B; Phases 1, 2, 3, 5, 6, 7, 8, 9, 11, 15, 16 and 17 updated; Phases 12, 13 and 14 rewritten; the README execution order and authority rule |

---

## 6. Architectural decisions made in this review

| ADR | Decision |
|---|---|
| ADR-021 | Fenced step completion on (`lease_owner`, `attempt`); DB-time leases; self-abort; `DEFERRED` outcome |
| ADR-022 | Own YouTube resumable-upload client; session persisted before the first byte; completion detected on retry |
| ADR-023 | Scopes `youtube.upload`, `youtube.force-ssl`, `yt-analytics.readonly`; consent screen *In production* early |
| ADR-024 | A single `publishAt` scheduling strategy; the `youtube.api-audited` flag; manual-upload export; schedulers on web |
| ADR-025 | Encrypted value format `v1:{kid}:…`, row and column AAD, explicit encryption in stores |
| ADR-026 | Reliable artwork through constraints, candidates, an advisory critic, a human gate and the Phase 1B go/no-go |
| ADR-027 | A frozen `publish_metadata` snapshot is what gets approved and published |
| ADR-028 | The full programme timeline is the single source of A/V alignment |
| ADR-029 | Derived alerts (no table); a `worker_node` heartbeat table |
| ADR-030 | Login brute-force protection, account lockout, MFA at go-live |

---

## 7. Remaining risks

| Risk | Level | Why it remains | Mitigation |
|---|---|---|---|
| R1 Artwork quality | **High** until 1B | It's a model-capability question that only an experiment answers | The 1B gate; a NO-GO pivot path keeps the rest of the architecture |
| R3 YouTube audit outcome and timing | High | External, discretionary | Manual-upload export; private-only API mode |
| R6 "Inauthentic or mass-produced content" policy | High | Policy judgement by YouTube | Human review, originality rules, variety, output caps, captions later |
| R5 Quota (about 6 uploads per day) | Medium | Default allocation | Ledger, forecast, quota-increase request with the audit |
| R16 Model and API changes (models, quota costs, scope rules) | Medium | Fast-moving vendors | Config-driven models and costs; contract tests; the "verify at implementation" notes |
| R13 Golden-frame flakiness across environments | Low–Medium | Rendering differences | Bundled fonts, a pinned FFmpeg, tolerant comparison |
| R22 Web droplet memory | Low–Medium | 4 GB shared host | The budget plus swap; upgrade path |
| R24 Doc and code drift during implementation | Medium | Long project, many prompts | The authority rule; docs updated in the same PR; this review re-run at M2 and M4 |
| R25 Stolen or phished valid passwords bypass lockout | Medium | High | TOTP MFA for ADMIN (16B, ADR-030); optional login IP allowlist |
| R26 Distributed login spray (many IPs, one account) | Medium | Medium | Per-username failure threshold sets `locked_until` (ADR-030) |
| Facts flagged "verify" (quota costs, consent-screen behaviour, locked-private behaviour, strict-mode schema support) | Medium | Couldn't be confirmed without live tests | Each is listed as a verification item in the relevant phase and recorded with a date |

---

## 8. Final implementation readiness assessment

| Area | Readiness |
|---|---|
| Requirements | ✅ Ready (gaps closed) |
| Architecture (HLD, LLD, ADRs) | ✅ Ready |
| Database design (43 tables, portable DDL) | ✅ Ready |
| H2/MySQL strategy | ✅ Ready (MySQL authoritative) |
| AI abstraction | ✅ Ready |
| Artwork generation | 🟨 **Conditional:** depends on the Phase 1B GO |
| Animation and rendering | ✅ Ready |
| Job engine | ✅ Ready (with ADR-021) |
| YouTube OAuth and publishing | ✅ Ready for implementation; 🟨 public publishing depends on the external audit |
| Security | ✅ Ready |
| Deployment | ✅ Ready (16A early, 16B go-live) |
| Phase prompts | ✅ Ready (all 19 prompt files consistent with the LLD and DDL) |
| Testing strategy | ✅ Ready |

**Decision:** the architecture review is **complete**. Application development may begin with **Phase 1 (project
setup)**, followed immediately by **Phase 1B (artwork feasibility spike)**. **Phase 2 must not start until Phase 1B
records a GO**, or a documented pivot ADR after a NO-GO, in `phase-status.md`.

**Re-review triggers:**
- after Phase 1B (artwork decision);
- at M2 (first full video: verify the A/V parity and render benchmarks against the estimates);
- at M4 (first real upload: verify the quota costs, the locked-private behaviour and the consent-screen behaviour).

---

## 9. Post-review amendment: login brute-force protection (2026-12-08)

Following a security review of admin login, the docs now specify **ADR-030** and **FR-SEC-06…09**:

| Control | Phase |
|---|---|
| Triple Bucket4j limits (per IP, per username+IP, per username → `locked_until`), progressive delay, generic errors, ADMIN unlock, login audit | 3 |
| TOTP MFA mandatory for ADMIN in production | 16B (`V10__user_mfa.sql`) |
| Optional login IP allowlist (Apache or CIDR filter) | 16B |
| Distributed rate-limit store; optional CAPTCHA | 17 (backlog) |

**Residual risk (R25):** lockout does not defeat phishing or credential stuffing with a correct password; MFA and
optional IP restriction address that for administrators.
