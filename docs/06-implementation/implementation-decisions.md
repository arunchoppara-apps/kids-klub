# Implementation Decisions Log

This log records **implementation-level** decisions made during the phases: library versions chosen, workarounds,
benchmarks and measured numbers. Architecture-level decisions go in
[architecture-decisions.md](../02-architecture/architecture-decisions.md).

| # | Date | Phase | Decision | Rationale | Impact |
|---|---|---|---|---|---|
| D-001 | 2026-12-07 | 0 | Root package `com.kidsklub`, artifact `kids-klub` | Matches repo name | All phases |
| D-002 | 2026-12-07 | 0 | Working product name "Kids Klub Studio"; public brand TBD (recommended DoodleKlub) | Brand decision pending owner | UI branding config `kidsklub.brand.*` |
| D-003 | 2026-12-07 | 0 | Default time zone for channel seeds `Asia/Kolkata`; DB UTC | Operator located in IST | Calendar |
| D-004 | 2026-12-07 | 0 | Prompt templates as Markdown files with front-matter, seeded to DB | Reviewable in git, versioned in DB | Phase 5 |

| D-005 | 2026-12-09 | 0 (docs) | Admin UI via **`com.admintheme:nimbus-theme:0.1.0-SNAPSHOT`** Maven dependency | Reuse Nimbus layouts/components from sibling `admin-theme` repo; Kids Klub branding in `kidsklub-theme.css` | Phase 3+; [ADR-031](../02-architecture/architecture-decisions.md#adr-031-nimbus-theme-maven-dependency-for-admin-ui) |
| D-006 | 2026-12-10 | 1 | **Spring Boot 3.5.7**, Java 21, MapStruct **1.6.3**, ArchUnit **1.4.1**, Testcontainers **1.20.6**, WireMock **3.13.1**, JaCoCo **0.8.14**, Spotless **2.46.1** | Phase 1 stack pin | All phases |
| D-007 | 2026-12-10 | 1 | WebJars: Bootstrap **5.3.8**, Bootstrap Icons **1.13.2**, animate.css **4.1.1**, Chart.js **4.5.0** | Align with future `nimbus-theme` | Phase 3+ |
| D-008 | 2026-12-10 | 1 | Custom actuator bean **`KidsKlubInfoContributor`** (not `BuildInfoContributor`) | Avoids clash with Spring Boot `build-info` contributor name | Phase 1+ |
| D-009 | 2026-12-10 | 1B | Spike Java on **test classpath** (`spike/artwork/src/main/java` via `build-helper-maven-plugin`); **`mvn -Pspike exec:java`**; default model **`gpt-4o-mini`** (`SPIKE_OPENAI_MODEL` override) | Keeps throwaway code out of Boot JAR; CI runs validator/SVG tests only | Phase 1B; assets feed Phase 6 |
| D-010 | 2026-12-10 | 1B | **`drawing-plan.openai.schema.json`**: flat stroke for API + **`PlanValidatorLite`** JSON check after `normalizePlan`; **`drawing-plan.schema.json`**: `oneOf` reference for Phase 6 | OpenAI strict forbids `oneOf`; validator must not slim before fat schema | Phase 1B live spike; Phase 6 structured outputs |
| D-011 | 2026-12-12 | 2 | H2 profiles use **`hibernate.ddl-auto: none`**; MySQL IT uses **`validate`** (`FlywayMigrationMySqlIT`) | H2 `MODE=MySQL` reports TEXT as `VARCHAR`; entities use `@JdbcTypeCode(LONG32VARCHAR)` per `database-design.md` §6 | `application-local.yml`, `application-test.yml`, `application-flyway-h2.yml` |
| D-012 | 2026-12-10 | 2 | Local repeatable seed uses **`INSERT … SELECT … FROM DUAL WHERE NOT EXISTS`** keyed on fixed `public_id` / natural keys | Portable on H2 + MySQL; safe when Flyway re-runs `R__` on checksum change | `db/seed/local/R__local_seed_data.sql` |
| D-013 | 2026-12-10 | 2 | JaCoCo bundle minimum stays **0%** for Phase 2 (raise to 70% on domain state machines + repository custom queries deferred) | Large entity surface; targeted ITs cover hot paths first | `pom.xml` JaCoCo check |

| D-012 | 2026-12-12 | 3 | Bucket4j **8.10.1**; Spring Security 6 form login; bcrypt cost **12**; lockout defaults per ADR-030 (`kidsklub.security.lockout.*`) | Phase 3 security pin | Login rate limits; single-node in-memory buckets |
| D-013 | 2026-12-12 | 3 | CSP policy from `ui-ux-design.md` §7 on all responses; HSTS when `prod` profile | No inline scripts; Spaces media origins | Security headers |
| D-014 | 2026-12-12 | 3 | `AuditApi` interface in `com.kidsklub.shared.audit` (implementation in `audit` module) | Breaks ArchUnit slice cycle security↔audit | All audit callers |
| D-015 | 2026-12-13 | 4 | **Apache Commons Text** (`JaroWinklerSimilarity` in `SimilarityScorer`) | Maintained Jaro–Winkler vs inlining | Topic fuzzy duplicate warning ≥ 0.85 |
| D-016 | 2026-12-13 | 4 | Franchise blocklist from `kidsklub.content.blocked-terms` (`ContentProperties`) | Editable list in config; not stored per-tenant in DB yet | Topic create/update |

## To be filled during implementation
- ShedLock, JSVG, networknt, Google API clients and AWS SDK versions (Phases 6, 12).
- Measured render benchmarks (Phase 9).
- Resumable-upload crash-resume approach (Phase 13).
- Unschedule approach (Phase 14).
