# Video Generation Workflow

## 1. Pipelines per job type

| Job type | Steps (in order) |
|---|---|
| PRODUCTION (SHORT/STANDARD) | SCRIPT_GENERATION → [SCRIPT_REVIEW_GATE] → ARTWORK_GENERATION → [ARTWORK_REVIEW_GATE] → DRAWING_STAGE_GENERATION → VOICE_GENERATION → AUDIO_MIXING → ANIMATION_RENDERING → VIDEO_COMPOSITION → THUMBNAIL_GENERATION → QUALITY_VALIDATION |
| REGENERATION | Same list, starting at the chosen step. Steps before it are copied as SKIPPED, and their artefacts are carried over from the previous version |
| COMPILATION | COMPILATION_ASSEMBLY (collect source clips + chapter cards) → AUDIO_MIXING (continuous bed) → VIDEO_COMPOSITION → THUMBNAIL_GENERATION → QUALITY_VALIDATION |
| PUBLISH | YOUTUBE_UPLOAD → YOUTUBE_THUMBNAIL_UPLOAD → YOUTUBE_VERIFY |

`[...]` marks gates that are present only when their feature flag is on.

**Mapping to the prompt's state list:** PENDING corresponds to job QUEUED. SCRIPT_GENERATION through
QUALITY_VALIDATION are steps. PENDING_APPROVAL, APPROVED, PUBLISHING and PUBLISHED are `VideoProject.status` values
([ADR-007](../02-architecture/architecture-decisions.md#adr-007-separate-editorial-lifecycle-videoproject-from-production-runs-videojob)).

### Regeneration artefact carry-over
A new version `v+1` is created. For every SKIPPED upstream step, its DB rows are cloned to `v+1` and point to the
**same stored objects**; files are not copied. Deterministic keys for new outputs use `v+1`.

## 2. Drawing plan (artwork source of truth)

### 2.1 Schema (`drawing-plan.schema.json`, summary)
```json
{
  "canvas": {"width": 1000, "height": 1000},
  "style": "SIMPLE_CARTOON",
  "background": "#FFFDF7",
  "palette": [{"id": "body", "hex": "#9FA8DA"}, {"id": "ear", "hex": "#F8BBD0"}, {"id": "eye", "hex": "#212121"}],
  "stages": [
    {
      "key": "head",
      "title": "Draw a big circle for the head",
      "strokes": [
        {"id": "head-outline", "kind": "CIRCLE", "cx": 500, "cy": 380, "r": 170, "strokeWidth": 8, "stroke": "#263238", "fill": "body", "fillOrder": 1}
      ]
    },
    {
      "key": "ears",
      "title": "Add two floppy ears",
      "strokes": [
        {"id": "ear-left",  "kind": "PATH", "d": "M 345 320 C 200 250 170 470 330 470", "strokeWidth": 8, "stroke": "#263238", "fill": "ear", "fillOrder": 2},
        {"id": "ear-right", "kind": "PATH", "d": "M 655 320 C 800 250 830 470 670 470", "strokeWidth": 8, "stroke": "#263238", "fill": "ear", "fillOrder": 2}
      ]
    },
    {
      "key": "face",
      "title": "Give it happy eyes",
      "strokes": [
        {"id": "eyes", "kind": "PART", "part": "eyes.round.happy", "x": 500, "y": 360, "scale": 1.0}
      ]
    }
  ]
}
```
Allowed `kind` values: `PATH` (commands `M L C Q Z` only, absolute or relative, normalised to absolute), `CIRCLE`,
`ELLIPSE`, `RECT` (with optional `rx`), `POLYGON` (points), and `PART` (library reference).

### 2.2 Validation rules (`DrawingPlanValidator`)

| Rule | Limit | Severity |
|---|---|---|
| Schema-valid | — | error |
| Coordinates within canvas (±2 % tolerance) | 0..1000 | error |
| Stroke count | 5–120 (Short: ≤ 60) | error |
| Stage keys | Exactly the script's stage keys, in the same order (ADR-026). A mismatch triggers a re-prompt | error |
| Free `PATH` complexity | ≤ 6 segments per path; prefer primitives and parts | error (over 10) / warning (7–10) |
| Path grammar and command whitelist | `MLCQZ` | error |
| Fill references a palette id, and the shape is closed (Z, or a closed primitive) | — | error |
| Stroke length | ≥ 15 units (else merged or dropped) | warning |
| Palette contrast vs. background | ΔE ≥ 15 | warning |
| Duplicate stroke ids | none | error |
| Subject bounding box coverage | 35–85 % of canvas | warning (auto-rescale) |
| Unique part references exist | in library | error |

## 3. Timeline algorithm (`TimelineBuilder`)

Inputs:
- the plan;
- scenes, with `stage_key` mapping and scene type;
- the measured narration duration per scene (`N_s`);
- template pacing: `minStrokeMs`, `maxStrokeSpeedPx` (units/s at canvas scale), `fillMs`, `stageHoldMs`,
  `scenePaddingMs`;
- fps.

For each DRAWING scene `s` with stages `S` and strokes `K`:
1. `L = Σ length(k)`. Minimum drawing time `D_min = Σ max(minStrokeMs, length(k) / maxStrokeSpeedPx)`, plus holds.
2. Scene duration `T_s = max(N_s + scenePaddingMs, D_min)`, rounded up to whole frames.
3. Distribute `T_s` across stages by `weight`, and within a stage across strokes in proportion to `length(k)`, with a
   floor of `minStrokeMs`. Fix rounding at the last stroke so frame totals are exact.
4. Narration starts at the scene start offset plus `narrationLeadMs` (default 200 ms). If `D_min > N_s`, the
   remaining time is silence in the narration track and the music continues.

COLOURING scene: fills are ordered by `fillOrder`, each taking `fillMs` (wipe or fade), and the scene is stretched to
match `N_s`.
SHOWCASE scene: the final coloured artwork is held with a gentle zoom (1.0 → 1.05) and a sparkle overlay, for
`max(N_s, 2 s)`.
INTRO/OUTRO: come from the template (fixed durations).

**Programme timeline (ADR-028, architecture review):** the builder outputs one absolute timeline:
`[template intro] → script scenes → [template outro]`. Each transition of duration `t` is an **overlap**: the next
segment starts `t` earlier, and the programme is shorter by `t`. The audio mixer and the composer both read absolute
offsets from this single timeline. Tests assert that the mix duration equals the composed duration within 1 frame.

The output `Timeline` contains, per scene: `startFrame`, `endFrame`, and segments `{type, strokeId|fillId, f0, f1}`.
The audio mixer uses the same scene start times to place narration clips, which keeps audio and video in sync by
construction.

**Duration control:** if the total exceeds the template's `max_duration_sec`, the step fails with
`DURATION_EXCEEDED`, and the operator regenerates the script with a smaller word budget. Pacing is never silently
squeezed into unreadable speeds.

## 4. Template settings JSON

```json
{
  "encoding": {"videoCodec": "libx264", "profile": "high", "pixFmt": "yuv420p", "crf": 20, "preset": "medium",
               "audioCodec": "aac", "audioBitrate": "192k", "audioSampleRate": 48000, "gopSeconds": 2},
  "canvas": {"background": "PAPER_TEXTURE", "backgroundColor": "#FFFDF7", "drawingAreaPercent": 78,
             "marginTopPercent": 14},
  "pacing": {"minStrokeMs": 500, "maxStrokeSpeedPx": 500, "fillMs": 1500, "stageHoldMs": 1200,
             "scenePaddingMs": 400, "narrationLeadMs": 200},
  "cursor": {"enabled": true, "sprite": "pencil-yellow"},
  "highlightNewStrokes": {"enabled": true, "color": "#FF7043", "fadeMs": 600},
  "overlays": {"stepNumbers": true, "stepTitles": true, "font": "Baloo2-Bold", "fontSize": 64,
               "textColor": "#FFFFFF", "outlineColor": "#37474F", "position": "TOP"},
  "transitions": {"type": "fade", "durationMs": 500},
  "intro": {"type": "LOGO_STING", "durationMs": 4000, "jingleTrack": "library:jingle-intro"},
  "outro": {"type": "CARD", "durationMs": 8000, "text": "Great job, artist! See you next time!"},
  "watermark": {"enabled": true, "position": "BOTTOM_RIGHT", "widthPercent": 12, "opacity": 0.85},
  "music": {"mood": "PLAYFUL", "volume": 0.35, "duckingRatio": 8},
  "loudness": {"targetLufs": -14, "truePeak": -1.5, "lra": 11},
  "thumbnail": {"template": "BOLD_HEADLINE_LEFT", "variants": 2}
}
```
It is validated against `video-template.schema.json` on save.

## 5. Format-specific behaviour

| Aspect | SHORT (1080×1920) | STANDARD (1920×1080) | COMPILATION |
|---|---|---|---|
| Scenes | 3–6 (intro is merged into the first scene; 1.5 s logo sting) | 6–14, including colouring and showcase | Chapters = source projects |
| Drawing area | Top 70 %, with text overlays at the bottom third | Centre 78 % | from source clips |
| Narration density | ≤ 2.7 words/s, punchy | ≤ 2.3 words/s, explanatory | chapter cards only |
| Transitions | 300 ms fade | 500 ms fade | 800 ms fade + chapter card |
| Music | Upbeat, continuous | Playful, ducked | Continuous bed across chapters |
| Duration target | 20–60 s | 3–8 min | 10–30 min |

## 6. Rendering resource budget (estimates for a 4 vCPU worker)

| Step | Short (45 s) | Standard (6 min) |
|---|---|---|
| Frame rendering (Java2D) | ~1,350 frames at ~5 ms → 7 s | ~10,800 frames → 60 s |
| x264 medium encode (clips) | ~40 s | ~5 min |
| Composition re-encode | ~40 s | ~5 min |
| Audio mix (2-pass loudnorm) | ~5 s | ~30 s |
| QC analysis | ~15 s | ~2 min |
| **Total render** | **~2 min** | **~13 min** |

These estimates are validated by the benchmark test in Phase 9, and the actual numbers are recorded in
`implementation-decisions.md`.

Optimisation option (Phase 17): render clips at preset `veryfast` with CRF 18 as intermediates, and encode only the
final composition at `medium`. Alternatively, use the concat demuxer with stream copy where there is no transition.
