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

## To be filled during implementation
- Exact versions of Spring Boot, MapStruct, ShedLock, Bucket4j, JSVG, networknt, Google API clients and AWS SDK
  (Phase 1, 6, 12).
- Hibernate `validate` behaviour for TEXT/LONGTEXT on H2 vs MySQL (Phase 2).
- Measured render benchmarks (Phase 9).
- Resumable-upload crash-resume approach (Phase 13).
- Unschedule approach (Phase 14).
