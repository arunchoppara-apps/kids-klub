# Coding Standards

## 1. General
- Java 21 features are welcome: records for DTOs and value objects, sealed interfaces for results, pattern matching,
  `var` for obvious local types.
- Follow Google Java Style formatting, with 4-space indent and 120 columns (enforced by Spotless with
  palantir-java-format, `mvn spotless:apply`).
- Class size guideline: at most about 300 lines; method at most about 40 lines. Split by responsibility rather than
  adding "Helper" classes.
- Constructor injection only (`final` fields; Lombok `@RequiredArgsConstructor` is allowed). No field injection.
- Lombok usage is limited to `@Getter`, `@Setter` (entities only), `@RequiredArgsConstructor`, `@Slf4j`, `@Builder`
  (for builders). No `@Data` on entities.
- Null handling: `Optional` for repository/service return values that may be absent; never `Optional` as a field or
  parameter. Use `@Nullable` (jspecify) annotations on APIs.

## 2. Layering rules
- Controllers handle HTTP mapping, binding and validation, then call a service and choose a view. **No business
  logic or repository access.**
- Services are transactional boundaries (`@Transactional` on public service methods; `readOnly = true` for queries).
  They return DTOs or view records, **never entities** outside the module.
- Repositories are Spring Data interfaces. Custom queries use JPQL or projections. Native SQL must be portable (H2 and
  MySQL) and covered by Testcontainers tests.
- Cross-module calls go only through `<module>.api` (enforced by ArchUnit).

## 3. Naming
| Element | Convention | Example |
|---|---|---|
| Package | lowercase module name | `com.kidsklub.artwork.service` |
| Entity | singular noun | `ArtTopic` |
| Repository | `<Entity>Repository` | `ArtTopicRepository` |
| Facade | `<Noun>Api` | `TopicQueryApi` |
| Service impl | `Default<Noun>Service` or a descriptive name | `TopicDuplicateDetector` |
| Form | `<Noun>Form` | `TopicForm` |
| View model | `<Noun>View` | `TopicListView` |
| Step handler | `<Step>StepHandler` | `NarrationStepHandler` |
| Config props | `<Area>Properties` | `FfmpegProperties` |
| Tests | `<Class>Test` (unit), `<Class>IT` (integration) | `StepClaimerIT` |
| DB | snake_case, singular table names | `art_topic` |
| Constraints | `pk_`, `fk_<table>_<ref>`, `uk_<table>_<cols>`, `idx_<table>_<cols>` | `uk_art_topic_category_key` |

## 4. Exceptions and errors
- Throw the module/shared exception types (`NotFoundException`, `ValidationException`, `ConflictException`,
  `ExternalServiceException(retryable)`). Never throw raw `RuntimeException`.
- Do not catch and swallow. If you catch, either recover meaningfully or wrap with context.
- Exception messages must not contain secrets, tokens, full prompts, or absolute server paths.

## 5. Logging
- SLF4J with parameterised messages (`log.info("Claimed step {} for job {}", stepId, jobId)`).
- Levels:
  - ERROR: unexpected failure that needs attention.
  - WARN: degraded but handled.
  - INFO: lifecycle events (job started/finished, publish).
  - DEBUG: diagnostics.
- MDC keys: `traceId`, `user`, `jobId`, `stepId`, `projectId`. They are set by filters and `StepExecutor`.
- **Never log** API keys, tokens, Authorization headers, passwords, full AI prompts and responses (log ids and sizes
  instead), or presigned URLs. `SecretMaskingConverter` is a safety net, not a licence.

## 6. Configuration
- Everything configurable lives in `@ConfigurationProperties` records with `@Validated`. Avoid `@Value` scattered
  around the code.
- No hard-coded model names, resolutions, codecs, timeouts or URLs in code. Use constants only for protocol facts
  (for example the YouTube title max length of 100).

## 7. Security coding rules
- External processes: `ProcessBuilder(List<String>)` only, via `media.ProcessRunner`.
- Paths: build them through `StorageKeys` or `ScratchSpace`; normalise them and assert containment.
- XML/SVG parsing: secure parser settings (disallow DOCTYPE, external entities).
- Output encoding: Thymeleaf `th:text` (never `th:utext` with user or AI data).
- File uploads: size limit, content sniffing (magic bytes) and an extension whitelist; uploads are stored under
  generated names.

## 8. Testing rules
See [testing-strategy.md](testing-strategy.md). Every bug fix gets a regression test. Ordinary tests never call real
paid APIs.

## 9. Git workflow
- `main` is always deployable. Feature branches are `phase-XX/<short-desc>`.
- Commits follow Conventional Commits style: `feat(artwork): add plan validator`.
- Each phase ends with: tests green, docs updated, `phase-status.md` updated, and a PR or merge.
- No secrets in commits. A `.gitignore` covers `data/`, `storage/`, `*.env`, `application-secrets*.yml` and
  `scratch/`. Optionally, a gitleaks pre-commit hook.
