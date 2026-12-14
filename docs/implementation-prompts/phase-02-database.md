# Phase 2: Database Design, Entities and Repository Layer

## 1. Phase objective
Implement the complete relational schema with Flyway (V1–V8, plus local seed data), JPA entities for all 43 tables in
their owning modules, and Spring Data repositories, verified on **both H2 and MySQL 8.4**.

## 2. Scope
**In:**
- migrations V1–V8 and `R__local_seed_data.sql`;
- `shared.domain.BaseEntity`, JPA auditing, and an `AuditorAware` that returns `system` until Phase 3;
- entities, enums and repositories for every module package;
- the `ProjectStatusMachine`/`StepStatusMachine` transition tables (pure domain classes);
- the `FlywaySchemaGuard`;
- repository tests.

**Out:** services, controllers and UI (later phases). Entities may gain fields in later phases, but only through new
migrations.

## 3. Prerequisites
Phase 1 complete. Docker available (Testcontainers).

## 4. Dependencies
Phase 1.

## 5. Detailed implementation tasks
1. Copy the DDL from `docs/03-database/schema-ddl.md` into `src/main/resources/db/migration/V1__core_admin.sql` … `V7__publishing_calendar_analytics.sql`. Create `V8__reference_data.sql` from `seed-data.md §1`.
2. Create `db/seed/local/R__local_seed_data.sql`, made idempotent with `INSERT ... SELECT ... WHERE NOT EXISTS`.
   Portability: MySQL requires `FROM DUAL` when a `SELECT` of literals has a `WHERE` clause, so write
   `INSERT INTO t (...) SELECT 'a', 'b' FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM t WHERE ...)`. H2 accepts `DUAL`.
   Repeatable migrations re-run whenever their checksum changes, so every statement must be safe to run twice.
   Configure `spring.flyway.locations` per profile.
3. `BaseEntity` (`@MappedSuperclass`): `id`; `publicId` (UUID as `CHAR(36)` via `@JdbcTypeCode(SqlTypes.CHAR)`);
   auditing fields; `@Version version`; and a `@PrePersist` that assigns `publicId` when it is null (UUID v7 via
   `shared.id.PublicIds`). Provide variants for tables without full std columns (for example `SimpleEntity` with `id`
   only, for join tables and logs).
4. `JpaAuditingConfig` (`@EnableJpaAuditing`, a `DateTimeProvider` from `Clock`, and `AuditorAware`).
5. Entities by module (package `com.kidsklub.<module>.domain`):
   - security: `AppUser`, `AppUserRole`, enum `Role`
   - audit: `AuditLog`
   - settings: `ApplicationConfiguration`, enum `ConfigValueType`
   - storage: `StoredObject`, enums `StorageProvider`, `StoredObjectStatus`
   - ai: `AiProviderConfiguration`, `PromptTemplate`, `AiUsageLog`, enums `ProviderType`, `Capability`, `AiPurpose`, `AiCallStatus`
   - catalog: `ArtCategory`, `ArtTopic`, `TopicKeyword`, enums `ContentType`, `Difficulty`, `AgeGroup`, `TopicStatus`, `TopicSource`
   - video: `VideoTemplate`, `CategoryTemplate`, `VideoProject`, `CompilationItem`, `VideoAsset`, enums `VideoFormat`, `ProjectType`, `ProjectStatus`, `VideoAssetKind`
   - audio: `VoiceProfile`, `AudioTrack`, `AudioAsset`, enums `AudioTrackKind`, `LicenceType`, `AudioAssetKind`
   - script: `ContentScript`, `VideoScene`, `DrawingStage`, enums `ScriptStatus`, `SceneType`
   - artwork: `Artwork`, `DrawingPath`, enums `ArtworkStyle`, `ArtworkSource`, `ArtworkStatus`, `PrimitiveType`
   - thumbnail: `Thumbnail`
   - job: `VideoJob`, `VideoJobStep`, enums `JobType`, `JobStatus`, `JobStepType`, `StepStatus`, `ResourceClass`
   - quality: `VideoQualityReport`, `QualityCheckResult`, `ApprovalDecision`, enums `QualityOverallStatus`, `CheckSeverity`, `CheckStatus`, `ApprovalDecisionType`
   - publishing: `YouTubeChannel`, `OAuthCredential`, `YouTubeVideo`, `PublishingHistory`, `YouTubeQuotaUsage`, enums `ConnectionStatus`, `PrivacyStatus`, `PublishState`, `PublishingAction`
   - calendar: `PublishingRule`, `PublishingRuleCategory`, `PublishingSchedule`, enum `ScheduleStatus`
   - analytics: `VideoAnalyticsSnapshot`, `ChannelAnalyticsSnapshot`

   Follow `docs/03-database/relationship-mapping.md`:
   - LAZY everywhere;
   - aggregates use cascade and orphanRemoval;
   - cross-module references are `Long` ids;
   - large text uses `@JdbcTypeCode(SqlTypes.LONG32VARCHAR)`;
   - DECIMAL uses `BigDecimal` with explicit precision and scale.
6. Repositories (`<module>.repository`) with the queries needed by the hot paths in `indexing-strategy.md`:
   - claim candidates;
   - stale leases;
   - due schedules;
   - active script and artwork;
   - topic duplicate lookup;
   - AI usage sums by date range;
   - the conditional-update claim method (`@Modifying @Query("update VideoJobStep s set ... where s.id=:id and s.status='READY' and s.version=:version")`, returning an int).
7. Domain state machines: `ProjectStatusMachine`, `JobStatusMachine`, `StepStatusMachine`, `ScheduleStatusMachine`.
   Each is an immutable transition table with `assertTransition(from, to)`, following
   `docs/02-architecture/diagrams/state-machines.md`.
8. `FlywaySchemaGuard` (`@ConditionalOnWorkerRole`, active when `spring.flyway.enabled=false`): verifies that the
   latest `flyway_schema_history` version is at least the expected version, a constant updated with every migration.
9. Raise the JaCoCo gate to 70 % for `..domain..` state machines and `..repository..` custom logic, if practical
   (record the decision).

## 6. Classes and packages
As listed above, plus `shared.domain.{BaseEntity, SimpleEntity}`, `shared.id.PublicIds`,
`shared.config.JpaAuditingConfig`, `shared.config.FlywaySchemaGuard`.

## 7. Database changes
V1–V8 and the R__ seed. The schema must match `schema-ddl.md` exactly. Any deviation must update the doc and get an
ADR if it is significant.

## 8. Integration changes
None.

## 9. UI changes
None.

## 10. Unit testing requirements
- State machines: every allowed transition passes, and representative illegal transitions throw.
- `PublicIds` produce valid UUIDs.

## 11. Integration testing requirements
- `FlywayMigrationH2Test` (`@DataJpaTest`): migrations apply, and `ddl-auto=validate` passes. If H2 can't validate
  `TEXT`/`LONGTEXT` mappings, follow the rule in `database-design.md §6`: MySQL validation is authoritative, and H2
  falls back to `none`, with a recorded decision.
- Guard-uniqueness tests must also cover multiple NULLs being allowed in the unique guard columns on **both**
  engines, because the guard design depends on it.
- `FlywayMigrationMySqlIT` (Testcontainers `mysql:8.4`, `@SpringBootTest` with the datasource overridden): the same
  checks.
- Repository ITs (run on **both** H2 and MySQL via an abstract base class with two subclasses):
  - topic duplicate unique constraint;
  - `active_project_guard` uniqueness (a second active job violates it; NULLs are allowed);
  - schedule slot guard;
  - the conditional claim update returns 1 then 0 for a second claimer;
  - optimistic locking conflict on `VideoProject`;
  - cascade within aggregates (script → scenes → stages);
  - pagination on topics.
- Seed data loads on local.

## 12. Documentation updates
- `schema-ddl.md` (any changes), `implementation-decisions.md` (TEXT mapping verification result, the seed
  idempotency approach), `phase-status.md`.

## 13. Acceptance criteria
- `./mvnw verify` green, including the MySQL ITs.
- The local app starts with the seeded categories and topics visible in the H2 console.
- All 43 tables exist (including `publish_metadata` and `worker_node`, added by the architecture review), with
  constraint names as documented.

## 14. Completion checklist
- [ ] Migrations V1–V8 + R seed
- [ ] BaseEntity + auditing
- [ ] Entities (all modules)
- [ ] Repositories + claim query
- [ ] State machines
- [ ] Schema guard
- [ ] H2 + MySQL tests
- [ ] Docs updated

## 15. Known limitations
The auditor is `system` until Phase 3. There is no service layer yet. Some entity fields will be used only in later
phases.

---

## Cursor prompt
```text
Implement PHASE 2 (Database, entities, repositories) of Kids Klub Studio.

Read first: docs/03-database/* (all files, especially schema-ddl.md, relationship-mapping.md, indexing-strategy.md,
migration-strategy.md, seed-data.md), docs/02-architecture/architecture-decisions.md (ADR-001, 007, 010, 013, 014, 016),
docs/02-architecture/low-level-design.md, docs/02-architecture/diagrams/state-machines.md, and
docs/implementation-prompts/phase-02-database.md. Inspect the existing code from Phase 1 before changing anything.

Do exactly sections 5–14 of the phase file: Flyway V1–V8 + idempotent local seed, BaseEntity/auditing, all entities
in their owning module packages (LAZY, aggregates only cascade, cross-module Long ids), repositories with the hot-path
queries and the conditional claim update, state machine classes, FlywaySchemaGuard, and tests that run on BOTH H2 and
MySQL 8.4 (Testcontainers).

Constraints: the schema must match docs/03-database/schema-ddl.md; if you must deviate (e.g. a Hibernate validate
incompatibility), update the doc and record the decision (ADR or implementation-decisions.md). Portable SQL only.
No services/controllers yet.

Finish: run ./mvnw verify and report results (including MySQL IT results); start the local app to confirm seeds;
update phase-status.md, implementation-decisions.md, and any affected database docs; list known limitations.
```
