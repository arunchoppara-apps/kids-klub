# Phase 6: Storage and Artwork Generation (Vector Drawing Plan) and Asset Management

## 1. Phase objective
Implement the storage abstraction (local + S3/Spaces) and the artwork module. The module generates, validates,
normalises and exports **structured vector drawing plans** (ADR-005), with previews, regeneration, optional SVG upload,
an optional raster hero image, and an optional artwork review gate.

## 2. Scope
**In:**
- `storage` module (local, S3, `stored_object`, signed local media URLs, scratch space);
- `artwork` module: plan schema, generator, part library, normaliser, validator, SVG exporter, preview rendering;
- `ArtworkStepHandler`;
- artwork review gate;
- SVG upload importer;
- `ImageGenerationProvider` (OpenAI + mock) and `RasterHeroImageService` behind a flag;
- artwork tab UI.

**Out:** `DrawingStageStepHandler` and animation (Phase 7). Preview rendering needs a minimal frame renderer, so this
phase implements `animation.api.AnimationRenderApi.renderFrame` with a **static final-state** renderer (Java2D), which
Phase 7 extends.

## 3. Prerequisites
Phase 5.

## 4. Dependencies
Phase 5 (job engine, AI module, script).

## 5. Detailed implementation tasks
1. `storage`: `StorageService` per LLD §3.5; `StorageKeys` factory (layout in `digitalocean-storage-integration.md §8`);
   `LocalFileSystemStorageService` (path containment guard); `S3CompatibleStorageService` (AWS SDK v2, checksum
   `WHEN_REQUIRED`, multipart over 64 MB, presigner); `LocalMediaController` (HMAC-signed, expiring tokens);
   `ScratchSpace`; `StorageHealthIndicator`. Provider selected by `kidsklub.storage.provider`.
2. `drawing-plan.schema.json` (strict, `additionalProperties:false`) and `DrawingPlan` records (see
   `video-generation-workflow.md §2`). `SvgPathParser`: tokenises `M L C Q Z` (absolute and relative) and rejects
   anything else.
3. `PartLibrary` with `artwork/parts/part-library.json`. Start with at least 12 parts: eyes (round happy, closed
   smile, big sparkle), mouths (smile, open smile), nose dot, cheek blush, leaf, wheel, cloud, star, heart. Parts are
   defined in a local 100×100 box and transformed by x, y and scale.
4. `PlanNormalizer`: relative→absolute conversion, coordinate rounding (1 decimal), bounding-box computation, and a
   uniform rescale and recentre so the subject covers about 70 % of the canvas.
5. `DrawingPlanValidator`: the rules table in `video-generation-workflow.md §2.2`, producing a `ValidationReport`
   (errors and warnings).
6. `DrawingPlanGenerator`:
   - prompt `ai/prompts/drawing-plan.v1.md`, containing the style guide (thick rounded strokes; big shapes first, then
     details, then the face; closed shapes for fills; palette of 4–8 kid-friendly colours; canonical 1000×1000), the
     script stages (key and instruction), the available part names, and **two few-shot example plans** (elephant,
     apple);
   - `TextGenerationProvider.generateStructured`;
   - expand parts, normalise, validate, and re-prompt with findings (≤ 2);
   - **ADR-026 rules:**
     - the shape-first grammar (prefer `CIRCLE`, `ELLIPSE`, `RECT`, `POLYGON` and `PART`; free `PATH` ≤ 6 segments);
     - stage keys must equal the script's stage keys exactly;
     - reuse the prompt and the part library proven in the Phase 1B spike (`spike/artwork/`), and the seed gallery
       as few-shot examples.
6b. `ArtworkCandidateService`:
   - generate N candidates (`kidsklub.artwork.candidates`, default 3) and validate each;
   - render the previews;
   - rank them with `ArtworkCritic`, an optional vision-model score from 1 to 5 with reasons (flag
     `feature.artwork-critic`, mock in tests). The score is **advisory**: it orders the candidates in the gate UI and
     never auto-approves;
   - persist every valid candidate as an `Artwork` revision, with the top-ranked one active.
7. `SvgExporter`: OUTLINE (strokes only), COLOURED (fills under strokes), STAGE(n) (cumulative, with new strokes in
   the highlight colour). Whitelisted elements and attributes only, and XML-escaped attribute values.
8. Minimal `animation.api.AnimationRenderApi.renderFrame(plan, FrameState.FINAL, width, height)`: a Java2D render of
   the final state (shapes → `Shape`, fills, strokes with round caps and joins). **This is a real implementation of
   the static frame, not a placeholder**; Phase 7 adds the progressive states.
9. Preview checks: non-background pixel ratio ≥ 3 %; bounding-box coverage 35–85 %.
10. `ArtworkStepHandler` (`ARTWORK_GENERATION`): idempotent by (project, version). It stores the plan JSON and
    validation report; outline and coloured SVGs; and the preview PNG (1000×1000), under deterministic keys. It saves
    `Artwork` (active, superseding the previous one) and sets `stroke_count`.
11. `ArtworkReviewGateHandler` (flag `feature.gate.artwork-review`, **default true**, ADR-018 as amended). The
    gate page shows the candidates side by side with their critic scores and validation warnings. The actions are
    pick, regenerate (new candidates) and upload SVG.
12. `SvgUploadImporter`:
    - max 1 MB;
    - a secure XML parser (disallow DOCTYPE, external entities, XInclude);
    - accepted elements `svg, g, path, circle, ellipse, rect, polygon, polyline`, with their transforms flattened;
    - converts to a plan (one stage per top-level `<g>` with `id`, or a single stage);
    - rejects anything else with clear errors.
13. `ImageGenerationProvider` port + `OpenAiImageProvider` + `MockImageProvider`; `RasterHeroImageService` (flag
    `feature.raster-hero-image`; prompt per `image-generation-integration.md`; non-blocking: a failure is recorded as
    an advisory finding).
14. Artwork tab UI:
    - preview (`<img>` with SVG served via `/artwork/{id}/svg/{variant}`, `Content-Type: image/svg+xml`,
      `Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'`);
    - validation findings;
    - version history;
    - regenerate (new revision for the same version, or a new version via regeneration job);
    - upload SVG;
    - gate approve.
15. **Quality evaluation set:** a test resource with 20 topics across categories. A non-CI tool
    (`ArtworkEvalRunner`, run manually with real OpenAI) generates plans and writes an HTML contact sheet to `target/`
    for human review. Record the observed quality and any prompt changes in `implementation-decisions.md`.

## 6. Classes/packages
- `storage.*`
- `artwork.{api.ArtworkApi, domain.plan.*, service.DrawingPlanGenerator, service.DrawingPlanValidator, service.PlanNormalizer, service.PartLibrary, service.SvgPathParser, service.SvgExporter, service.SvgUploadImporter, service.RasterHeroImageService, job.ArtworkStepHandler, job.ArtworkReviewGateHandler, web.ArtworkController}`
- `ai.integration.openai.OpenAiImageProvider`, `ai.integration.mock.MockImageProvider`
- `animation.{api.AnimationRenderApi, service.ShapeFactory, service.StaticFrameRenderer}`

## 7. Database changes
None expected.

## 8. Integration changes
- DigitalOcean Spaces: contract-tested with MinIO (Testcontainers). Live test optional.
- OpenAI Images: WireMock contract tests. Live test optional.

## 9. UI changes
Artwork tab, SVG upload form, hero image display (if enabled).

## 10. Unit testing requirements
Path parser (valid and invalid commands); normaliser maths; every validator rule, with fixtures
`drawing-plan-invalid-*.json`; part expansion; SVG exporter output (no `script`, no `href`, escaped attributes);
storage key validation; local path traversal attempts.

## 11. Integration testing requirements
- MinIO S3 contract (put, get, presign, multipart, idempotent put).
- Artwork step with mock provider: produces objects and DB rows; a re-run is SKIPPED.
- SVG upload XXE and billion-laughs payloads are rejected.
- WireMock image provider (success, policy rejection, 500).

## 12. Documentation updates
`phase-status.md` (plus the integration table: Spaces contract, OpenAI image contract); ADR-005 "limitations
observed" addendum; `digitalocean-storage-integration.md` implementation notes; `implementation-decisions.md`
(evaluation results).

## 13. Acceptance criteria
- With the mock provider, an elephant plan is generated, validated, exported and previewed in the UI.
- With real OpenAI on dev, at least 14 of 20 evaluation topics produce valid plans that a human judges recognisable.
  If not, record the gaps and iteration plan, and adjust the part library and prompt.
- Regeneration keeps the history.

## 14. Completion checklist
- [ ] Storage (local + S3)
- [ ] Plan schema + parser
- [ ] Parts
- [ ] Normaliser
- [ ] Validator
- [ ] Generator
- [ ] Exporter
- [ ] Static renderer
- [ ] Step + gate
- [ ] Upload
- [ ] Hero (flag)
- [ ] UI
- [ ] Eval set
- [ ] Tests
- [ ] Docs

## 15. Known limitations
The visual quality of AI plans is bounded (ADR-005). There is no semantic correctness check (human review). Hero
images may not match the drawing pose.

---

## Cursor prompt
```text
Implement PHASE 6 (Storage + vector artwork generation) of Kids Klub Studio.
Read: docs/02-architecture/architecture-decisions.md (ADR-005, 006, 010), docs/05-design/video-generation-workflow.md §2,
docs/02-architecture/low-level-design.md §3.5, §3.10, §3.11, docs/04-integrations/digitalocean-storage-integration.md,
docs/04-integrations/image-generation-integration.md, docs/05-design/sequence-diagrams.md (#3), docs/01-requirements/risks-and-open-questions.md (R1, R2),
and docs/implementation-prompts/phase-06-artwork.md. Inspect existing code first (job engine, ai, script modules).
Implement sections 5–14. The drawing plan is the source of truth; never claim raster images match vector drawings.
Sanitise all SVG output and harden SVG input parsing. No real API calls in normal tests (mock + WireMock + MinIO).
Finish: ./mvnw verify results; demo artwork tab with mock; (optional) run ArtworkEvalRunner with real OpenAI and report
quality; update phase-status.md and docs (including ADR-005 observations).
```
