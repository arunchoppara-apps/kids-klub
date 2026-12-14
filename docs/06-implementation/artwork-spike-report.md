# Artwork feasibility spike report (Phase 1B)

**Status:** Harness complete — **go/no-go decision pending live evaluation**  
**Last updated:** 2026-12-10  
**ADR:** [ADR-026](../02-architecture/architecture-decisions.md) (shape-first grammar), [ADR-005](../02-architecture/architecture-decisions.md#adr-005-artwork-strategy-hybrid-structured-vector-drawing-plan)

## 1. Summary

Phase 1B deliverables are in place under `spike/artwork/`: evaluation topics, draft `drawing-plan.schema.json`, starter part library (15 parts), prompt with few-shots, validation/SVG harness, and contact-sheet export. Throwaway Java lives on the **test classpath** only (`build-helper-maven-plugin`); it is **not** packaged in the Spring Boot JAR.

**Decision:** **PENDING** — Section 13 criteria require a **live** OpenAI run (3 candidates × 20 topics) and **human** recognisability scores in `spike/artwork/scores.csv`. Mock/CI runs prove plumbing only; they must not be used as a GO.

### Phase 1B completion checklist

| Step | Status |
|---|---|
| Topics (`topics.csv`) | ✅ |
| Schema draft | ✅ |
| Parts library | ✅ |
| Prompt + few-shots | ✅ |
| Harness + `target/spike/contact-sheet.html` | ✅ |
| Unit tests (CI) | ✅ |
| Mock smoke run (60 candidates) | ✅ 100% valid |
| Live OpenAI run (3×20) | ⬜ |
| Human scores (`scores.csv`) | ⬜ |
| Prompt/parts iterations (≤ 2) | ⬜ |
| Vision critic trial | ⬜ Deferred |
| GO/NO-GO recorded in `phase-status.md` | ⬜ |

## 2. Assets reused in Phase 6

| Asset | Path |
|---|---|
| Schema draft | `spike/artwork/drawing-plan.schema.json` |
| Part library | `spike/artwork/parts.json` |
| Prompt | `spike/artwork/prompt.md` |
| Reference plan | `spike/artwork/fixtures/elephant-plan.json` |
| Evaluation topics | `spike/artwork/topics.csv` |

## 3. Harness usage

```bash
# Mock dry-run (no API key; deterministic plans for SVG/contact-sheet smoke test)
mvn -Pspike exec:java -Dexec.args="--mock"

# Live experiment (manual; set budget limit on OpenAI project first)
set OPENAI_API_KEY=...
# optional: SPIKE_OPENAI_MODEL=gpt-4o-mini, SPIKE_OPENAI_TIMEOUT_SECONDS=600
mvn -Pspike exec:java

# Single topic
mvn -Pspike exec:java -Dexec.args="--topic elephant"
```

**Outputs:** `target/spike/contact-sheet.html`, `target/spike/metrics.json`, per-topic SVG under `target/spike/svg/`.

## 4. Mock run metrics (2026-12-10)

| Metric | Value |
|---|---|
| Mode | `mock` |
| Candidates | 60 (20 topics × 3) |
| Schema + spike rules valid | 60/60 (100%) |
| Est. cost | $0 (no API calls) |
| Human recognisability | N/A |

## 5. Live run metrics

| Metric | Target (§13) | Actual |
|---|---|---|
| Best-of-3 recognisability ≥ 4 | ≥ 70% topics | _Fill after human scoring_ |
| Schema-valid candidates (≤ 2 re-prompts) | ≥ 90% | _Fill after live run_ |
| Avg cost per topic (3 candidates) | ≤ $0.10 | _Fill after live run_ |
| Model / date | — | _e.g. gpt-4o-mini, YYYY-MM-DD_ |

## 6. Failure modes (to document after live run)

_Examples: stage key mismatch, PATH segment overflow, unknown PART id, subject too small on canvas, anatomical confusion on hard topics (unicorn/dinosaur)._

## 7. Prompt / parts iterations

| Round | Changes | Validity % | Notes |
|---|---|---|---|
| 0 (draft) | Initial schema, 15 parts, 2 few-shots | mock 100% | Awaiting live round 1 |

Maximum **2** iteration rounds after the first live batch (per phase prompt).

## 8. Vision critic trial

**Not run** in harness v1. Optional follow-up: rasterise final-stage SVG with Java2D, score 1–5 via vision model, compare Spearman correlation with human `scores.csv`.

## 9. Go / no-go

| Criterion | Met? |
|---|---|
| ≥ 70% topics best-of-3 recognisability ≥ 4 | **PENDING** |
| ≥ 90% schema-valid | **PENDING** |
| ≤ $0.10 / topic (3 candidates) | **PENDING** |

**Outcome:** **PENDING HUMAN LIVE EVALUATION** — Phase 2 remains **blocked** until this section records **GO** or **NO-GO** in `phase-status.md`.

If **NO-GO:** add pivot ADR (SVG-upload-first workflow) and narrow Phase 6 per phase prompt §13.

## 10. Human scoring

1. Run live harness; open `target/spike/contact-sheet.html`.
2. For each topic, pick the best of 3 candidates.
3. Record in `spike/artwork/scores.csv` (recognisability 1–5, tutorial suitability 1–5); second reviewer column if available.
4. Update sections 5 and 9 above and `phase-status.md`.