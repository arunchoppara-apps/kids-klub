# Module Dependencies

## 1. Rules

1. A module may depend on another module **only through its `api` subpackage** (facades, DTO records, events, enums
   that are part of the contract).
2. `shared` may be used by all modules, and depends on no module.
3. `job` does **not** depend on producing modules. Producing modules implement `job.api.JobStepHandler`, which is
   dependency inversion.
4. No cycles between modules. ArchUnit `slices().matching("com.kidsklub.(*)..").should().beFreeOfCycles()` runs over
   the `api` dependency graph.
5. Repositories and entities are module-private. Another module never receives an entity.
6. Asynchronous coupling uses Spring application events (`@TransactionalEventListener(AFTER_COMMIT)`) for
   notifications only, such as "project approved" leading to the calendar auto-fill.

## 2. Dependency diagram

```mermaid
flowchart TD
    shared((shared))
    security --> shared
    audit --> shared
    settings --> shared
    storage --> settings
    media --> settings
    ai --> settings
    ai --> audit
    catalog --> ai
    catalog --> audit
    script --> catalog
    script --> ai
    artwork --> script
    artwork --> ai
    artwork --> storage
    animation --> artwork
    animation --> media
    animation --> storage
    audio --> script
    audio --> ai
    audio --> media
    audio --> storage
    video --> catalog
    video --> script
    video --> artwork
    video --> animation
    video --> audio
    video --> media
    video --> storage
    video --> job
    thumbnail --> video
    thumbnail --> artwork
    thumbnail --> storage
    quality --> video
    quality --> media
    quality --> thumbnail
    publishing --> video
    publishing --> thumbnail
    publishing --> quality
    publishing --> storage
    publishing --> job
    calendar --> publishing
    calendar --> video
    analytics --> publishing
    dashboard --> catalog
    dashboard --> video
    dashboard --> job
    dashboard --> publishing
    dashboard --> ai
    dashboard --> audit
    job --> settings
    job --> audit
```

Note: the arrows show *compile-time dependency on the target's `api` package*. `shared` edges are omitted for
clarity. Every module depends on `shared`.

## 3. Module public APIs (contract summary)

| Module | Public API (facades) | Events published |
|---|---|---|
| `catalog` | `CategoryQueryApi`, `TopicQueryApi`, `TopicLifecycleApi` | `TopicCreatedEvent` |
| `script` | `ScriptApi` (generate, getActive, newVersion) | `ScriptGeneratedEvent` |
| `ai` | `TextGenerationProvider`, `ImageGenerationProvider`, `SpeechSynthesisProvider`, `AiUsageApi`, `PromptTemplateApi`, `SpendGuard` | — |
| `artwork` | `ArtworkApi` (generate plan, get plan, export SVG, preview) | `ArtworkGeneratedEvent` |
| `animation` | `AnimationRenderApi` (timeline, renderClip, renderFrame) | — |
| `audio` | `NarrationApi`, `AudioMixApi`, `AudioLibraryApi`, `VoiceProfileApi` | — |
| `video` | `VideoProjectApi`, `VideoTemplateApi`, `VideoAssetApi` | `ProjectStatusChangedEvent` |
| `thumbnail` | `ThumbnailApi` | — |
| `quality` | `QualityApi` (run checks, latest report, isPublishable) | `QualityReportCompletedEvent` |
| `job` | `JobApi` (create, retry, cancel, status), `JobStepHandler` SPI, `JobStepContext` | `JobCompletedEvent`, `JobFailedEvent` |
| `publishing` | `ChannelApi`, `PublishingApi` | `VideoPublishedEvent` |
| `calendar` | `CalendarApi` | — |
| `analytics` | `AnalyticsQueryApi` | — |
| `storage` | `StorageService`, `StoredObjectApi` | — |
| `media` | `FfmpegClient`, `FfprobeClient`, `ProcessRunner` | — |
| `settings` | `AppSettings`, `FeatureFlags`, `SecretResolver` | `SettingsChangedEvent` |
| `audit` | `AuditApi` | — |

## 4. Extraction readiness

| Candidate service | Extraction seam | Effort |
|---|---|---|
| Render worker | Already separate process (roles); move `job` claim to broker | Low |
| AI gateway | `ai.api` ports → HTTP client | Low |
| Publishing service | `publishing.api` + events → broker | Medium |
| Analytics | Read-only; own DB replica | Low |
