# Phase 1: Project Initialisation and Development Environment

## 1. Phase objective
Create a clean, buildable Spring Boot 3.5 / Java 21 Maven project skeleton that follows the modular-monolith
structure. It should include profiles, logging, node-role switching, a health endpoint, a test harness (JUnit 5,
ArchUnit, Testcontainers-ready, JaCoCo, Spotless) and CI, so all later phases build on a solid foundation.

## 2. Scope
**In:**
- `pom.xml`, Maven wrapper, `.gitignore`, `.editorconfig`, `.env.example`;
- the application class;
- the `shared` config basics (node roles, clock, properties root, MDC trace filter);
- profile YAMLs, `logback-spring.xml`, a placeholder landing page;
- ArchUnit skeleton tests, the CI workflow;
- README and docs updates.

**Out:** entities and migrations (Phase 2), Spring Security (Phase 3), any business modules.

## 3. Prerequisites
JDK 21, Git, Docker (for later ITs), FFmpeg optional now. Phase 0 docs.

## 4. Dependencies
Phase 0.

## 5. Detailed implementation tasks
1. **Maven project** (`com.kidsklub:kids-klub:0.1.0-SNAPSHOT`, packaging jar):
   - Parent `spring-boot-starter-parent` at the latest 3.5.x. `java.version=21`.
   - Dependencies now:
     - `spring-boot-starter-web`, `-thymeleaf`, `-validation`, `-actuator`, `-data-jpa`;
     - `nz.net.ultraq.thymeleaf:thymeleaf-layout-dialect`;
     - `org.flywaydb:flyway-core`, `flyway-mysql`;
     - `com.h2database:h2` (runtime), `com.mysql:mysql-connector-j` (runtime);
     - `org.projectlombok:lombok` (optional);
     - `org.mapstruct:mapstruct` + processor, with the `lombok-mapstruct-binding` annotation-processor ordering;
     - `net.logstash.logback:logstash-logback-encoder`;
     - WebJars: `bootstrap` 5.3.x, `bootstrap-icons`, `animate.css`, `chartjs`, and `org.webjars:webjars-locator-lite`.
   - Test dependencies: `spring-boot-starter-test`, `com.tngtech.archunit:archunit-junit5`,
     `org.testcontainers:junit-jupiter` + `mysql` (via the Testcontainers BOM), `org.wiremock:wiremock-standalone`.
   - Plugins:
     - `spring-boot-maven-plugin` (with the `build-info` goal);
     - Surefire (`*Test`) and Failsafe (`*IT`);
     - `jacoco-maven-plugin` (report at `verify`; coverage gate configured but set to 0 for now, with a TODO to raise
       it in Phase 2);
     - `spotless-maven-plugin` (palantir-java-format);
     - `maven-enforcer-plugin` (Java 21, Maven 3.9).
   - Profiles: `prod` (default build), `e2e` (placeholder).
2. **Maven wrapper:** `mvn -N wrapper:wrapper` (Maven 3.9.x).
3. **Repository hygiene:**
   - `.gitignore`: `target/`, `data/`, `data-dev/`, `storage/`, `scratch/`, `.env*` except `.env.example`, `*.log`,
     IDE files.
   - `.editorconfig`: UTF-8, LF, 4 spaces, 2 for YAML/HTML.
   - `.env.example`: the variables from `docs/07-deployment/environment-configuration.md`, with placeholders.
4. **Application class** `com.kidsklub.KidsKlubApplication` with `@SpringBootApplication` and
   `@ConfigurationPropertiesScan`.
5. **`shared` foundation:**
   - `shared.config.KidsKlubProperties` (`@ConfigurationProperties("kidsklub")`, `@Validated` record) with nested
     `node.roles`, `brand.name`, `brand.channelBrand`, `worker.*` (as in the environment doc).
   - `shared.config.NodeRole` enum (WEB, WORKER), plus `@ConditionalOnWebRole` and `@ConditionalOnWorkerRole` meta-annotations
     backed by a `Condition` reading `kidsklub.node.roles`.
   - `shared.time.ClockConfig`: a `Clock` bean (UTC).
   - `shared.logging.TraceIdFilter` (`OncePerRequestFilter`): puts the `traceId` in MDC (from the `X-Request-Id`
     header if present, otherwise a random id) and echoes it in the response header.
   - `shared.web.HomeController` (temporary, `@ConditionalOnWebRole`): GET `/` renders `home.html`.
     **PLACEHOLDER(phase-03)**, to be replaced by the dashboard.
6. **Configuration files:**
   - `application.yml`: skeleton from `environment-configuration.md §3`, plus
     `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`, `hibernate.jdbc.time_zone=UTC`.
   - `application-local.yml`: H2 file URL (from `database-design.md §5`), H2 console enabled at `/h2-console`
     (pre-security; Phase 3 restricts it), Thymeleaf cache false, DEBUG for `com.kidsklub`.
   - `application-dev.yml`, `application-prod.yml`: datasource placeholders from env vars, as documented, plus
     `server.address=127.0.0.1` in prod.
   - `src/test/resources/application-test.yml`: in-memory H2 (`jdbc:h2:mem:kk;MODE=MySQL;DATABASE_TO_LOWER=TRUE`).
   - Flyway is enabled. There are no migrations yet; `spring.flyway.fail-on-missing-locations=false` until Phase 2.
7. **Logging** (`logback-spring.xml`):
   - `local`/`dev`/`test` profiles: coloured console with `%X{traceId}`.
   - `prod`: JSON (`LogstashEncoder`) to the console (journald) plus a rolling file at
     `${LOG_DIR:-/var/log/kidsklub}/kidsklub.json` (100 MB × 14).
   - Include MDC keys.
8. **Actuator:**
   - Expose `health,info`.
   - `info` includes the build info and `kidsklub.node.roles` (a custom `InfoContributor`).
   - `management.endpoint.health.probes.enabled=true`.
9. **Placeholder UI:** `templates/home.html`, using the Bootstrap WebJar and the Baloo 2/Nunito fonts if available
   (otherwise a system font with a TODO). Show "Kids Klub Studio: setup OK", the active profiles, and the node roles.
10. **Tests:**
    - `KidsKlubApplicationTest` (`@SpringBootTest`, test profile, context loads).
    - `HomeControllerTest` (`@WebMvcTest`).
    - `NodeRoleConditionTest`: beans present or absent for `web`, `worker`, and `web,worker`.
    - `ArchitectureTest` (ArchUnit):
      - no cycles between `com.kidsklub.(*)..`;
      - classes in `..web..` must not depend on `..repository..`;
      - `shared` must not depend on other modules.
      These rules pass trivially now and become meaningful as modules appear.
11. **CI:** `.github/workflows/ci.yml` as in `docs/06-implementation/testing-strategy.md §5`. Also add
    `.github/dependabot.yml` (weekly updates for Maven and GitHub Actions). The architecture review moved dependency
    scanning from Phase 17 to Phase 1. Exclude `spike/` from the main build (it's used by Phase 1B).
12. **README.md** (root): project summary, link to `docs/README.md`, quick start (`mvnw spring-boot:run` with the
    local profile), and requirements.

## 6. Classes and packages to create
`com.kidsklub.KidsKlubApplication`; `com.kidsklub.shared.config.{KidsKlubProperties, NodeRole, NodeRoleCondition, ConditionalOnWebRole, ConditionalOnWorkerRole, BuildInfoContributor}`; `com.kidsklub.shared.time.ClockConfig`; `com.kidsklub.shared.logging.TraceIdFilter`; `com.kidsklub.shared.web.HomeController`. Tests in the mirrored packages.

## 7. Database changes
None. Flyway is wired, with no migrations.

## 8. Integration changes
None.

## 9. UI changes
Placeholder home page only.

## 10. Unit testing requirements
NodeRoleCondition, TraceIdFilter (MDC set and cleared), properties binding validation (an invalid role fails
startup).

## 11. Integration testing requirements
Context loads with the `test` profile. An optional `MySqlContainerSmokeIT` that only starts a `mysql:8.4` container
and connects (proves Docker and Testcontainers work). It is skipped if Docker is unavailable
(`@Testcontainers(disabledWithoutDocker = true)`).

## 12. Documentation updates
- `docs/06-implementation/phase-status.md`: Phase 1 ✅ with dates and test counts.
- `docs/06-implementation/implementation-decisions.md`: record the exact versions chosen (Spring Boot, MapStruct,
  Testcontainers, WebJars and so on).
- `docs/07-deployment/local-setup.md`: verify the commands and correct any differences.

## 13. Acceptance criteria
- `./mvnw verify` passes on Windows (and in CI).
- `./mvnw spring-boot:run -Dspring-boot.run.profiles=local` starts. `http://localhost:8080/` shows the placeholder,
  and `/actuator/health` returns `{"status":"UP"}`.
- Setting `KIDSKLUB_NODE_ROLES=worker` disables the HomeController (verified by test).
- No secrets committed; `.env.example` present.

## 14. Completion checklist
- [x] pom.xml, wrapper, hygiene files
- [x] Application class + shared config
- [x] Profiles + logging
- [x] Placeholder UI
- [x] Tests (unit, context, ArchUnit)
- [x] CI workflow
- [x] README + docs updated

## 15. Known limitations
No security (the app is open on localhost until Phase 3). No DB schema yet. The landing page is a placeholder.

---

## Cursor prompt
```text
You are a senior Java/Spring engineer implementing PHASE 1 (Project initialisation and development environment)
of "Kids Klub Studio", an AI-powered kids' drawing-video production platform.

MANDATORY READING before any change:
- docs/README.md
- docs/02-architecture/architecture-decisions.md (ADR-001, 002, 003, 013, 016, 017)
- docs/02-architecture/low-level-design.md (§1–§2 package layout, §3.1 shared)
- docs/07-deployment/environment-configuration.md
- docs/03-database/database-design.md §5 (datasource config)
- docs/06-implementation/coding-standards.md and testing-strategy.md
- docs/implementation-prompts/phase-01-project-setup.md (this phase: follow sections 5–14 exactly)

FIRST inspect the repository (it may contain only README.md and docs/). Do not duplicate anything that exists.

IMPLEMENT exactly the tasks in section 5 of the phase file:
Maven project (Spring Boot latest 3.5.x, Java 21) with the listed dependencies/plugins, Maven wrapper, .gitignore,
.editorconfig, .env.example, KidsKlubApplication, shared config (KidsKlubProperties, NodeRole + conditional
annotations, ClockConfig, TraceIdFilter, BuildInfoContributor), placeholder HomeController + home.html
(mark PLACEHOLDER(phase-03)), application*.yml for base/local/dev/prod/test, logback-spring.xml (console for
local/dev/test, JSON for prod), actuator health/info, tests (context, web slice, node-role condition, TraceIdFilter,
ArchUnit rules), GitHub Actions CI + .github/dependabot.yml, root README. Also read docs/architecture-review.md.

CONSTRAINTS:
- Do NOT add Spring Security, entities, or Flyway migrations (later phases).
- No secrets in any committed file. Read secrets only from environment variables.
- Use constructor injection, records for properties, and @Validated configuration properties.
- Keep classes small and follow docs/06-implementation/coding-standards.md.
- If a documented decision is impossible or clearly wrong, stop and explain; propose an ADR instead of silently deviating.

FINISH BY:
1. Running `./mvnw verify` (use mvnw.cmd on Windows) and reporting results (tests run/passed/skipped).
2. Starting the app with the local profile and confirming / and /actuator/health respond (report output).
3. Updating docs/06-implementation/phase-status.md (Phase 1 ✅, dates, test counts, notes),
   docs/06-implementation/implementation-decisions.md (exact dependency versions), and docs/07-deployment/local-setup.md if commands differ.
4. Summarising files created, known limitations, and anything deferred.
```
