# Relationship Mapping (JPA)

Conventions: every `@ManyToOne` is `fetch = FetchType.LAZY, optional = <nullability>`, and every
`@OneToMany` is `mappedBy`, LAZY, and uses `Set` or ordered `List` with `@OrderBy`. Bidirectional associations are
declared only inside aggregates. Cross-aggregate references are unidirectional `@ManyToOne`, or a plain `Long` id when
they cross a module boundary (module isolation, [ADR-001](../02-architecture/architecture-decisions.md#adr-001-modular-monolith-single-maven-module-package-by-module)).

## Aggregates

| Aggregate root | Children (cascade ALL + orphanRemoval) | Module |
|---|---|---|
| `AppUser` | `AppUserRole` | security |
| `ArtCategory` | — (children categories are separate aggregates; parent is `@ManyToOne`) | catalog |
| `ArtTopic` | `TopicKeyword` | catalog |
| `VideoTemplate` | — | video |
| `VideoProject` | `CompilationItem` | video |
| `ContentScript` | `VideoScene` → `DrawingStage` | script |
| `Artwork` | `DrawingPath` | artwork |
| `VideoJob` | `VideoJobStep` | job |
| `VideoQualityReport` | `QualityCheckResult` | quality |
| `YouTubeChannel` | — (`OAuthCredential` is a separate aggregate, accessed only by `GoogleCredentialStore`) | publishing |
| `PublishingRule` | `PublishingRuleCategory` | calendar |
| `PublishingSchedule` | — | calendar |

## Association table

| Owner (FK side) | Association | Target | Type | Mapping style | Notes |
|---|---|---|---|---|---|
| ArtCategory | parent | ArtCategory | N:1 | `@ManyToOne` | Children loaded via a repository query, not a collection |
| ArtTopic | category | ArtCategory | N:1 | `@ManyToOne` | same module |
| TopicKeyword | topic | ArtTopic | N:1 | bidirectional | aggregate |
| CategoryTemplate | category, template | ArtCategory, VideoTemplate | N:1 | ids (`Long`) | cross-module (catalog ↔ video); owned by `video` |
| VideoProject | topicId, categoryId | ArtTopic, ArtCategory | N:1 | `Long` id | cross-module |
| VideoProject | template, voiceProfileId, channelId | VideoTemplate / VoiceProfile / YouTubeChannel | N:1 | template `@ManyToOne`; others `Long` | |
| ContentScript | projectId | VideoProject | N:1 | `Long` | script → video boundary |
| VideoScene | script | ContentScript | N:1 | bidirectional | aggregate |
| DrawingStage | scene | VideoScene | N:1 | bidirectional | aggregate |
| Artwork | projectId, scriptId | VideoProject, ContentScript | N:1 | `Long` | cross-module |
| DrawingPath | artwork | Artwork | N:1 | bidirectional | aggregate |
| DrawingPath | drawingStageId | DrawingStage | N:1 | `Long` | cross-module |
| AudioAsset | projectId, sceneId, voiceProfile, audioTrack | … | N:1 | voice/track `@ManyToOne`; others `Long` | audio module |
| VideoAsset | projectId, jobId, sceneId | … | N:1 | `Long` | |
| Thumbnail | projectId | VideoProject | N:1 | `Long` | |
| VideoJob | projectId | VideoProject | N:1 | `Long` | job module is project-agnostic |
| VideoJobStep | job | VideoJob | N:1 | bidirectional, `@OrderBy("stepOrder")` | aggregate |
| VideoQualityReport | projectId, jobId, videoAssetId | … | N:1 | `Long` | |
| QualityCheckResult | report | VideoQualityReport | N:1 | bidirectional | aggregate |
| ApprovalDecision | projectId, qualityReport | … | N:1 | report `@ManyToOne` | quality module |
| OAuthCredential | channel | YouTubeChannel | 1:1 | `@OneToOne(fetch=LAZY)` owning side | |
| YouTubeVideo | projectId, channel | … | N:1 | channel `@ManyToOne` | |
| PublishingSchedule | channelId, projectId, ruleId, jobId, youtubeVideoRefId | … | N:1 | rule `@ManyToOne`; others `Long` | calendar module |
| PublishingHistory | ids | … | N:1 | `Long` | append-only |
| VideoAnalyticsSnapshot | youtubeVideoRefId | YouTubeVideo | N:1 | `Long` | analytics module |
| `*` | storedObjectId | StoredObject | N:1 | `Long` + `StoredObjectRef` value object | storage module boundary |

Why `Long` ids across modules? Each module owns its entities. Another module's entity is never navigated
(`project.getTopic().getCategory()`); the code calls the owning module's API instead. This keeps transactions and
lazy-loading problems local, and makes extraction possible later.

## Many-to-many

There are no `@ManyToMany` mappings. Join tables are explicit entities (`AppUserRole`, `PublishingRuleCategory`,
`CategoryTemplate`, `CompilationItem`), because they carry attributes or ordering.
