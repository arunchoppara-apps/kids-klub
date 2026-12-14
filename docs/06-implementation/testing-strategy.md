# Testing Strategy

## 1. Test pyramid

| Level | Tooling | Scope | Runs |
|---|---|---|---|
| Unit | JUnit 5, Mockito, AssertJ | Services, validators, builders, timeline maths, mappers | Every build (`mvn test`) |
| Slice | `@DataJpaTest` (H2), `@WebMvcTest` + MockMvc | Repositories, controllers and security rules | Every build |
| Integration | `@SpringBootTest`, Testcontainers MySQL 8.4, WireMock, MinIO | Migrations on MySQL, job engine concurrency, provider contracts, storage | `mvn verify` (Failsafe, `*IT`) |
| Media | Real FFmpeg (`@EnabledIf("ffmpegAvailable")`) | Encoding, probing, QC filters, golden frames | `mvn verify`; CI installs FFmpeg |
| Architecture | ArchUnit | Module boundaries, layering, no cycles | Every build |
| E2E (local) | `@SpringBootTest` with mock providers | Topic → PENDING_APPROVAL full pipeline | `mvn verify -Pe2e` |
| Live smoke (opt-in) | Real OpenAI/YouTube/Spaces | Minimal calls on the dev account | Manual or nightly, with env flags only |

**Rule:** ordinary unit and integration tests never require real API credits or credentials. Live tests are guarded
by `@EnabledIfEnvironmentVariable(named = "KIDSKLUB_LIVE_TESTS", matches = "true")`.

## 2. Per-phase test focus

| Phase | Must-have tests |
|---|---|
| 1 | Context loads (local profile); actuator health; ArchUnit skeleton |
| 2 | Flyway on H2 and on MySQL (Testcontainers) + `ddl-auto=validate`; repository CRUD for each aggregate; guard-column uniqueness; optimistic locking |
| 3 | MockMvc per role for every route group; CSRF required; ADR-030 login lockout (generic errors, per-username lock across IPs, ADMIN unlock, IP cap); password ≥ 12; no secrets in error pages; layout smoke with **`nimbus-theme`** on classpath (`/`, `/login`) |
| 16B | Flyway V10; MFA enrolment + verify; prod profile rejects ADMIN without MFA; optional CIDR filter smoke test |
| 4 | Category hierarchy (cycle, depth); topic duplicate detection (exact and fuzzy); pagination; franchise blocklist |
| 1B | Spike only: path-grammar validator and SVG attribute escaping; the evaluation run is manual |
| 5A | Claim race (2 threads, 1 winner); lease expiry recovery; retry backoff; cancel; duplicate job guard; restart recovery; **fenced completion (stale worker commits nothing)**; DEFERRED keeps attempts; cancel during recovery; claim race repeated on MySQL Testcontainers, not just H2 |
| 5B | Prompt rendering; schema validation; domain validation; WireMock 429/500/invalid JSON flows; cache hit; spend cap |
| 6 | Stage keys exactly matching the script; candidate ranking with the mock critic; gate pick, regenerate and upload; plan validator cases (fixtures); normaliser; SVG exporter sanitisation (no script, no external hrefs); SVG upload XXE attempt; storage path traversal; MinIO contract |
| 7 | PathMeasure accuracy (circle length ≈ 2πr ± 0.5 %); timeline frame totals exact; golden frame comparisons (pixel diff ≤ 1 %); 2 s clip render + probe |
| 8 | Text normalisation; idempotent per-scene TTS; mock WAV duration; loudnorm two-pass parse; ducking graph built correctly |
| 9 | Composer graph offsets; drawtext via textfile (special characters); final probe matches template; benchmark test (tagged) |
| 10 | Template JSON schema validation; thumbnail size < 2 MB and 1280×720; compilation ordering |
| 11 | Each QC check pass and fail with fixtures (black clip, silent clip, wrong resolution); approval rules (four-eyes, not publishable) |
| 12 | OAuth state handling; token exchange and refresh via WireMock; `invalid_grant` → REAUTH_REQUIRED; encryption round trip and rotation |
| 13 | Metadata mapper limits (frozen metadata only); resumable protocol with WireMock (initiate, 308, 503, status query, **completed-on-retry detection**, expired session); quota ledger in PT days; publish refused when not publishable or not frozen; manual export and link |
| 14 | Slot generation across DST (for example America/New_York in March); duplicate slot and project guards (concurrent, on both DBs); scheduler picks due items only; late-upload goes private and MISSED; reschedule via `videos.update` |
| 15 | Analytics parsing; NULL vs zero; idempotent upserts |
| 16 | Smoke test script against the deployed health endpoint; backup and restore drill |

## 3. Test data and fixtures
- Located under `src/test/resources/fixtures/` (see [seed-data.md §3](../03-database/seed-data.md#3-test-fixtures-srctestresourcesfixtures)).
- Builders: `TestData.topic().withTitle("Cute Elephant").build()`, which keeps the setup readable.
- Media fixtures are generated at test start with FFmpeg `lavfi` sources (`color=black`, `sine=frequency=440`), so
  binary files stay out of git where possible.
- A fixed `Clock` bean in tests (`MutableClock`) gives deterministic time.

## 4. Mock providers (also used for local runs)

| Port | Mock behaviour |
|---|---|
| TextGenerationProvider | Returns fixture JSON per purpose. Configurable failure injection: `kidsklub.mock.ai.fail-rate`, `fail-mode=RATE_LIMIT|INVALID_JSON` |
| ImageGenerationProvider | Gradient PNG with the topic text drawn (Java2D) |
| SpeechSynthesisProvider | WAV tone or silence with a duration estimated from word count |
| YouTube publisher | `MockYouTubePublisher` generates fake video ids and simulates progress |
| Storage | Local FS in a temp dir |

## 5. CI pipeline (GitHub Actions, Phase 1)
```yaml
jobs:
  build:
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: '21', cache: maven }
      - run: sudo apt-get update && sudo apt-get install -y ffmpeg
      - run: ./mvnw -B verify          # unit + IT (Testcontainers uses the Docker available on GH runners)
      - uses: actions/upload-artifact@v4
        if: always()
        with: { name: reports, path: target/site/jacoco }
```

## 5b. Cross-cutting tests added by the architecture review
- **Security regression suite (from Phase 3, extended each phase):**
  - every new route is covered by a role matrix test;
  - CSP and security headers are present;
  - login responses do not enumerate users (same message for bad password, unknown user, locked account);
  - no secret patterns (`sk-`, `ya29.`, `1//`, `AKIA`, base64 keys) appear in logs, captured via a Logback
    `ListAppender`, or in rendered HTML or error bodies.
- **Dialect parity:** every repository test that relies on uniqueness, NULL semantics, guard columns or the claim
  UPDATE runs on **both** H2 and MySQL (Testcontainers). The H2 results never substitute for MySQL verification.
- **A/V sync invariant (Phases 8–9):** the mix duration equals the composed duration within 1 frame (ADR-028).
- **Determinism:** golden frames are compared with a tolerance, and fonts are always loaded from the bundled OFL
  files.
- **Artwork evaluation regression (manual, Phase 6 and 17):** re-run the 20-topic set when prompts or models
  change, and track the recognisable rate per release.
- **Windows developer note:** Testcontainers needs Docker Desktop (or a compatible engine). Without it, `*IT` tests
  that need MySQL are skipped locally (`@Testcontainers(disabledWithoutDocker = true)`), but CI always runs them.

## 6. Coverage and quality gates
- JaCoCo: at least 70 % line coverage for `..service..`, `..job..` and `..integration..` packages (excluding
  generated MapStruct code).
- ArchUnit tests must pass.
- No `@Disabled` without a linked TODO and issue.
