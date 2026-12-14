# Phase 1B: Artwork Feasibility Spike (Go/No-Go)

> Added by the architecture review (2026-12-07). This spike tests the project's highest risk (R1): can an LLM
> reliably produce recognisable, original, tutorial-friendly vector drawings from only a topic? It runs **before**
> the bulk of the build, so that a negative result changes the plan cheaply (ADR-026).

## 1. Phase objective
Measure the quality of LLM-generated drawing plans with the shape-first grammar and a starter part library, using
real models on a 20-topic evaluation set. Produce a go/no-go decision and the reusable assets (prompt, schema, parts,
seed gallery) for Phase 6.

## 2. Scope
**In:**
- a throwaway harness under `spike/artwork/` (a standalone Java 21 class run via a Maven profile `-Pspike`, or a
  JUnit test tagged `spike` and excluded from CI);
- a draft `drawing-plan.schema.json`;
- a draft prompt;
- a starter part library (12+ parts);
- an SVG export (simple string builder with escaped attributes);
- an HTML contact sheet;
- a scoring sheet;
- an optional vision-critique trial.

**Out:** production code, database, UI, job engine. Nothing in `spike/` is imported by `src/main`.

## 3. Prerequisites
Phase 1 (the Maven project exists). An `OPENAI_API_KEY` (dev project with a low budget limit, about $5) in the
environment.

## 4. Dependencies
Phase 1.

## 5. Detailed implementation tasks
1. Evaluation set `spike/artwork/topics.csv` with 20 topics across categories and difficulty:
   - 6 animals (elephant, cat, owl, fish, turtle, bunny);
   - 3 fruit or food (apple, strawberry, ice-cream cone);
   - 3 vehicles (car, rocket, sailboat);
   - 3 nature (flower, tree, sun with clouds);
   - 3 objects (house, cupcake, umbrella);
   - 2 hard (unicorn, dinosaur).
2. Draft schema per `video-generation-workflow.md §2.1`, with the shape-first rules (ADR-026): prefer primitives
   and `PART`s, free `PATH` ≤ 6 segments, canvas 1000×1000, 3–8 stages, 5–60 strokes.
3. Starter part library (`spike/artwork/parts.json`): eyes ×3, mouths ×2, nose, cheek, ear (round, pointy), tail
   (curl), leaf, petal, wheel, star, cloud. Each part is in a 100×100 local box.
4. Prompt (`spike/artwork/prompt.md`): the style guide, the part list, two hand-written few-shot plans, and the
   instruction to generate stage keys from a provided stage list (simulating the script).
5. Harness: for each topic, generate **3 candidates** with Structured Outputs (`strict` json_schema).
   - Validate them (schema, bounds, path grammar, stage keys) and record the failures.
   - Export the SVGs: outline, coloured and cumulative stages.
   - Write `target/spike/contact-sheet.html`, showing for each topic its 3 candidates with stage strips, and record
     token usage and cost.
6. Optional vision critique: send the coloured PNG (rasterised with Java2D or JSVG) to a vision-capable model with a
   rubric (recognisable? kid-friendly? proportions?), score 1–5, and compare with the human scores. Record whether
   the critic correlates well enough to rank candidates.
7. Human scoring (`spike/artwork/scores.csv`): for each topic, pick the best candidate and score it 1–5 for
   recognisability and tutorial suitability, using 2 reviewers if possible.
8. Iterate the prompt and parts **at most 2 rounds**, and record each round's metrics.
9. Write `docs/06-implementation/artwork-spike-report.md`:
   - metrics (validity rate, recognisable rate of the best-of-3, cost per topic, latency);
   - typical failure modes, with examples;
   - prompt and part changes;
   - critic correlation;
   - **the go/no-go decision**.

### 5.1 Implementation status (updated 2026-12-10)

| # | Task | Status |
|---|---|---|
| 1 | Evaluation set `topics.csv` (20 topics) | ✅ Done |
| 2 | Draft `drawing-plan.schema.json` | ✅ Done |
| 3 | Starter `parts.json` (15 parts) | ✅ Done |
| 4 | `prompt.md` + few-shots | ✅ Done |
| 5 | Harness (validate, SVG export, contact sheet, OpenAI client) | ✅ Done (mock 60/60 valid; live run manual) |
| 6 | Optional vision critique | ⬜ Deferred (not in harness v1) |
| 7 | Human scoring `scores.csv` | ⬜ Pending (after live run) |
| 8 | Prompt/parts iterations (≤ 2 rounds) | ⬜ Pending (after live run) |
| 9 | `artwork-spike-report.md` + go/no-go | 🟨 Report done; **GO/NO-GO pending** live metrics + human scores |

## 6. Classes/packages
`spike/artwork/` only (for example `ArtworkSpike.java`, `PlanValidatorLite.java`, `SvgWriter.java`). This is
throwaway code. Phase 6 re-implements it properly, reusing **only** the assets (prompt, schema, parts, examples).

## 7. Database changes
None.

## 8. Integration changes
Real OpenAI calls, manual only and never in CI. Record the date and model in the report.

## 9. UI changes
None (an HTML contact sheet in `target/`).

## 10. Unit testing requirements
Minimal: the path-grammar validator and the SVG attribute escaping (the spike still must not emit unsafe SVG).

**Status (2026-12-10):** ✅ `PathGrammarTest`, `SvgWriterTest`, `PlanValidatorLiteTest` (elephant fixture); run via `mvnw verify`.

## 11. Integration testing requirements
None in CI. The spike run itself is the experiment.

## 12. Documentation updates
- [x] `artwork-spike-report.md` (new);
- [x] `phase-status.md` (Phase 1B row — **decision: PENDING** until live eval);
- [x] `risks-and-open-questions.md` (update R1);
- [x] `implementation-decisions.md` (D-009 spike wiring; live model/cost TBD);
- [x] `spike/README.md`;
- [ ] if the result is NO-GO, an ADR describing the pivot (N/A until decision).

## 13. Acceptance criteria
**GO** requires all of the following:
- ≥ 70 % of topics have a best-of-3 candidate scored ≥ 4 for recognisability;
- ≥ 90 % of candidates are schema-valid after at most 2 re-prompts;
- the average cost is ≤ $0.10 per topic for 3 candidates.

**NO-GO** means the pivot to an SVG-upload-first workflow (AI for script, narration and metadata; artwork from a
curated, human-made library or uploads). The rest of the architecture is unchanged. Adjust the Phase 6 scope and
the roadmap.

## 14. Completion checklist
- [x] Topics
- [x] Schema draft
- [x] Parts
- [x] Prompt
- [x] Harness + contact sheet
- [x] Spike unit tests (path grammar, SVG escaping, fixture validation)
- [ ] Critic trial (optional; deferred)
- [ ] Human scores
- [ ] Up to 2 iterations (live run)
- [x] Report ([artwork-spike-report.md](../06-implementation/artwork-spike-report.md))
- [ ] GO/NO-GO decision (pending live run + §13 criteria)
- [x] Docs updated

## 15. Known limitations
A 20-topic sample is small and the scores are subjective. Model behaviour changes over time, so re-run the
evaluation set when models or prompts change (Phase 17).

---

## Cursor prompt
```text
Execute PHASE 1B (Artwork feasibility spike) of Kids Klub Studio. This is an experiment, not production code.
Read: docs/architecture-review.md (§ artwork feasibility), docs/02-architecture/architecture-decisions.md (ADR-005, ADR-026),
docs/05-design/video-generation-workflow.md §2, docs/04-integrations/openai-integration.md (structured outputs),
and docs/implementation-prompts/phase-01b-artwork-feasibility-spike.md.
Put all code under spike/artwork/ (excluded from the main build and CI; nothing in src/main may depend on it).
Read OPENAI_API_KEY from the environment only; never write it to files or logs. Keep total spend under the configured
budget and report actual cost. Produce target/spike/contact-sheet.html and docs/06-implementation/artwork-spike-report.md
with metrics and an explicit GO/NO-GO against section 13. Do not overstate quality: report failures with examples.
Finish: summary of metrics, decision, and update phase-status.md and risks.
```
