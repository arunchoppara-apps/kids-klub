# Class Diagrams

## 1. AI provider abstraction

```mermaid
classDiagram
    class TextGenerationProvider {
      <<interface>>
      +generateStructured(StructuredRequest~T~) StructuredResult~T~
      +type() ProviderType
    }
    class ImageGenerationProvider {
      <<interface>>
      +generate(ImageRequest) ImageResult
    }
    class SpeechSynthesisProvider {
      <<interface>>
      +synthesize(SpeechRequest) SpeechResult
    }
    class AiProviderRegistry {
      +text() TextGenerationProvider
      +image() ImageGenerationProvider
      +speech() SpeechSynthesisProvider
    }
    class OpenAiTextProvider
    class OpenAiImageProvider
    class OpenAiSpeechProvider
    class MockTextProvider
    class MockImageProvider
    class MockSpeechProvider
    class SpendGuard { +check(model) }
    class AiResultCache { +find(key, type) Optional }
    class AiUsageRecorder { +record(UsageEntry) Long }
    TextGenerationProvider <|.. OpenAiTextProvider
    TextGenerationProvider <|.. MockTextProvider
    ImageGenerationProvider <|.. OpenAiImageProvider
    ImageGenerationProvider <|.. MockImageProvider
    SpeechSynthesisProvider <|.. OpenAiSpeechProvider
    SpeechSynthesisProvider <|.. MockSpeechProvider
    AiProviderRegistry --> TextGenerationProvider
    AiProviderRegistry --> ImageGenerationProvider
    AiProviderRegistry --> SpeechSynthesisProvider
    OpenAiTextProvider --> SpendGuard
    OpenAiTextProvider --> AiResultCache
    OpenAiTextProvider --> AiUsageRecorder
```

## 2. Artwork and animation

```mermaid
classDiagram
    class DrawingPlan {
      +Canvas canvas
      +List~PaletteColor~ palette
      +List~PlanStage~ stages
    }
    class PlanStage { +String key; +String title; +List~PlanStroke~ strokes }
    class PlanStroke { +String id; +StrokeKind kind; +geometry; +double strokeWidth; +String fill; +Integer fillOrder }
    class DrawingPlanGenerator { +generate(script, style) DrawingPlan }
    class DrawingPlanValidator { +validate(plan, script) ValidationReport }
    class PlanNormalizer { +normalize(plan) DrawingPlan }
    class PartLibrary { +expand(plan) DrawingPlan }
    class SvgExporter { +export(plan, variant) String }
    class TimelineBuilder { +build(plan, scenes, durations, pacing, fps) Timeline }
    class Timeline { +List~SceneTimeline~ scenes; +totalFrames() }
    class ShapeFactory { +toShape(stroke, transform) Shape }
    class PathMeasure { +length() double; +subPath(fraction) Shape }
    class FrameRenderer { +render(frameIndex) byte[] }
    class LayerCache
    class ClipRenderer { +renderScene(scene, out) Path }
    DrawingPlan *-- PlanStage
    PlanStage *-- PlanStroke
    DrawingPlanGenerator --> DrawingPlanValidator
    DrawingPlanGenerator --> PlanNormalizer
    DrawingPlanGenerator --> PartLibrary
    TimelineBuilder --> PathMeasure
    ClipRenderer --> FrameRenderer
    FrameRenderer --> ShapeFactory
    FrameRenderer --> PathMeasure
    FrameRenderer --> LayerCache
    ClipRenderer --> FfmpegClient
```

## 3. Quality checks (strategy pattern)

```mermaid
classDiagram
    class QualityCheck {
      <<interface>>
      +code() String
      +severity() Severity
      +appliesTo(QualityContext) boolean
      +run(QualityContext) CheckOutcome
    }
    class QualityContext { +MediaInfo media; +FilterAnalysis analysis; +Timeline timeline; +ScriptView script; +ThumbnailView thumb; +TemplateView template }
    class QualityService { +run(projectId, version) QualityReportView }
    QualityCheck <|.. ResolutionCheck
    QualityCheck <|.. DurationCheck
    QualityCheck <|.. AudioPresenceCheck
    QualityCheck <|.. LoudnessCheck
    QualityCheck <|.. BlankFrameCheck
    QualityCheck <|.. FrozenFrameCheck
    QualityCheck <|.. NarrationSilenceCheck
    QualityCheck <|.. SceneSequenceCheck
    QualityCheck <|.. MetadataCheck
    QualityCheck <|.. ThumbnailCheck
    QualityCheck <|.. MadeForKidsFlagCheck
    QualityService --> "many" QualityCheck
```

| Check | Severity | Rule |
|---|---|---|
| RESOLUTION | MANDATORY | width/height = template |
| CODEC | MANDATORY | h264 High, yuv420p, aac, 48 kHz, faststart |
| FRAME_RATE | MANDATORY | = template fps (±0.01) |
| DURATION | MANDATORY | within the template min/max; ±0.5 s of the timeline |
| AUDIO_PRESENCE | MANDATORY | audio stream exists, and is not silent overall |
| LOUDNESS | ADVISORY | integrated loudness target ±1.5 LU; true peak ≤ −1.0 dBTP |
| BLANK_FRAMES | MANDATORY | no black segment > `qc.blank-frame.max-seconds` outside the intro fade |
| FROZEN_FRAMES | ADVISORY | no freeze > `qc.freeze.max-seconds` outside planned holds |
| NARRATION_SILENCE | MANDATORY | no silence > 2.5 s inside narration windows |
| SCENE_SEQUENCE | MANDATORY | clip count = scenes; order matches; each clip duration ≈ timeline |
| METADATA | MANDATORY | title/description/tags present and within limits; disclosure + attribution lines present |
| THUMBNAIL | MANDATORY (STANDARD) / ADVISORY (SHORT) | 1280×720 JPEG < 2 MB, selected variant exists |
| MADE_FOR_KIDS_FLAG | MANDATORY | explicit boolean resolved from the template and channel |

## 4. Publishing

```mermaid
classDiagram
    class PublishingApi {
      <<interface>>
      +publishNow(projectId)
      +publishScheduled(scheduleId)
    }
    class GoogleCredentialStore { +credentialFor(channelId) Credential; +save(...); +revoke(channelId) }
    class YouTubeClientFactory { +youTube(channelId) YouTube; +analytics(channelId) YouTubeAnalytics }
    class YouTubeUploadService { +upload(channelId, file, Video, sink) UploadOutcome }
    class YouTubeMetadataMapper { +map(PublishRequest) Video }
    class QuotaLedger { +reserve(op); +remaining() }
    class AesGcmEncryptor { +encrypt(String) EncryptedValue; +decrypt(EncryptedValue) String }
    PublishingApi <|.. PublishingService
    PublishingService --> JobApi
    UploadStepHandler --> YouTubeUploadService
    YouTubeUploadService --> YouTubeClientFactory
    YouTubeUploadService --> QuotaLedger
    YouTubeClientFactory --> GoogleCredentialStore
    GoogleCredentialStore --> AesGcmEncryptor
```
