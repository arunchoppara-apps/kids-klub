# Sequence Diagrams

Participants use class names from the [low-level design](../02-architecture/low-level-design.md). Each diagram is
followed by its failure scenarios and alternative flows.

## 1. Admin creates a drawing topic

```mermaid
sequenceDiagram
    actor CM as Content Manager
    participant TC as TopicController
    participant TS as TopicService
    participant FB as FranchiseBlocklist
    participant DD as TopicDuplicateDetector
    participant TR as ArtTopicRepository
    participant AU as AuditApi
    CM->>TC: POST /topics (TopicForm + CSRF)
    TC->>TC: Bean Validation (@NotBlank, @Size)
    TC->>TS: create(CreateTopicCommand)
    TS->>FB: check(title, keywords)
    TS->>DD: check(categoryId, title)
    DD->>TR: existsByCategoryIdAndNormalizedKey
    DD->>TR: findKeysByCategory (similarity)
    DD-->>TS: NONE | EXACT | SIMILAR(list)
    alt SIMILAR and not confirmed
        TS-->>TC: DuplicateWarning
        TC-->>CM: form re-rendered with warning + "Create anyway"
    else OK or confirmed
        TS->>TR: save(topic status=READY)
        TS->>AU: record(TOPIC_CREATED)
        TC-->>CM: redirect /topics/{publicId} + toast
    end
```
**Failures:**
- Validation errors re-render the form.
- An EXACT duplicate shows an error with a link to the existing topic.
- A franchise match is rejected with an explanation.
- If two users submit the same topic at the same time, the unique constraint `uk_art_topic_category_key` raises
  `DataIntegrityViolationException`, which is mapped to the duplicate error.

## 2. AI generates drawing content (script)

```mermaid
sequenceDiagram
    participant JD as JobDispatcher
    participant SH as ScriptStepHandler
    participant SG as ScriptGenerationService
    participant TQ as TopicQueryApi
    participant PT as PromptTemplateService
    participant TP as TextGenerationProvider (OpenAI)
    participant SV as ScriptValidator
    participant SR as ContentScriptRepository
    JD->>SH: execute(ctx: SCRIPT_GENERATION)
    SH->>SG: generate(projectId, version)
    SG->>SR: findByProjectAndVersion (idempotency)
    alt exists
        SG-->>SH: SKIPPED
    else
        SG->>TQ: topic + category guidance
        SG->>PT: render("script.short"/"script.standard")
        SG->>TP: generateStructured(lesson-script schema, key=script:{p}:{v})
        TP-->>SG: LessonScriptDocument (schema-valid)
        SG->>SV: validate(document, format rules)
        alt invalid (domain)
            SG->>TP: re-prompt with errors (≤2)
        end
        SG->>SR: save ContentScript + scenes + stages (active=true)
        SG-->>SH: SUCCEEDED
    end
```
**Failures:**
- Provider 429/5xx: the step is retried with backoff.
- Validation still fails after 2 re-prompts: the step fails (non-retryable) with the error list.
- Spend cap reached: the step returns to READY at the next window, and the UI shows a warning.
- If the *script review* gate is on, the next step `SCRIPT_REVIEW_GATE` returns AWAITING_INPUT.

## 3. AI artwork generation (vector drawing plan)

```mermaid
sequenceDiagram
    participant AH as ArtworkStepHandler
    participant PG as DrawingPlanGenerator
    participant TP as TextGenerationProvider
    participant PL as PartLibrary
    participant PN as PlanNormalizer
    participant PV as DrawingPlanValidator
    participant SE as SvgExporter
    participant AR as AnimationRenderApi
    participant ST as StorageService
    participant RA as ArtworkRepository
    AH->>PG: generate(script, style)
    PG->>TP: generateStructured(drawing-plan schema)
    TP-->>PG: DrawingPlan
    PG->>PL: expand PART strokes
    PG->>PN: normalise (absolute coords, recentre, scale)
    PG->>PV: validate(plan, script stages)
    alt invalid
        PG->>TP: re-prompt with findings (≤2)
    end
    AH->>SE: export OUTLINE, COLOURED SVG
    AH->>AR: renderFrame(final state) → preview.png
    AH->>AH: preview checks (non-blank ratio, bbox coverage)
    AH->>ST: put svg/png (deterministic keys)
    AH->>RA: save Artwork(plan_json, objects, report)
```
**Failures:**
- Plan invalid after re-prompts: the artwork is saved with status `VALIDATION_FAILED` (for inspection) and the step
  fails. The operator can regenerate or upload an SVG.
- Preview coverage is out of range: the normaliser rescales it; if it is still failing, an advisory finding is
  recorded.
- The optional hero image (feature flag) is a separate, non-blocking sub-call. Its failure is recorded as advisory.

## 4. Drawing-stage generation

```mermaid
sequenceDiagram
    participant DH as DrawingStageStepHandler
    participant AA as ArtworkApi
    participant PM as PathMeasure
    participant SE as SvgExporter
    participant DR as DrawingPathRepository
    participant ST as StorageService
    DH->>AA: activePlan(projectId)
    loop each stroke in stage order
        DH->>PM: length(shape), bbox
    end
    DH->>DR: deleteByArtwork + saveAll (transaction)
    loop stage n
        DH->>SE: export STAGE(n) (cumulative strokes, new strokes highlighted)
        DH->>ST: put stage-0n.svg
    end
    DH->>DH: map plan stage keys ↔ drawing_stage rows (script)
```
**Failures:** a plan stage key with no script stage gets attached to the nearest preceding stage and an advisory is
recorded. Zero-length strokes are dropped with a warning.

## 5. SVG animation generation (scene clips)

```mermaid
sequenceDiagram
    participant AH as AnimationStepHandler
    participant TB as TimelineBuilder
    participant FR as FrameRenderer
    participant FC as FfmpegClient
    participant ST as StorageService
    participant VA as VideoAssetRepository
    AH->>TB: build(plan, scenes, narration durations, template pacing)
    TB-->>AH: Timeline (frame-exact segments)
    loop each scene
        AH->>FC: start process (rawvideo stdin → clip.mp4)
        loop frame i in scene
            AH->>FR: render(i) → BGR bytes
            FR-->>FC: write to stdin
        end
        AH->>FC: close stdin, await exit (timeout)
        AH->>ST: put clip-scene-0n.mp4
        AH->>VA: save VideoAsset(SCENE_CLIP)
        AH->>AH: update step progress %
    end
```
**Failures:**
- FFmpeg exits early (broken pipe): the step fails with the stderr tail.
- Timeout: one retry.
- Cancellation flag: the process is destroyed and the step becomes CANCELLED.
- Clips that already exist with the same key are skipped (resume).

## 6. Voiceover generation

```mermaid
sequenceDiagram
    participant NH as NarrationStepHandler
    participant NS as NarrationService
    participant AR as AudioAssetRepository
    participant SP as SpeechSynthesisProvider
    participant FP as FfprobeClient
    participant ST as StorageService
    NH->>NS: synthesiseAll(projectId, version, voiceProfile)
    loop scene in script
        NS->>NS: normalise text, hash = sha256(text+voice)
        NS->>AR: find(asset_key NARRATION:scene-n, text hash)
        alt exists with same hash
            NS-->>NS: skip
        else
            NS->>SP: synthesize(text, voice)
            SP-->>NS: wav bytes
            NS->>FP: probe duration
            NS->>ST: put narration-scene-n.wav
            NS->>AR: save AudioAsset(duration)
            NS->>NS: update video_scene.actual_duration_ms
        end
    end
```
**Failures:** a provider error triggers a retry; scenes already synthesised are skipped. A zero-duration result is
retried once, then the step fails.

## 7. Complete video rendering (composition)

```mermaid
sequenceDiagram
    participant CH as CompositionStepHandler
    participant VT as VideoTemplateService
    participant AM as AudioMixService
    participant IO as IntroOutroRenderer
    participant VC as VideoComposer
    participant FC as FfmpegClient
    participant FP as FfprobeClient
    participant ST as StorageService
    CH->>VT: template(projectId)
    CH->>ST: download clips, mix.wav, watermark
    CH->>IO: intro.mp4 / outro.mp4 (cached by template version)
    CH->>VC: build filter graph (xfade offsets, drawtext textfiles, overlay)
    VC->>FC: execute (progress → step %)
    CH->>FP: probe final.mp4
    CH->>CH: assert w/h/codec/duration ≈ timeline
    CH->>ST: put final.mp4
    CH->>CH: save VideoAsset(FINAL)
```
Note: `AUDIO_MIXING` runs as its own step before composition (see the workflow doc).
**Failures:** a probe mismatch fails the step (non-retryable, which indicates a bug). Low disk space means
`ResourceGuard` doesn't claim the step, so it stays READY.

## 8. Video quality validation

```mermaid
sequenceDiagram
    participant QH as QualityStepHandler
    participant QS as QualityService
    participant CK as QualityCheck[*]
    participant FA as FfmpegFilterAnalysis
    participant VP as VideoProjectApi
    QH->>QS: run(projectId, version)
    QS->>FA: analyse(final.mp4) — black/freeze/silence/loudness (single pass where possible)
    loop each enabled check
        QS->>CK: run(context)
        CK-->>QS: outcome(status, measured, expected)
    end
    QS->>QS: publishable = no MANDATORY failed/error
    QS->>QS: save report + results
    alt publishable
        QS->>VP: transition(PENDING_APPROVAL)
    else
        QS->>VP: transition(QC_FAILED)
    end
```
**Failures:** a check that throws gives status `ERROR`, which counts as failed if the check is MANDATORY. The report
is still saved.

## 9. Manual video approval

```mermaid
sequenceDiagram
    actor RV as Reviewer
    participant AC as ApprovalController
    participant AS as ApprovalService
    participant QA as QualityApi
    participant VP as VideoProjectApi
    participant JA as JobApi
    participant AU as AuditApi
    RV->>AC: GET /approvals/{project}
    AC-->>RV: player (presigned URL), thumbnail, metadata, QC report, checklist
    RV->>AC: POST decision (APPROVE | REJECT | CHANGES_REQUESTED, checklist, comment)
    AC->>AS: decide(cmd)
    AS->>QA: latestReport(project, version).publishable?
    AS->>AS: four-eyes check, checklist complete
    alt APPROVE
        AS->>VP: transition(APPROVED, approvedVersion=v)
    else REJECT
        AS->>VP: transition(REJECTED)
    else CHANGES_REQUESTED
        AS->>JA: createJob(REGENERATION, fromStep)
        AS->>VP: transition(IN_PRODUCTION)
    end
    AS->>AU: record(VIDEO_APPROVED/REJECTED/...)
    AC-->>RV: redirect + toast
```
**Failures:**
- Report not publishable: the approve button is disabled, and the server rejects the request (defence in depth).
- Optimistic lock conflict (someone else decided first): "already decided" message.

## 10. YouTube OAuth authentication
See [google-oauth-integration.md §2](../04-integrations/google-oauth-integration.md#2-architecture) (full diagram).
**Failures:** access_denied, state mismatch, missing scopes, or a channel already connected to another record (the
existing row is updated).

## 11. YouTube video upload

```mermaid
sequenceDiagram
    participant UH as UploadStepHandler
    participant PA as PublishingService/QualityApi
    participant QL as QuotaLedger
    participant ST as StorageService
    participant YU as YouTubeUploadService
    participant YT as YouTube API
    participant YV as YouTubeVideoRepository
    participant PH as PublishingHistory
    UH->>PA: assert APPROVED/SCHEDULED + publishable + approvedVersion
    UH->>YV: find existing (project, version) with youtube_video_id
    alt already uploaded
        UH-->>UH: SKIPPED
    else
        UH->>QL: reserve(videos.insert)
        UH->>ST: download final.mp4 → scratch
        UH->>YV: save(UPLOADING)
        UH->>PH: UPLOAD_STARTED
        UH->>YU: upload(metadata, file, progress sink)
        YU->>YT: resumable init + chunks
        YT-->>YU: Video(id)
        UH->>YV: update(youtube_video_id, UPLOADED)
        UH->>PH: UPLOAD_COMPLETED
    end
```
Then `YOUTUBE_THUMBNAIL_UPLOAD` runs, then `YOUTUBE_VERIFY`, and the project moves to `PUBLISHED`.
**Failures:**
- quotaExceeded: the step waits for the next quota day.
- 401: refresh and retry.
- `invalid_grant`: REAUTH_REQUIRED.
- Network failure: resume or restart.
- A crash after the upload but before the DB update can produce a **duplicate upload risk**. The primary
  mitigation (ADR-022, diagram #19) persists the session URI before the first byte, and on retry the status query
  returns the completed video. Last resort, only if no session URI was persisted: list the most recent items of the
  channel's uploads playlist and match the exact title and upload time. There is no marker in the public
  description.

## 12. Scheduled publishing

```mermaid
sequenceDiagram
    participant PS as PublishingScheduler (ShedLock, every 60 s)
    participant SR as PublishingScheduleRepository
    participant PUB as PublishingApi
    participant JA as JobApi
    PS->>SR: findDue(status=PENDING, upload_at <= now)
    loop each due schedule
        PS->>PUB: publishScheduled(scheduleId)
        PUB->>PUB: verify project APPROVED/SCHEDULED, QC publishable, channel CONNECTED
        PUB->>JA: createJob(PUBLISH, publishAt = slot_at)
        PUB->>SR: status=UPLOADING, job_id
    end
    Note over JA: Worker runs upload → thumbnail → verify<br/>schedule → SCHEDULED_ON_YOUTUBE
    Note over PS: Later sync: slot_at passed + videos.list status public → PUBLISHED
```
**Failures:**
- Channel needs re-auth: the schedule stays PENDING and an alert is raised. If `slot_at` passes, the schedule becomes
  MISSED and the operator reschedules.
- Upload completes after `slot_at`: the job uploads with `privacyStatus=private` and no `publishAt`, the schedule
  becomes MISSED, and the operator is alerted for a manual decision. Late videos are never auto-published.
- `youtube.api-audited=false`: no job is created. The schedule is in manual mode and raises a reminder alert at
  `upload_at` (ADR-024).

## 13. Failed job retry

```mermaid
sequenceDiagram
    actor CM as Content Manager
    participant JC as JobController
    participant JA as JobApi
    participant DB as video_job / steps
    participant JD as JobDispatcher
    CM->>JC: POST /jobs/{id}/retry?fromStep=ANIMATION_RENDERING
    JC->>JA: retry(jobId, fromStep)
    JA->>DB: set guard active_project_guard=projectId (unique) — conflict if other active job
    JA->>DB: fromStep → READY (attempt=0), downstream → PENDING, job → RUNNING
    JA-->>JC: ok
    JD->>DB: claim READY step (next poll)
    Note over JD: Upstream SUCCEEDED steps untouched → artefacts reused
```
**Automatic retries:** a retryable failure sets the step back to READY with `not_before = now + backoff`. When the
maximum attempts are reached, the step and job become FAILED and an alert is raised.
**Stale lease:** the recovery scheduler resets RUNNING steps whose lease expired.

## 14. Analytics synchronisation

```mermaid
sequenceDiagram
    participant AS as AnalyticsSyncScheduler (ShedLock, 03:00 UTC)
    participant SV as AnalyticsSyncService
    participant CH as ChannelApi
    participant YA as YouTube Analytics API
    participant YD as YouTube Data API
    participant DB as snapshots
    AS->>SV: syncAll()
    loop channel CONNECTED
        SV->>YA: reports.query(channel==MINE, day, last 7 days)
        SV->>YA: reports.query(dimensions=video,day; filters=video==ids (≤200/batch))
        SV->>YD: videos.list(statistics) for lifetime counters
        SV->>DB: upsert snapshots; NULL + availability for missing metrics
    end
```
**Failures:**
- 403 or missing permission: the channel is skipped with a warning.
- Partial data (YouTube analytics lag 24–72 h): the last 3 days are re-synced every run, because upserts are
  idempotent.

## 15. Complete end-to-end video production

```mermaid
sequenceDiagram
    actor CM as Content Manager
    actor RV as Reviewer
    participant UI as Web UI
    participant VPS as VideoProductionService
    participant JE as Job Engine (worker)
    participant AI as OpenAI
    participant FF as FFmpeg
    participant ST as Storage
    participant QC as QualityService
    participant CAL as Calendar/PublishingScheduler
    participant YT as YouTube
    CM->>UI: Create video (topic, SHORT, template, voice)
    UI->>VPS: startProduction
    VPS->>JE: VideoJob + steps (READY: SCRIPT_GENERATION)
    UI-->>CM: job page (polls progress)
    JE->>AI: script (structured)
    JE->>AI: drawing plan (structured)
    JE->>JE: validate, normalise, stages
    JE->>AI: TTS per scene
    JE->>FF: audio mix + loudnorm
    JE->>FF: scene clips (Java2D frames → x264)
    JE->>FF: composition (intro, xfade, overlays, outro)
    JE->>JE: thumbnails (Java2D)
    JE->>ST: all artefacts (deterministic keys)
    JE->>QC: quality validation
    QC-->>UI: PENDING_APPROVAL
    RV->>UI: review → APPROVE
    CM->>UI: schedule to slot (or auto-fill)
    CAL->>JE: PUBLISH job at upload_at
    JE->>YT: upload (private + publishAt, madeForKids=true), thumbnail, verify
    YT-->>CAL: goes public at slot_at
    CAL->>UI: PUBLISHED; analytics sync next day
```
**Alternative flows:** gates (AWAITING_INPUT), regeneration from any step, rejection, and a compilation path
(COMPILATION_ASSEMBLY replaces the per-topic steps).

---

> Diagrams 16–21 were added by the [architecture review](../architecture-review.md) to cover failure-critical
> flows that had no sequence diagram.

## 16. Lease loss, stale-lease recovery and fenced completion (ADR-021)

```mermaid
sequenceDiagram
    participant WA as Worker A (StepExecutor)
    participant WB as Worker B
    participant DB as MySQL (video_job_step)
    participant REC as StaleLeaseRecovery (ShedLock)
    WA->>DB: claim: UPDATE … SET RUNNING, lease_owner=A, attempt=1 WHERE status='READY' AND version=v
    loop every lease/3
        WA->>DB: heartbeat UPDATE … WHERE lease_owner=A AND attempt=1
    end
    Note over WA: long GC pause / network loss → heartbeats stop
    REC->>DB: RUNNING AND lease_expires_at < db_now → READY (attempt stays 1)
    WB->>DB: claim → RUNNING, lease_owner=B, attempt=2
    WA->>DB: complete UPDATE … WHERE lease_owner=A AND attempt=1
    DB-->>WA: 0 rows → LEASE_LOST
    WA->>WA: cancel handler, kill FFmpeg, discard outputs (no domain rows committed)
    WB->>DB: tx{ outputs + SUCCEEDED WHERE lease_owner=B AND attempt=2 + promote next step }
```
**Failures:**
- A can't write a heartbeat for ≥ 2/3 of the lease: A aborts on its own, before recovery hands the step out.
- B and A both uploaded the same deterministic storage key: last-writer-wins on identical content, so it's harmless.
  The orphan cleanup removes any stray objects.

## 17. OAuth access-token refresh and re-authorisation

```mermaid
sequenceDiagram
    participant H as UploadStepHandler
    participant CS as GoogleCredentialStore
    participant DB as oauth_credential
    participant G as Google token endpoint
    participant AL as AlertService (derived)
    H->>CS: credentialFor(channelId)
    CS->>DB: load (encrypted), decrypt with AAD
    alt expires in < 5 min
        CS->>CS: lock(channelId)
        CS->>DB: re-read (another thread may have refreshed)
        CS->>G: refresh_token grant
        alt success
            G-->>CS: access_token, expires_in
            CS->>DB: save encrypted (optimistic version)
        else invalid_grant
            G-->>CS: 400 invalid_grant
            CS->>DB: channel.connection_status = REAUTH_REQUIRED
            CS->>AL: (visible via query) + audit CHANNEL_REAUTH_REQUIRED
            CS-->>H: ChannelReauthRequiredException (non-retryable)
        end
    end
    CS-->>H: Credential (in memory only)
```
**Failures:**
- The token endpoint returns 5xx: a retryable `ExternalServiceException`, and the step backs off.
- An optimistic lock conflict: re-read and use the other thread's token.

## 18. Artwork candidates, critique and the review gate (ADR-026)

```mermaid
sequenceDiagram
    participant AH as ArtworkStepHandler
    participant CAND as ArtworkCandidateService
    participant AI as TextGenerationProvider
    participant V as DrawingPlanValidator
    participant R as AnimationRenderApi.renderFrame
    participant CR as ArtworkCritic (optional)
    participant G as ArtworkReviewGateHandler
    actor RV as Reviewer
    AH->>CAND: generate(script stages, style, N=3)
    loop each candidate
        CAND->>AI: drawing-plan (strict schema, shape-first)
        CAND->>V: validate (stage keys exact, bounds, grammar)
        alt invalid
            CAND->>AI: re-prompt with findings (≤ 2)
        end
        CAND->>R: preview PNG
        CAND->>CR: score 1–5 + reasons (advisory)
    end
    CAND-->>AH: valid candidates ranked (persisted as revisions)
    AH-->>G: next step
    G-->>RV: AWAITING_INPUT (gate default ON)
    RV->>G: pick candidate | regenerate | upload SVG
    G->>G: step SUCCEEDED → DRAWING_STAGE_GENERATION READY
```
**Failures:**
- No valid candidate after re-prompts: the step FAILED with the findings. The reviewer can regenerate or upload an
  SVG.
- The critic is unavailable: ranking falls back to the validation warning count, and production continues.

## 19. Crash-safe resumable upload (ADR-022)

```mermaid
sequenceDiagram
    participant H as UploadStepHandler
    participant YV as youtube_video
    participant RC as YouTubeResumableUploadClient
    participant YT as YouTube upload endpoint
    H->>YV: find (project, version, channel)
    alt youtube_video_id present
        H-->>H: SUCCEEDED (skip)
    else session URI present
        H->>RC: status(sessionUri)
        RC->>YT: PUT, Content-Range: bytes */N
        alt 200/201
            YT-->>RC: Video{id}
            RC-->>H: completed → save id (no duplicate)
        else 308 Range: 0-k
            RC->>YT: PUT chunks from k+1
        else 404/410
            RC-->>H: expired → new session
        end
    else no session
        H->>RC: initiate(metadata)
        RC->>YT: POST uploadType=resumable
        YT-->>RC: Location: sessionUri
        RC->>YV: persist encrypted sessionUri BEFORE first byte
        loop chunks (8 MiB)
            RC->>YT: PUT chunk
            YT-->>RC: 308
            RC->>YV: bytes_uploaded
        end
        YT-->>RC: 200 Video{id}
        RC->>YV: youtube_video_id, UPLOADED
    end
```

## 20. Manual-upload export fallback (ADR-024)

```mermaid
sequenceDiagram
    actor OP as Operator
    participant UI as Web UI
    participant MX as ManualUploadExportService
    participant ST as StorageService
    participant YS as YouTube Studio (manual)
    participant YT as YouTube Data API
    OP->>UI: Download upload package (APPROVED project)
    UI->>MX: export(projectId)
    MX->>MX: assert APPROVED + publishable + metadata frozen
    MX->>ST: stream final.mp4 + thumbnail
    MX-->>OP: ZIP (video.mp4, thumbnail.jpg, metadata.txt)
    OP->>YS: upload manually, set made-for-kids, paste metadata
    OP->>UI: Link video (URL or id)
    UI->>MX: link(projectId, videoId)
    MX->>YT: videos.list(id) (optional verify, 1 unit)
    MX->>MX: youtube_video(publish_state=MANUAL), project PUBLISHED, audit
```

## 21. Job cancellation while a render is running

```mermaid
sequenceDiagram
    actor CM as Content Manager
    participant JA as JobApi
    participant DB as video_job / steps
    participant EX as StepExecutor (worker)
    participant FF as FFmpeg process
    CM->>JA: cancel(jobId)
    JA->>DB: cancel_requested=true, job CANCELLING, PENDING/READY steps → CANCELLED
    EX->>DB: heartbeat (fenced) reads cancel_requested
    EX->>EX: ctx.isCancelled() = true
    EX->>FF: destroy() → destroyForcibly() after 10 s
    EX->>DB: step CANCELLED (fenced), job CANCELLED, active_project_guard = NULL
    EX->>EX: delete scratch dir
```
**Failures:** the worker dies during cancellation. Recovery finds the expired lease with `cancel_requested=true` and
sets CANCELLED instead of READY.
