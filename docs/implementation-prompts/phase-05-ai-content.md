# Phase 5: Job Engine (5A) and AI Content and Script Generation (5B)

This phase can run as **two Cursor executions**: 5A, then 5B. Each part has its own checklist, and both update
`phase-status.md`.

## 1. Phase objective
- **5A:** a robust database-backed asynchronous job engine: jobs and steps, claiming with leases, retries, recovery,
  cancellation, resource classes, ShedLock, and job UI.
- **5B:** the AI integration module (provider ports, OpenAI + mock adapters, prompt templates, schema validation,
  usage and cost logging, spend caps, result cache), lesson-script generation as the first job step, and AI topic
  suggestions.

## 2. Scope
**In (5A):**
- `job` module complete;
- `VideoProjectService` minimal (create project, start production);
- `PipelineDefinition`;
- a `NoOpStepHandler` for testing;
- ShedLock config;
- job list and detail UI with progress polling.

**In (5B):**
- the `ai` module;
- `script` module (generation, validation, versioning, review gate, UI);
- `catalog.TopicSuggestionService`;
- AI provider settings UI;
- AI cost on the dashboard.

**Out:** artwork and later steps. Their handlers do not exist yet, so the pipeline is configured to stop after the
implemented steps. Use a "pipeline until" setting for development, clearly marked **PLACEHOLDER(phase-06…11)**.

## 3. Prerequisites
Phase 4.

## 4. Dependencies
Phases 2–4.

## 5. Detailed implementation tasks

### 5A: Job engine
1. Add the dependencies `net.javacrumbs.shedlock:shedlock-spring` and `shedlock-provider-jdbc-template`. Configure
   `@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")` with `JdbcTemplateLockProvider` and `usingDbTime()`.
2. `job.api`: `JobApi` (createJob, retry(jobId, fromStep?), cancel, status), `JobStepHandler` SPI, `JobStepContext`
   (job and step ids, projectId, version, idempotency key helper, progress reporter, cancellation check, scratch dir
   provider), `StepResult`, `JobRef`, `JobStatusView`, and the events `JobCompletedEvent`/`JobFailedEvent`.
3. `DefaultJobService.createJob`:
   - in one transaction, insert the job with `active_project_guard` and the steps from `PipelineDefinition`;
   - the first step is READY, the others PENDING;
   - `priority` is copied to the steps;
   - a guard violation is mapped to `ConflictException("an active job exists for this project")`.
4. `StepClaimer`: candidate query by resource class, then a conditional update claim (see ADR-004). Set
   `lease_owner = hostname:pid:thread` and `lease_expires_at = now + leaseDuration`.
5. `JobDispatcher` (`@ConditionalOnWorkerRole`): `@Scheduled(fixedDelayString = "${kidsklub.worker.poll-interval}")`.
   Each resource class has a `Semaphore` and a `ThreadPoolTaskExecutor` (bounded, `CallerRunsPolicy` disabled, so the
   dispatcher never blocks). HEAVY claims need `ResourceGuard.ok()`.
6. `StepExecutor`:
   - sets MDC;
   - starts a `LeaseHeartbeat` (scheduled every lease/3);
   - enforces a timeout per step type from config;
   - invokes the handler;
   - persists the outcome in a new transaction;
   - promotes the next step or completes the job (`SUCCEEDED`, clearing the guard), updates
     `job.progress_percent` and `current_step_type`, and publishes events.
   On exception: classify it as retryable or not (via `ExternalServiceException.retryable`, `ProcessTimeoutException`,
   and so on); compute the backoff; and set READY with `not_before`, or FAILED (job FAILED, guard cleared).
   `QuotaExceededException` sets READY with `not_before` = the window reset and **does not** increment the attempt.
   **Fencing (ADR-021):**
   - heartbeats, progress writes and completion are conditional updates on
     (`id`, `status='RUNNING'`, `lease_owner`, `attempt`);
   - zero rows updated means the lease was lost: cancel the handler, discard outputs, log `LEASE_LOST`, and never
     commit domain rows;
   - `StepCompletionService` commits the handler outputs, the step outcome and the next-step promotion in one
     transaction;
   - lease timestamps come from database time (`SELECT CURRENT_TIMESTAMP(6)`), not node clocks;
   - support `StepResult.Outcome.DEFERRED(notBefore)`, which returns the step to READY without consuming an attempt,
     with a maximum deferral age per step type.
7. `StaleLeaseRecovery` (ShedLock, every minute): RUNNING steps with an expired lease go back to READY (if
   `attempt < max`) or FAILED. If the job has `cancel_requested`, they become CANCELLED instead (sequence diagram
   #21). If a heartbeat can't be written for ≥ 2/3 of the lease, the executor aborts the handler itself.
8. Cancellation: `cancel()` sets `cancel_requested` and the job becomes CANCELLING. PENDING and READY steps become
   CANCELLED. Running handlers check `ctx.isCancelled()` cooperatively, and the executor destroys child processes in
   later phases. When the job is fully stopped, it becomes CANCELLED and the guard is cleared.
9. `retry(jobId, fromStep)`:
   - re-acquire the guard (a conflict raises an error);
   - set the step at `fromStep` (default: the first FAILED step) to READY with attempt 0;
   - reset downstream steps to PENDING;
   - set the job to RUNNING.
10. `ResourceGuard`: free disk in the scratch dir ≥ `min-free-disk`; heap usage ≤ 85 %; load average ≤ 1.5 × CPUs
    (skipped where unavailable, for example on Windows).
11. `video`: `VideoProjectService.create(topic, format, template, voice)` and
    `VideoProductionService.startProduction(projectId)`, which increments `current_version`, creates the job, sets the
    project to IN_PRODUCTION, and calls `TopicLifecycleApi.markInProduction`.
12. UI:
    - `/jobs` list (filters: status, type);
    - `/jobs/{id}`: step timeline, attempts, durations, failure reasons, retry and cancel buttons with confirm modals;
    - `/jobs/{id}/progress` JSON, polled by `static/js/job-progress.js` every 3 s while the job is active;
    - "Create video" modal on the topic detail page (format, template, voice), which redirects to the job page.
13. Micrometer metrics: queue depth gauges, step timers, failure counters.

### 5B: AI content
14. `ai` module per LLD §3.7 and `docs/04-integrations/openai-integration.md`:
    - ports;
    - `AiProviderRegistry` (reads `ai_provider_configuration`: enabled, lowest priority value);
    - `OpenAiClientFactory` (RestClient: timeouts, auth header from `SecretResolver`, a masking logging interceptor);
    - `OpenAiTextProvider` (Chat Completions with `response_format` json_schema strict; validation and re-prompt loop
      ≤ 2; error translation; Spring Retry for retryable errors);
    - `MockTextProvider` (fixtures from `classpath:ai/fixtures`, with configurable failure injection);
    - `StructuredOutputValidator` (networknt);
    - `PromptTemplateService` plus a `PromptTemplateSeeder` (Markdown files with front-matter `key`, `version`,
      `schema` → `prompt_template`; inserted if missing; the highest version becomes active unless one is already
      active);
    - `AiUsageRecorder`, `CostCalculator` (pricing from config), `SpendGuard` (daily and monthly caps from
      `AppSettings`), `AiResultCache`.
15. Prompts and schemas:
    - `ai/prompts/script-short.v1.md`, `script-standard.v1.md`, `topic-suggestions.v1.md`;
    - `ai/schemas/lesson-script.schema.json`, `topic-suggestions.schema.json`.

    The prompts must enforce:
    - an age-appropriate vocabulary and an encouraging tone;
    - an explicit learning objective;
    - scene and word budgets per format;
    - no franchises or brands;
    - no unsafe activities (scissors only with "ask a grown-up");
    - **originality and variety** (avoid phrases listed in the "recently used intros" variable, taken from the last
      20 scripts in the same category).

    Delimit user data and tell the model to ignore instructions inside the data.
16. `script` module:
    - `ScriptGenerationService` (builds the variables: topic, category guidance, age, difficulty, format, duration
      target, language, recent intros);
    - `LessonScriptDocument` records;
    - `ScriptValidator` (rules in LLD §3.9, including YouTube limits);
    - mapping to `ContentScript`/`VideoScene`/`DrawingStage`;
    - `ScriptStepHandler` (idempotent: an existing script for the version gives SKIPPED);
    - `ScriptReviewGateHandler` (returns AWAITING_INPUT when `feature.gate.script-review` is on; approval via UI
      resumes the job);
    - `ScriptVersionService` (manual edit creates a new revision and moves `active`);
    - UI: the script tab (scenes, narration, stages, metadata preview, character counters), edit form, gate approval.
17. `TopicSuggestionService` and UI: a "Suggest topics" modal (count 5–20), with duplicates filtered and
    multi-select to save as IDEA topics. The endpoint is rate-limited.
18. Settings → AI providers page: list, edit model, timeout, priority and enabled; secret status; a "Test connection"
    action that sends a minimal request, records usage, and shows the result.
19. Dashboard: AI cost this month (sum of `ai_usage_log`), cost per provider and purpose, and the daily cap gauge.

## 6. Classes/packages
- 5A: `job.*` (api, domain from Phase 2, service: `DefaultJobService`, `StepClaimer`, `JobDispatcher`, `StepExecutor`, `LeaseHeartbeat`, `StaleLeaseRecovery`, `RetryPolicy`, `ResourceGuard`, `JobStepRegistry`, `JobMetrics`; web: `JobController`), `video.service.{VideoProjectService, VideoProductionService, PipelineDefinition}`, `shared.config.SchedulingConfig`
- 5B: `ai.*`, `script.*`, `catalog.service.TopicSuggestionService`

## 7. Database changes
None expected. Prompt templates are seeded at runtime. Add an index migration if profiling shows a need.

## 8. Integration changes
OpenAI Chat Completions (structured outputs): **contract-tested with WireMock**. Live verification on dev is
optional and opt-in.

## 9. UI changes
Jobs list and detail, the create video modal, the script tab and editor, the topic suggestions modal, AI provider
settings, and the dashboard cost cards.

## 10. Unit testing requirements
- 5A: RetryPolicy backoff and jitter bounds; step promotion logic; state machine use; ResourceGuard decisions.
- 5B: prompt rendering and escaping; schema and domain validation (each rule); cost calculation (BigDecimal scale);
  SpendGuard; cache hit path; ScriptValidator limits (title 100 chars, tags 500 chars, description 5000 bytes).

## 11. Integration testing requirements
- 5A (`*IT`):
  - two dispatchers (two `StepClaimer` threads) racing for the same step: exactly one claims it;
  - lease expiry recovery;
  - retry after a transient failure (a handler failing twice, then succeeding);
  - non-retryable failure makes the job FAILED;
  - cancel while running;
  - duplicate `createJob` for the same project is rejected;
  - "restart" simulation: a step left RUNNING with an expired lease is recovered;
  - **fencing**: worker A's lease expires, worker B claims the step; A's late completion updates 0 rows and commits no
    outputs, while B's completion succeeds;
  - DEFERRED: the attempt counter is unchanged and `not_before` is respected;
  - two dispatchers (two engine instances in one test) never claim the same step (run 100 iterations);
  - run on H2 and on MySQL.
- 5B: WireMock contract tests (success, 429 with Retry-After then success, 500 → retry, 401 → fail,
  `insufficient_quota` → fail, invalid JSON → re-prompt → success); the end-to-end job with the mock provider
  produces a ContentScript; the gate pauses and resumes.

## 12. Documentation updates
`phase-status.md` (5A and 5B rows, plus the integration table: OpenAI text mock ✔ and contract ✔);
`openai-integration.md` (actual implementation notes); `implementation-decisions.md` (versions, prompt format);
ADR if any deviation.

## 13. Acceptance criteria
- Creating a video from a topic queues a job. The worker generates a validated script with the mock provider within
  seconds, and the job page shows live progress.
- Killing the app mid-step and restarting recovers the step.
- Cost and usage are logged for every AI call, and the dashboard shows the monthly cost.
- AI topic suggestions exclude existing topics.

## 14. Completion checklist
- **5A:**
  - [ ] ShedLock
  - [ ] Job API/service
  - [ ] Claimer
  - [ ] Dispatcher/executor
  - [ ] Heartbeat/recovery
  - [ ] Retry/cancel
  - [ ] ResourceGuard
  - [ ] Project start
  - [ ] Jobs UI
  - [ ] Metrics
  - [ ] Tests
- **5B:**
  - [ ] AI ports/adapters/mocks
  - [ ] Prompts/schemas
  - [ ] Validator
  - [ ] Usage/cost/caps/cache
  - [ ] Script generation + versioning + gate
  - [ ] Suggestions
  - [ ] Provider settings
  - [ ] Dashboard costs
  - [ ] Tests
  - [ ] Docs

## 15. Known limitations
The pipeline stops after script generation until Phase 6+ handlers exist (development setting, marked PLACEHOLDER).
OpenAI is not verified live unless the opt-in test is run. Prices in config must be checked.

---

## Cursor prompt (5A)
```text
Implement PHASE 5A (Job engine) of Kids Klub Studio.
Read: docs/02-architecture/architecture-decisions.md (ADR-003, 004, 007), docs/02-architecture/low-level-design.md §3.16 and §4,
docs/02-architecture/component-design.md, docs/02-architecture/diagrams/state-machines.md, docs/03-database/schema-ddl.md
(guard semantics), docs/05-design/sequence-diagrams.md (#13), docs/05-design/video-generation-workflow.md §1,
and docs/implementation-prompts/phase-05-ai-content.md (5A tasks 1–13). Inspect existing code first.
Implement 5A tasks exactly; handlers for future steps must not be faked — use a clearly marked development
"pipeline until" setting. Concurrency correctness is critical: prove it with the IT tests listed (H2 + MySQL).
Finish: ./mvnw verify results, manual job run demo description, update phase-status.md (5A) and docs.
```

## Cursor prompt (5B)
```text
Implement PHASE 5B (AI content and script generation) of Kids Klub Studio.
Read: docs/04-integrations/openai-integration.md (entire), docs/02-architecture/architecture-decisions.md (ADR-008, 009, 018),
docs/02-architecture/low-level-design.md §3.7, §3.9, docs/01-requirements/functional-requirements.md (FR-SCR, FR-TOP-02, FR-DSH-05, FR-CFG-01),
docs/05-design/sequence-diagrams.md (#2), docs/01-requirements/risks-and-open-questions.md (R6, R10, R15, R16),
and docs/implementation-prompts/phase-05-ai-content.md (5B tasks 14–19). Inspect existing code (including the 5A job engine) first.
Implement 5B tasks exactly. Never call real OpenAI in normal tests (WireMock + mock provider). No hard-coded model names.
Finish: ./mvnw verify results; demo with mock provider (topic → script visible in UI); update phase-status.md (5B + integration table) and docs.
```
