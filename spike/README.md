# Phase 1B artwork feasibility spike

Throwaway harness for the ADR-026 go/no-go experiment. **Not** imported by `src/main`.

| Path | Purpose |
|---|---|
| `artwork/topics.csv` | 20-topic evaluation set |
| `artwork/scores.csv` | Human reviewer scores (fill after live run) |
| `artwork/drawing-plan.schema.json` | Domain validation schema (`oneOf` strokes) |
| `artwork/drawing-plan.openai.schema.json` | OpenAI strict API schema (flat stroke, all fields) |
| `artwork/parts.json` | Starter PART library (100×100 local box) |
| `artwork/prompt.md` | Generation prompt + few-shots |
| `artwork/fixtures/` | Reference plans for tests / mock mode |
| `artwork/src/main/java/` | Spike harness (on **test** classpath via Maven) |

**Run**

```bash
mvn -Pspike exec:java -Dexec.args="--mock"    # no OpenAI
mvn -Pspike exec:java                         # needs OPENAI_API_KEY
```

**Live run env (optional)**

| Variable | Default | Purpose |
|---|---|---|
| `OPENAI_API_KEY` | — | Required for live runs |
| `SPIKE_OPENAI_MODEL` | `gpt-4o-mini` | Chat model |
| `SPIKE_OPENAI_TIMEOUT_SECONDS` | `600` (10 min) | Per-request HTTP timeout; large JSON plans can be slow |

One failed request retries once on timeout.

**CI:** `mvn verify` runs unit tests in `src/test/java/com/kidsklub/artwork/` (path grammar, SVG escaping, elephant fixture validation). Real API calls never run in CI.

Report: [artwork-spike-report.md](../docs/06-implementation/artwork-spike-report.md).