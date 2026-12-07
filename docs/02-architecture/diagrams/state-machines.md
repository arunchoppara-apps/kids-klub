# State Machines

Transitions are enforced in code by explicit transition tables (`ProjectStatusMachine`, `JobStatusMachine`,
`StepStatusMachine`, `ScheduleStatusMachine`). An illegal transition throws `ConflictException`.

## 1. VideoProject (editorial lifecycle)

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> IN_PRODUCTION: startProduction
    IN_PRODUCTION --> AWAITING_INPUT: gate reached (script/artwork review)
    AWAITING_INPUT --> IN_PRODUCTION: gate approved
    IN_PRODUCTION --> PRODUCTION_FAILED: job failed (max retries)
    PRODUCTION_FAILED --> IN_PRODUCTION: retry / regenerate
    IN_PRODUCTION --> QC_FAILED: mandatory check failed
    IN_PRODUCTION --> PENDING_APPROVAL: all mandatory checks passed
    QC_FAILED --> IN_PRODUCTION: regenerate from step
    PENDING_APPROVAL --> APPROVED: reviewer approves
    PENDING_APPROVAL --> REJECTED: reviewer rejects
    PENDING_APPROVAL --> IN_PRODUCTION: request changes (regenerate)
    REJECTED --> IN_PRODUCTION: regenerate
    APPROVED --> SCHEDULED: assigned to slot
    SCHEDULED --> APPROVED: unscheduled
    APPROVED --> PUBLISHING: publish now
    SCHEDULED --> PUBLISHING: lead time reached
    PUBLISHING --> PUBLISHED: upload verified (public or scheduled on YouTube)
    PUBLISHING --> PUBLISH_FAILED: upload failed (max retries)
    PUBLISH_FAILED --> PUBLISHING: retry
    PUBLISHED --> ARCHIVED
    REJECTED --> ARCHIVED
    DRAFT --> ARCHIVED
```

Note: `PUBLISHED` means "accepted by YouTube with final privacy/publishAt set". `youtube_video.publish_state`
tracks `SCHEDULED_ON_YOUTUBE` vs `LIVE`.

## 2. VideoJob

```mermaid
stateDiagram-v2
    [*] --> QUEUED
    QUEUED --> RUNNING: first step claimed
    RUNNING --> AWAITING_INPUT: gate step
    AWAITING_INPUT --> RUNNING: gate approved
    RUNNING --> SUCCEEDED: last step succeeded
    RUNNING --> FAILED: step failed permanently
    RUNNING --> CANCELLING: cancel requested
    CANCELLING --> CANCELLED: running step observed flag / lease expired
    QUEUED --> CANCELLED: cancel
    FAILED --> RUNNING: retry
```

## 3. VideoJobStep

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> READY: previous step succeeded/skipped
    READY --> RUNNING: claimed (lease)
    RUNNING --> SUCCEEDED
    RUNNING --> SKIPPED: output already exists (idempotent)
    RUNNING --> AWAITING_INPUT: gate
    AWAITING_INPUT --> SUCCEEDED: approved
    RUNNING --> READY: retryable failure (attempt < max), not_before = backoff
    RUNNING --> READY: lease expired (recovery)
    RUNNING --> FAILED: non-retryable or attempts exhausted
    FAILED --> READY: manual retry (attempt reset)
    PENDING --> CANCELLED
    READY --> CANCELLED
```

## 4. PublishingSchedule

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> UPLOADING: upload_at reached
    UPLOADING --> SCHEDULED_ON_YOUTUBE: uploaded with publishAt
    SCHEDULED_ON_YOUTUBE --> PUBLISHED: publish time passed + verified
    UPLOADING --> FAILED
    FAILED --> PENDING: retry (if slot still in future)
    PENDING --> CANCELLED
    SCHEDULED_ON_YOUTUBE --> CANCELLED: unschedule (sets video private, clears publishAt)
```

## 5. YouTubeChannel connection

```mermaid
stateDiagram-v2
    [*] --> CONNECTED: OAuth success
    CONNECTED --> REAUTH_REQUIRED: invalid_grant / scope missing
    REAUTH_REQUIRED --> CONNECTED: reconnect
    CONNECTED --> DISCONNECTED: admin disconnect (token revoked)
    DISCONNECTED --> CONNECTED: reconnect
```
