# Component Design

## 1. Component diagram

```mermaid
flowchart TB
    subgraph web["Web role"]
        C1[Controllers + Thymeleaf]
        SEC[Spring Security filter chain]
        PS[PublishingScheduler]
        AS[AnalyticsSyncScheduler]
        SR[StaleLeaseRecovery]
        OC[OrphanCleanupJob]
    end
    subgraph worker["Worker role"]
        JD[JobDispatcher]
        SE[StepExecutor pools<br/>LIGHT / HEAVY / IO]
        H1[ScriptStepHandler]
        H2[ArtworkStepHandler]
        H3[DrawingStageStepHandler]
        H4[NarrationStepHandler]
        H5[AudioMixStepHandler]
        H6[AnimationStepHandler]
        H7[CompositionStepHandler]
        H8[ThumbnailStepHandler]
        H9[QualityStepHandler]
        H10[Upload/Thumbnail/Verify handlers]
    end
    subgraph core["Shared services (both roles)"]
        API[Module API facades]
        AIR[AiProviderRegistry]
        STS[StorageService]
        FFC[FfmpegClient / FfprobeClient]
        GCS[GoogleCredentialStore]
        AUD[AuditApi]
        SET[AppSettings / FeatureFlags / SecretResolver]
    end
    DB[(Database)]
    S3[(Object storage)]
    SEC --> C1 --> API
    PS --> API
    AS --> API
    JD --> SE --> H1 & H2 & H3 & H4 & H5 & H6 & H7 & H8 & H9 & H10
    H1 & H2 & H4 --> AIR
    H3 & H6 & H7 & H8 & H9 & H5 --> FFC
    H10 --> GCS
    API --> DB
    H1 & H2 & H3 & H4 & H5 & H6 & H7 & H8 & H9 & H10 --> STS --> S3
    API --> AUD
```

## 2. Worker resource classes and default limits

| Resource class | Step types | Default permits per worker node (4 vCPU / 8 GB) | Notes |
|---|---|---|---|
| `LIGHT` | SCRIPT_GENERATION, ARTWORK_GENERATION, DRAWING_STAGE_GENERATION, VOICE_GENERATION, gates | 4 | I/O bound (HTTP) |
| `HEAVY` | AUDIO_MIXING, ANIMATION_RENDERING, VIDEO_COMPOSITION, THUMBNAIL_GENERATION, QUALITY_VALIDATION, COMPILATION_ASSEMBLY | 1 | FFmpeg `-threads` = vCPU − 1; JVM heap ≥ 2 GB |
| `IO` | YOUTUBE_UPLOAD, YOUTUBE_THUMBNAIL_UPLOAD, YOUTUBE_VERIFY | 1 | Bandwidth bound |

Configured via `kidsklub.worker.permits.light|heavy|io`. HEAVY claims also require `ResourceGuard.ok()`: free disk at
least 10 GB, heap used at most 85 %, and 1-minute load average at most 1.5 × vCPU.

## 3. Step contracts (inputs and outputs)

| Step | Inputs | Outputs | Idempotency key |
|---|---|---|---|
| SCRIPT_GENERATION | topic, format, template pacing, voice language | `ContentScript` vN, scenes, stages | `script:{projectId}:{version}` |
| ARTWORK_GENERATION | active script | `Artwork` vN (plan JSON, SVG outline + coloured, preview PNG) | `artwork:{projectId}:{version}` |
| DRAWING_STAGE_GENERATION | artwork plan | `DrawingPath` rows, stage SVGs | deterministic from artwork id |
| VOICE_GENERATION | scenes + voice profile | `AudioAsset(NARRATION)` per scene, with durations | `tts:{sceneId}:{sha256(text+voice)}` |
| AUDIO_MIXING | narration assets, timeline, music track | `AudioAsset(MIX)` | `mix:{projectId}:{version}` |
| ANIMATION_RENDERING | plan, timeline, template | `VideoAsset(SCENE_CLIP)` per scene | `clip:{sceneId}:{version}` |
| VIDEO_COMPOSITION | clips, mix, template intro/outro/watermark | `VideoAsset(FINAL)` | `final:{projectId}:{version}` |
| THUMBNAIL_GENERATION | plan, script thumbnail concept, template | `Thumbnail` variants | `thumb:{projectId}:{version}:{n}` |
| QUALITY_VALIDATION | final video, thumbnail, metadata | `VideoQualityReport` | report per job |
| YOUTUBE_UPLOAD | final video, metadata, schedule | `YouTubeVideo` (video id) | `PublishingHistory` row with upload session URI (resumable) |

If an output exists for the idempotency key with a matching checksum, the step returns `SKIPPED`.
