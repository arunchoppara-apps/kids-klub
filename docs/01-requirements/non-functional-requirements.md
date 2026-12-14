# Non-Functional Requirements

| ID | Category | Requirement | Verification |
|---|---|---|---|
| NFR-01 | Performance | Admin pages render server-side in < 500 ms p95 (excluding preview media) on a 2 vCPU/4 GB VPS | Load test, Actuator metrics |
| NFR-02 | Performance | Render throughput: one 60 s Short ≤ 3 min render time on 4 vCPU worker; one 6 min standard ≤ 15 min | Render benchmark test |
| NFR-03 | Scalability | Workers scale horizontally (N worker nodes share the DB queue) without code change | Multi-worker integration test |
| NFR-04 | Resource safety | Per-node concurrency limits per step type; refuse to claim render steps when free disk < configured threshold (default 10 GB) or heap > 85 % | Unit + integration tests |
| NFR-05 | Reliability | Jobs resume after restart; stale leases recovered within 2× lease duration | Restart test |
| NFR-06 | Reliability | Each step idempotent: re-execution yields the same artefact keys, so nothing is duplicated and AI is not paid twice | Retry tests |
| NFR-07 | Availability | Single-region; target 99.5 % monthly for admin UI. Video production can tolerate hours of downtime | Uptime monitor |
| NFR-08 | Security | OWASP ASVS L2-aligned controls (see [security checklist](../07-deployment/production-deployment.md#13-production-security-checklist)) | Security tests, checklist |
| NFR-09 | Security | OAuth tokens encrypted at rest (AES-256-GCM); secrets only in env/secret files | Code review, test |
| NFR-09a | Security | Admin passwords: bcrypt cost 12; minimum length 12; lockout limits online guessing; MFA for ADMIN in prod (FR-SEC-08) | Phase 3 + 16B tests |
| NFR-10 | Privacy | No personal data of children collected or stored; admin user PII minimal (name, email) | Review |
| NFR-11 | Compliance | Every upload sets `selfDeclaredMadeForKids` explicitly; AI voice disclosure included | QC check |
| NFR-12 | Maintainability | Modular monolith; module boundaries enforced by ArchUnit tests; classes ≤ ~300 lines guideline | CI |
| NFR-13 | Maintainability | Unit test line coverage ≥ 70 % for service layer; all external adapters have contract tests | JaCoCo |
| NFR-14 | Portability | Runs on Windows (dev) and Ubuntu 24.04 LTS (prod); paths via `java.nio.file` only | CI matrix (optional) |
| NFR-15 | Portability | Flyway migrations pass on H2 (local/dev) **and** MySQL 8 (Testcontainers in CI) | CI |
| NFR-16 | Observability | Structured JSON logs in prod with `jobId`, `stepId`, `projectId`, `traceId` MDC fields; Actuator health/metrics | Log review |
| NFR-17 | Cost control | Per-day AI spend cap (configurable); generation blocked with clear message when exceeded | Unit test |
| NFR-18 | Usability | Responsive admin UI (≥ 360 px wide); WCAG 2.1 AA colour contrast for UI chrome | Manual + Lighthouse |
| NFR-19 | Time | All DB timestamps UTC (`DATETIME(6)`, Java `Instant`); scheduling uses IANA zone per channel | Tests across DST |
| NFR-20 | Internationalisation | UI strings in message bundles; content language field on scripts/voices (English MVP) | Review |
| NFR-21 | Data retention | Temp work dirs deleted after job completion (configurable retention for failures: 3 days); superseded asset versions retained 30 days then purged (configurable) | Cleanup job test |
| NFR-22 | Backup | Daily DB backup, RPO ≤ 24 h, RTO ≤ 4 h; object storage versioned/replicated per policy | Restore drill |
