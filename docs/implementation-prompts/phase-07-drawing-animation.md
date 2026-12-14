# Phase 7: Drawing Stages, Timeline and SVG/Java2D Animation Engine

## 1. Phase objective
Build the reusable drawing-animation engine:
- stage projection (`DrawingPath`);
- arc-length measurement;
- a frame-exact timeline;
- a progressive stroke, fill and highlight frame renderer;
- scene clip encoding by streaming raw frames to FFmpeg;
- browser preview.

Also build the `media` module foundation (ProcessRunner, FFmpeg and FFprobe clients).

## 2. Scope
**In:**
- `media` module (ProcessRunner, FfmpegCommand builder, FfmpegClient with progress, FfprobeClient, MediaHealthIndicator);
- `DrawingStageStepHandler`;
- the `animation` module (TimelineBuilder, PathMeasure, FrameRenderer, LayerCache, ClipRenderer, cursor sprite);
- a **preliminary** `ANIMATION_RENDERING` step that uses estimated narration durations until Phase 8 provides real
  ones (clearly marked);
- the artwork-tab animation preview (CSS) and a rendered preview clip.

**Out:** audio, composition.

## 3. Prerequisites
Phase 6. FFmpeg installed locally.

## 4. Dependencies
Phase 6.

## 5. Detailed implementation tasks
1. `media` per LLD §3.6 and `ffmpeg-integration.md`:
   - `ProcessRunner` (no shell, environment scrubbing, stdout/stderr drains, timeout, destroy, stdin supplier);
   - `FfmpegCommand` typed builder (`rawVideoInput`, `input`, `videoEncoding`, `audioEncoding`, `filterComplex`,
     `map`, `output`, `threads`, `globalArgs`);
   - `FilterEscaper`;
   - `FfmpegClient.execute(cmd, timeout, progressListener, stdinWriter)` (parses `-progress pipe:1` `out_time_us`);
   - `FfprobeClient.probe(path) → MediaInfo`;
   - `MediaHealthIndicator`;
   - `FfmpegProperties`.
2. `DrawingStageStepHandler` (`DRAWING_STAGE_GENERATION`): build `DrawingPath` rows (order, primitive, normalised
   path data, colours, `length_px`, bbox); map plan stage keys to `drawing_stage` ids; export the stage SVGs
   (`drawing-stages/stage-0n.svg`). Idempotent: rows are replaced inside a transaction.
3. `ShapeFactory` (from Phase 6) gets transform support: canonical 1000×1000 → canvas drawing area (from the template
   `canvas.drawingAreaPercent` and margins; format-aware: Short uses the top 70 %).
4. `PathMeasure`: flatten (`FlatteningPathIterator`, flatness 0.5 px at output scale), cumulative segment lengths,
   `subPath(fraction)` returning a `Path2D` up to the fraction (interpolating within the last segment), and
   `pointAt(fraction)` for the cursor.
5. `TimelineBuilder`: the algorithm in `video-generation-workflow.md §3`, producing frame-exact segments **for the
   full programme** (template intro, scenes and outro, with transitions as overlaps, ADR-028). Input
   `SceneDurations` comes from an interface `NarrationDurationProvider`. The Phase 7 implementation is
   `EstimatedNarrationDurationProvider` (words ÷ 2.5 wps), marked `PLACEHOLDER(phase-08)` and replaced by measured
   durations in Phase 8.
6. `FrameRenderer`:
   - background (solid or paper texture from `resources/media/paper-*.png`, scaled once);
   - `LayerCache` for committed strokes and fills (a `BufferedImage` updated when a segment completes);
   - the current partial stroke (`BasicStroke` with round caps and joins, width scaled);
   - the highlight colour for strokes of the current stage, fading to normal over `highlightNewStrokes.fadeMs`;
   - fill effects: FADE (alpha ramp) and WIPE (clip rectangle sweeping in the stroke-drawing direction);
   - the cursor sprite (`resources/media/pencil-*.png`) at the stroke tip, rotated slightly;
   - output `TYPE_3BYTE_BGR` with antialiasing and `STROKE_PURE` rendering hints.
7. `ClipRenderer.renderScene(sceneTimeline, out)`:
   - starts FFmpeg with rawvideo stdin (template fps and resolution; x264 per template; `-an`);
   - a writer loop renders each frame into a reused byte buffer and writes it with a buffered stream;
   - checks cancellation every 30 frames and reports progress;
   - on completion, probes and validates frames and duration.
8. `AnimationStepHandler` (`ANIMATION_RENDERING`): one clip per scene (DRAWING, COLOURING, SHOWCASE), uploaded as
   `VideoAsset(SCENE_CLIP, asset_key=CLIP:scene-NN)`; skips clips that already exist; reports progress across
   scenes.
9. Previews:
   - `AnimationPreviewController` generates an SVG with per-path CSS animations (`stroke-dasharray`/`dashoffset`
     using path lengths; delays from the timeline). Served as an image or an isolated `<object>`, with CSP-safe
     inline styles inside the SVG only.
   - A "Render preview clip" action creates an ad-hoc job step, or a synchronous low-res render (540p, `veryfast`,
     ≤ 15 s) in the LIGHT pool. Choose one and document it; the preference is a job step, so HTTP is never blocked.
10. `debug-frames` option: write every Nth frame as PNG to scratch, for troubleshooting.

## 6. Classes/packages
- `media.*`
- `animation.{api.AnimationRenderApi (extended), service.Timeline*, service.PathMeasure, service.FrameRenderer, service.LayerCache, service.ClipRenderer, service.CursorSprite, service.NarrationDurationProvider, job.AnimationStepHandler, web.AnimationPreviewController}`
- `artwork.job.DrawingStageStepHandler`

## 7. Database changes
None expected.

## 8. Integration changes
FFmpeg (local binary): integration tests run when it is available.

## 9. UI changes
Artwork tab: stage gallery, "Play drawing" CSS preview, rendered preview clip player.

## 10. Unit testing requirements
- PathMeasure: circle r=100 has length 628.3 ± 0.5 %; `subPath(0.5)` endpoint is correct; straight line lengths.
- TimelineBuilder: frame totals exactly equal the scene durations; every stroke ≥ `minStrokeMs`; weight
  distribution; `D_min > N_s` leads to stretched scene and silence; total vs template max gives `DURATION_EXCEEDED`.
- FfmpegCommand argument lists (golden lists); FilterEscaper; progress parser.

## 11. Integration testing requirements
- `@EnabledIf("ffmpegAvailable")`: render a 2 s clip from a fixture plan, probe it, and assert resolution, fps,
  codec, duration ±1 frame and pix_fmt yuv420p.
- Golden-frame tests: render frames at fractions 0.25, 0.5 and 1.0, and compare them with stored PNGs (tolerance
  ≤ 1 % differing pixels, to absorb antialiasing variation across OSes).
- The ProcessRunner timeout kills the process.
- The animation step with a mock pipeline produces scene clips.

## 12. Documentation updates
`phase-status.md`; `ffmpeg-integration.md` (actual commands used); `video-generation-workflow.md` (any pacing
changes); `implementation-decisions.md` (render timings measured on the dev machine).

## 13. Acceptance criteria
- For the elephant fixture, scene clips show progressive stroke drawing in plan order, the highlight of new strokes,
  colouring wipes, and a showcase hold.
- Clips are valid H.264 MP4s at the template resolution.
- A 45 s Short's frames render in under 30 s on a dev laptop (excluding encode).

## 14. Completion checklist
- [ ] Media module
- [ ] Stage handler
- [ ] PathMeasure
- [ ] Timeline
- [ ] Frame renderer + cache + cursor
- [ ] Clip renderer
- [ ] Animation step
- [ ] Previews
- [ ] Tests
- [ ] Docs

## 15. Known limitations
Narration durations are estimated until Phase 8. Preview (CSS) and final (Java2D) can differ slightly in
antialiasing.

---

## Cursor prompt
```text
Implement PHASE 7 (Drawing stages, timeline and animation engine + media module) of Kids Klub Studio.
Read: docs/02-architecture/architecture-decisions.md (ADR-006), docs/04-integrations/ffmpeg-integration.md (entire),
docs/05-design/video-generation-workflow.md §3–§6, docs/02-architecture/low-level-design.md §3.6, §3.11,
docs/05-design/sequence-diagrams.md (#4, #5), docs/06-implementation/coding-standards.md §7,
and docs/implementation-prompts/phase-07-drawing-animation.md. Inspect existing code (artwork, storage, job) first.
Implement sections 5–14. Never use a shell for FFmpeg; argument lists only; stream raw BGR frames to stdin.
The estimated-duration provider must be clearly marked PLACEHOLDER(phase-08).
Finish: ./mvnw verify results (state whether FFmpeg tests ran), render-time measurements, update phase-status.md and docs.
```
