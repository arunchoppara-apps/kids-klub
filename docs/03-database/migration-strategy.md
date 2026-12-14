# Migration Strategy (Flyway)

## 1. Layout

```text
src/main/resources/db/
├── migration/                     # all environments
│   ├── V1__core_admin.sql
│   ├── V2__ai.sql
│   ├── V3__catalog_templates_audio_library.sql
│   ├── V4__channels.sql
│   ├── V5__projects_content.sql
│   ├── V6__jobs_assets_quality.sql
│   ├── V7__publishing_calendar_analytics.sql
│   ├── V8__reference_data.sql     # production-safe reference data (default templates, voice profiles, configs, prompt template v1 placeholders)
│   └── V9__...                    # later phases
├── vendor/                        # only if ever required: {vendor} placeholder → h2/ or mysql/
└── seed/
    └── local/
        └── R__local_seed_data.sql # repeatable; local/dev only (categories, topics, demo users excluded)
```

`spring.flyway.locations`:
- local/dev: `classpath:db/migration,classpath:db/seed/local`
- prod: `classpath:db/migration`
- If vendor scripts are introduced: `classpath:db/migration,classpath:db/vendor/{vendor}`

## 2. Rules

1. **Never edit an applied versioned migration.** Fix forward with a new `V`. (`spring.flyway.validate-on-migrate=true`.)
2. One logical change per migration. Name it `V<n>__<verb>_<object>.sql`, for example `V12__add_caption_to_video_asset.sql`.
3. Use only the portable SQL subset defined in [schema-ddl.md](schema-ddl.md). Every new migration must pass on **H2
   and MySQL** in CI:
   - `FlywayMigrationH2Test` (`@DataJpaTest` with the H2 profile)
   - `FlywayMigrationMySqlIT` (Testcontainers `mysql:8.4`, runs all migrations plus `ddl-auto=validate`)
4. Destructive changes (drop or rename a column) take **two releases**: (a) add the new column, dual-write, and
   backfill; (b) drop the old column in a later release after verification.
5. Large backfills run as Java migrations (`db.migration.V15__Backfill...` implementing `JavaMigration`) or as
   application jobs, not as long single-statement updates.
6. Migrations run **only on the web node** at startup (`KIDSKLUB_FLYWAY_ENABLED=false` on workers).
   `FlywaySchemaGuard` on workers checks that `flyway_schema_history` is at least the expected version and refuses to
   start otherwise.
7. Production: back up before deploying a release that contains migrations (`scripts/pre-deploy-backup.sh`).
8. `spring.flyway.baseline-on-migrate=false`. The schema is created from V1.
9. **Rolling deploys use expand/contract.** The web node migrates first, and workers on the previous build keep
   running against the new schema until they're redeployed. Every migration must therefore be backward compatible
   with the previous release: add columns as nullable or with defaults, and remove only in a later release (rule 4).
   Deploy order: web (migrate), then workers.
10. Until Phase 2 applies V1–V8 for the first time, the DDL in [schema-ddl.md](schema-ddl.md) is a design reference
    and may be edited in place (as the [architecture review](../architecture-review.md) did). After that, rule 1
    applies.
9. `spring.flyway.clean-disabled=true` in every environment except tests.

## 3. Reference vs seed data

| Data | Where | Environments |
|---|---|---|
| Default video templates (Short, Standard, Compilation) | `V8__reference_data.sql` | all |
| Default voice profile (OpenAI `coral`, plus a mock voice) | V8 | all |
| Default AI provider configs (OpenAI text/image/speech with `api_key_ref=OPENAI_API_KEY`, `enabled=false` in prod until configured; mock providers) | V8 | all |
| Default application configuration + feature flags | V8 | all |
| Sample categories and topics | `R__local_seed_data.sql` | local/dev |
| Admin user | **not** in SQL. Created by `AdminBootstrapper` from env vars | all |
| Prompt templates | Seeded by `PromptTemplateSeeder` from classpath at startup (version-aware) | all |

See [seed-data.md](seed-data.md) for the contents.

## 4. Rollback

Flyway Community has no automatic undo. The rollback procedure is:
1. Stop the app.
2. Restore the pre-deploy backup, *or* apply a hand-written forward fix.
3. Deploy the previous JAR.

Hence: back up before every migration release, and prefer additive migrations.
