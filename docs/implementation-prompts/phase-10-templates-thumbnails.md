# Phase 10: Video Templates, Thumbnail Generation (and Compilations)

## 1. Phase objective
Make templates fully manageable: CRUD, schema-validated settings, category defaults, and branding assets. Generate
YouTube thumbnails from the vector artwork with templates and variants. Optionally (behind a flag) produce
compilation videos.

## 2. Scope
**In:**
- `VideoTemplateService` and UI (settings JSON editor with validation; intro, outro and watermark uploads; category
  template defaults);
- `video-template.schema.json`;
- the `thumbnail` module (composer, step, variant selection UI);
- placeholder brand assets (clearly marked);
- compilation pipeline (`feature.compilation`).

**Out:** QC (Phase 11).

## 3. Prerequisites
Phase 9.

## 4. Dependencies
Phase 9.

## 5. Detailed implementation tasks
1. `video-template.schema.json` covering `video-generation-workflow.md §4`. `VideoTemplateValidator` (schema plus
   rules: width and height match the format; crf 16–28; preset in the allowed list; durations positive).
2. Template UI:
   - list, create or clone, edit (a structured form for common fields plus an advanced JSON textarea, validated on
     save);
   - upload intro, outro (MP4 ≤ 50 MB, probed and normalised) and watermark (PNG with alpha ≤ 2 MB);
   - set the default per format;
   - category defaults matrix (category × format → template) persisted in `category_template`.
3. Template resolution order for a new project: explicit choice, then category default (walking up the parent chain),
   then the global default for the format.
4. Thumbnail composer (Java2D, 1280×720):
   - layouts `BOLD_HEADLINE_LEFT` and `CENTER_ARTWORK_BANNER`;
   - background: template gradient, or the raster hero if present;
   - the final coloured artwork via `AnimationRenderApi.renderFrame` at high resolution, with a soft drop shadow;
   - headline from `script.thumbnail_headline` (auto-fit 2 lines, Baloo 2 ExtraBold, white with a dark outline);
   - optional badge ("EASY!") and the logo;
   - JPEG encoding with a quality loop (0.92 → 0.6) until < 2 MB;
   - Short format: also produce a 1080×1920 poster variant (stored; upload is best-effort in Phase 13).
5. `ThumbnailStepHandler` (`THUMBNAIL_GENERATION`): N variants from the template; variant 1 is selected by default;
   idempotent.
6. Thumbnail UI: variant gallery on the project page; select a variant (audited); regenerate thumbnails only (a
   regeneration job from THUMBNAIL_GENERATION).
7. Placeholder brand assets in `resources/media/brand/` (logo PNG generated from a text render, and a jingle
   generated with FFmpeg), marked `PLACEHOLDER-BRAND`, replaceable via template uploads.
8. Compilations (flag `feature.compilation`):
   - "New compilation" UI: choose a category and approved STANDARD projects (2–10), then order them;
   - `CompilationAssemblyStepHandler` collects the source projects' approved-version scene clips and narration
     segments, and generates chapter title cards (Java2D);
   - AUDIO_MIXING in compilation mode (continuous music bed across chapters; source narration placed per chapter);
   - composition with chapter transitions;
   - the thumbnail is a collage of the first 4 artworks.

## 6. Classes/packages
- `video.{service.VideoTemplateService, service.VideoTemplateValidator, service.TemplateResolver, service.CompilationService, job.CompilationAssemblyStepHandler, web.VideoTemplateController, web.CompilationController}`
- `thumbnail.{api.ThumbnailApi, service.ThumbnailComposer, service.ThumbnailLayouts, job.ThumbnailStepHandler, web.ThumbnailController}`

## 7. Database changes
None expected (tables exist).

## 8. Integration changes
None new.

## 9. UI changes
Templates management, category defaults matrix, thumbnail gallery, compilation creation.

## 10. Unit testing requirements
Template schema validation; resolver order; headline auto-fit; JPEG size loop; compilation ordering and eligibility
(only APPROVED sources, approved version pinned).

## 11. Integration testing requirements
Thumbnail step: JPEG is 1280×720 and < 2 MB. Template upload normalisation (FFmpeg). Compilation E2E with two
fixture projects (FFmpeg-enabled).

## 12. Documentation updates
`phase-status.md`; `video-generation-workflow.md §4` (final schema); `ui-ux-design.md` (template screens);
`branding-and-domains.md` (asset status).

## 13. Acceptance criteria
- Templates editable and validated.
- Category defaults applied.
- Thumbnails generated and selectable.
- Compilation produces a valid video when the flag is on.

## 14. Completion checklist
- [ ] Template schema + validator
- [ ] Template UI + uploads
- [ ] Resolver
- [ ] Thumbnail composer + step + UI
- [ ] Placeholder brand assets
- [ ] Compilations (flag)
- [ ] Tests
- [ ] Docs

## 15. Known limitations
Placeholder brand assets. Compilation reuses source clips, so style consistency depends on the sources.

---

## Cursor prompt
```text
Implement PHASE 10 (Templates, thumbnails, compilations) of Kids Klub Studio.
Read: docs/05-design/video-generation-workflow.md (§1, §4, §5), docs/02-architecture/low-level-design.md §3.13–3.14,
docs/01-requirements/functional-requirements.md (FR-VID-02/03, FR-THM, FR-CAT-04), docs/08-product-roadmap/branding-and-domains.md §4,
docs/04-integrations/youtube-integration.md §8.4 (thumbnail constraints), and docs/implementation-prompts/phase-10-templates-thumbnails.md.
Inspect existing code first. Implement sections 5–14. Mark placeholder brand assets clearly.
Finish: ./mvnw verify results; screenshots/descriptions of thumbnails; update phase-status.md and docs.
```
