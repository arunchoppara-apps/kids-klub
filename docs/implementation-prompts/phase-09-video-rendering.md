# Phase 9: FFmpeg Video Generation Engine (Composition)

## 1. Phase objective
Compose the final MP4 (intro, scene clips with transitions, text overlays, watermark, outro, and the mixed audio)
with configurable encoding. Verify it with FFprobe, show a preview in the UI, and support regeneration from any step.
This completes the end-to-end production pipeline (up to QC).

## 2. Scope
**In:**
- `VideoComposer`, `CompositionStepHandler`;
- a basic `IntroOutroRenderer` (Java2D logo sting and text card; template-driven; cached per template version);
- step text overlays;
- clip normalisation;
- final probe verification;
- the video tab with preview (signed URL);
- the regeneration flow (`regenerateFrom`), including artefact carry-over;
- the render benchmark;
- worker health card on the dashboard.

**Out:** advanced templates and thumbnails (Phase 10), QC (Phase 11).

## 3. Prerequisites
Phase 8.

## 4. Dependencies
Phases 7 and 8.

## 5. Detailed implementation tasks
1. `RenderPlan` assembly: template settings, timeline, scene clip assets, mix asset, intro and outro assets, overlays
   (step number and title per DRAWING scene from `drawing_stage`/scene titles).
2. `IntroOutroRenderer`:
   - intro LOGO_STING: the brand name in Baloo 2, scaled in with an ease-out, plus a scribble underline animated via
     PathMeasure, on the template background;
   - outro CARD: the final artwork thumbnail (renderFrame) plus the outro text and logo;
   - silent clips with the same fps, resolution and pixel format;
   - cached under `library/templates/{id}/v{templateVersion}/intro.mp4`;
   - an uploaded intro or outro (template objects) takes precedence after being normalised.
3. `ClipNormalizer`: ensures every input has the same resolution, fps, SAR=1 and yuv420p; normally a no-op for our own
   clips.
4. `VideoComposer.compose(plan) → FfmpegCommand`:
   - an `xfade` chain with offsets computed from probed durations;
   - `drawtext` overlays using `textfile=` temp files and the bundled font path (resolved to an absolute path in
     scratch: the fonts are copied out of the JAR once);
   - the watermark `overlay` (scaled by `widthPercent`; opacity via `colorchannelmixer=aa`);
   - audio mapping from `mix.wav`. **Decided by ADR-028:** the timeline is the full programme (intro, scenes, outro,
     with transitions as overlaps). `mix.wav` already spans the whole programme, so it's mapped with no offset.
     `xfade` offsets come from the same timeline, and a test asserts the mix and video durations match within 1
     frame;
   - encoding from the template: libx264, profile, `pix_fmt`, crf, preset, `-g` (fps × gopSeconds), aac bitrate and
     sample rate, `-movflags +faststart`, `-shortest`.
5. `CompositionStepHandler` (`VIDEO_COMPOSITION`, HEAVY): downloads the inputs to scratch; runs FFmpeg with progress
   reporting into the step; probes the output; asserts width, height, codec, fps and duration ≈ the expected total
   (±0.5 s); uploads `final.mp4`; saves `VideoAsset(FINAL)` with `media_info_json`.
6. Pipeline: until Phase 10/11 the last steps are THUMBNAIL (stub not allowed) and QC. Configure the development
   pipeline to end at `VIDEO_COMPOSITION`, then set the project to `PENDING_APPROVAL`. **PLACEHOLDER(phase-11)**
   behaviour must be explicit and labelled in the UI as "QC not yet implemented".
7. `VideoProductionService.regenerateFrom(projectId, stepType)`. This is rejected while the project is SCHEDULED or
   PUBLISHING (the concurrency rule in `state-machines.md`):
   - create a REGENERATION job for version v+1;
   - clone the upstream artefact rows to v+1, pointing at the same stored objects;
   - steps before `stepType` are SKIPPED;
   - UI: a "Regenerate from…" modal on the project page.
8. Video tab: an HTML5 player with a presigned or signed URL, media info, download link (ADMIN/CONTENT_MANAGER), and
   the version selector.
9. Benchmark: a tagged test (`@Tag("benchmark")`) rendering the fixture Short and Standard projects end to end with
   mocks, logging per-step durations. Record the results in `implementation-decisions.md` and compare them with the
   estimates in `video-generation-workflow.md §6`.
10. Dashboard worker card: queue depth per resource class, running steps, last 24 h failures, and free disk on each
    worker. The data comes from the `worker_node` table (ADR-029, created in V6), which `WorkerNodeHeartbeat`
    upserts every 30 s. A node whose heartbeat is older than 2 minutes is shown as DOWN.

## 6. Classes/packages
`video.{service.RenderPlanAssembler, service.VideoComposer, service.ClipNormalizer, service.IntroOutroRenderer, job.CompositionStepHandler, web.ProjectController (video tab, regenerate)}`; `dashboard` worker card.

## 7. Database changes
None (`worker_node` already exists in V6).

## 8. Integration changes
FFmpeg composition.

## 9. UI changes
Video tab, regenerate modal, dashboard worker card, project stepper.

## 10. Unit testing requirements
xfade offset computation; audio offset alignment; drawtext textfile escaping (quotes, colons, emojis in titles);
template encoding mapping; regeneration cloning rules.

## 11. Integration testing requirements
- FFmpeg-enabled E2E with mocks: topic → final.mp4 → probe matches the template (both formats).
- Overlays render (sample a frame at a known time; assert non-background pixels in the overlay region).
- Regeneration from AUDIO_MIXING reuses artwork and clips (no artwork provider calls) and produces v+1.

## 12. Documentation updates
`phase-status.md`; `ffmpeg-integration.md §7.4` (actual graph); `video-generation-workflow.md` (alignment);
`implementation-decisions.md` (benchmarks).

## 13. Acceptance criteria
- **Milestone M2:** a complete Short and Standard video is produced locally from a topic with mock providers,
  playable in the UI, with intro, progressive drawing, colouring, overlays, watermark, outro, narration and music.
- The probe matches the template settings.

## 14. Completion checklist
- [ ] RenderPlan
- [ ] Intro/outro
- [ ] Normaliser
- [ ] Composer
- [ ] Step
- [ ] Dev pipeline end (placeholder labelled)
- [ ] Regeneration
- [ ] Video tab
- [ ] Benchmark
- [ ] Worker card
- [ ] Tests
- [ ] Docs

## 15. Known limitations
No QC yet (placeholder transition to PENDING_APPROVAL). No thumbnails. Basic intro and outro visuals until branding
assets arrive.

---

## Cursor prompt
```text
Implement PHASE 9 (FFmpeg video composition engine) of Kids Klub Studio.
Read: docs/04-integrations/ffmpeg-integration.md (§6–§11), docs/05-design/video-generation-workflow.md (entire),
docs/02-architecture/low-level-design.md §3.13, docs/05-design/sequence-diagrams.md (#7, #15), docs/01-requirements/functional-requirements.md (FR-VID),
docs/02-architecture/architecture-decisions.md (ADR-004, 007, 010), and docs/implementation-prompts/phase-09-video-rendering.md.
Inspect existing code (animation, audio, media, storage, job) first.
Implement sections 5–14. Encoding settings come only from templates/config. Text overlays via textfile (no inline
untrusted text in filter graphs). Clearly label the temporary "QC not implemented" behaviour.
Finish: ./mvnw verify results, benchmark numbers, demo description (M2), update phase-status.md and docs.
```
