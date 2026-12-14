# Phase 16: Production Deployment (DigitalOcean VPS, Apache, MySQL, Spaces)

## 1. Phase objective
Deploy the platform securely to production on DigitalOcean: a web node and a worker node, MySQL 8, Apache reverse
proxy with TLS (Certbot), systemd services, Spaces storage, backups, monitoring and a repeatable release procedure.
Then run the go-live checklist.

## 2. Scope
**In:**
- infrastructure provisioning steps (documented and scripted where safe: `deploy/` scripts with no secrets);
- systemd units;
- Apache vhost;
- the env file template;
- the release script (artifact upload, symlink switch, restart, health check, rollback);
- backup scripts and cron or timers;
- uptime and log monitoring;
- a load and soak test;
- security hardening verification;
- the go-live checklist.

**Out:** Kubernetes or autoscaling (future).

## 3. Prerequisites
This phase runs in two parts (architecture review):
- **16A, early infrastructure (after Phase 4, about 1.5 days):**
  - provision a **dev/staging** droplet running MySQL 8.4, Apache and TLS;
  - add the `deploy/` scripts, systemd units and the release workflow;
  - deploy the current build with `web,worker` roles and mock providers.

  This gives a real MySQL environment early, and an HTTPS host for the privacy-policy page and OAuth redirect URIs.
  It also enables the real-provider tests that M3 (Phase 11) needs.
- **16B, production go-live (after Phase 14, or the MVP cut line, about 3 days):** production droplets (web and
  worker), Spaces, backups, monitoring, soak test, security verification and the go-live checklist.

Admin prerequisites: a DigitalOcean account; the domain purchased, with DNS managed; Spaces keys; Google OAuth
redirect URIs; an OpenAI production key with spend limits; the YouTube API audit status known (if not approved, go
live with the manual-upload export, ADR-024).

## 4. Dependencies
16A: Phase 4 and `production-deployment.md`. 16B: Phases 11–14 and 16A.

## 5. Detailed implementation tasks
1. `deploy/` directory (committed, **no secrets**):
   - `systemd/kidsklub-web.service` and `kidsklub-worker.service` (User `kidsklub`, `EnvironmentFile`, hardening:
     `NoNewPrivileges`, `ProtectSystem=strict`, `ReadWritePaths`, `PrivateTmp`, `MemoryMax`, restart on failure);
   - `apache/kidsklub.conf` (vhost: ProxyPass to 127.0.0.1:8081, `RequestHeader set X-Forwarded-Proto`, security
     headers, `LimitRequestBody` for uploads, WebSocket not needed, deny `/actuator/*` except health from localhost
     or monitoring IPs);
   - `env/kidsklub.env.example` (all variables with descriptions, no values);
   - `scripts/release.sh` (args: version; download the artifact from GitHub Releases or scp, verify the checksum,
     install to `/opt/kidsklub/releases/{version}`, switch the `current` symlink, restart, poll
     `/actuator/health/readiness`, roll back automatically on failure);
   - `scripts/backup-mysql.sh` (`mysqldump --single-transaction` | gzip | age or gpg encryption, upload to the
     backups bucket, retention 7 daily, 4 weekly, 6 monthly). The backups also need the **encryption key ring**
     (stored separately and offline): restoring the DB without the keys makes all OAuth tokens unusable;
   - `scripts/restore-mysql.sh` (documented, with confirmation prompts).
2. CI: on a tag `v*`, build, test and attach the JAR plus SHA-256 checksum to a GitHub Release. Deployment stays
   manual and approved (a workflow with `environment: production` approval is optional).
3. Provision following `production-deployment.md`:
   - droplets, VPC, firewalls (cloud firewall plus UFW; MySQL reachable only from the worker's VPC IP);
   - MySQL user per app with least privilege (no SUPER); Flyway on web only;
   - Java 21 (Temurin) and FFmpeg (a static build or a distro package, version recorded);
   - fonts present for Java2D (bundled anyway);
   - directories and permissions.
4. TLS: Certbot `--apache` for the domain and www; auto-renew timer verified (`certbot renew --dry-run`); HSTS after
   verification.
5. Spaces: buckets private; CORS only if the browser needs it (presigned GET for video preview: allow the app
   origin); lifecycle rules for `scratch/` and `tmp/`; access key restricted to the buckets if supported.
6. Monitoring:
   - an uptime check on `/actuator/health` (DigitalOcean Uptime or an external service);
   - the DigitalOcean metrics agent with CPU, disk and memory alerts;
   - log rotation (Logback rolling plus journald limits);
   - weekly job-failure digest (in-app or email);
   - optionally Prometheus scraping `/actuator/prometheus` over the VPC.
7. Security verification:
   - `testssl.sh` or SSL Labs score A;
   - security headers (securityheaders.com);
   - no actuator exposure publicly;
   - nmap from outside showing only 22 (restricted), 80 and 443;
   - SSH keys only, fail2ban;
   - unattended-upgrades;
   - the secrets file is mode 0640 owned by root:kidsklub;
   - verify that no secrets appear in logs (grep the log files for key patterns).
7b. Memory budget: apply the web-droplet budget in `production-deployment.md` (`-Xmx1g`, buffer pool 768M, 2 GB
    swap), or use an 8 GB droplet. Check that the worker JVM `-Xmx3g` plus FFmpeg peaks fit in 8 GB during the soak.
7c. **16B only — login hardening for go-live (FR-SEC-08, FR-SEC-09):**
    - Application: Flyway **V10** (`totp_secret_encrypted`, `mfa_enrolled_at`); TOTP enrolment and verification
      (`MfaEnrollmentService`, `MfaVerificationFilter`, `/mfa/enrol`, `/mfa/verify`); prod profile requires MFA for
      every user with role ADMIN; `UserService.resetMfa` for recovery.
    - Infrastructure: document optional Apache `Require ip` for `/login` in `deploy/apache/kidsklub.conf.example`;
      env var `KIDSKLUB_SECURITY_LOGIN_ALLOWED_CIDRS` when not terminating at Apache.
    - Checklist: every ADMIN enrolled before marking go-live complete (AC-17b).
8. Soak test: a production-like run of 10 videos (mock or real providers on a budget cap) on the worker. Record CPU,
   RAM, disk, render times and failures; tune the resource permits and JVM flags (`-XX:MaxRAMPercentage`,
   `-XX:+UseG1GC`).
9. Backup restore drill: restore last night's backup into a scratch DB and run the app against it read-only; record
   RTO and RPO.
10. Go-live checklist (`production-deployment.md §13`): every item ticked, with the date and the person.
11. Coexistence with other apps on the same VPS (if applicable): a separate system user, port and vhost per app;
    resource limits via systemd `MemoryMax` and `CPUQuota`.

## 6. Classes/packages
- **16A:** production config tweaks only (`application-prod.yml`: forward headers strategy `framework`, secure
  cookies, session timeout, Hikari sizing).
- **16B:** MFA package per LLD §3.2 (`MfaEnrollmentService`, `MfaVerificationFilter`, `MfaController`); optional
  `LoginAllowedCidrFilter` if not enforced only at Apache.

## 7. Database changes
**16B:** `V10__user_mfa.sql` on go-live (see `schema-ddl.md`). Otherwise none. The production DB is created manually
with utf8mb4; Flyway runs on web startup.

## 8. Integration changes
Production credentials configured via env. Every integration is live-verified in production (OpenAI small request,
Spaces put and get, Google OAuth connect, private test upload).

## 9. UI changes
None (except an environment banner hidden in prod).

## 10. Unit testing requirements
Config binding tests for the prod profile (required properties missing fails fast).

## 11. Integration testing requirements
Smoke test script (`deploy/scripts/smoke-test.sh`): health, login page, static assets, and an authenticated API ping
using a test account (credentials from the environment).

## 12. Documentation updates
`production-deployment.md` (actual values: droplet sizes, versions); `backup-and-recovery.md` (drill results);
`monitoring.md`; `phase-status.md` (production integration verification table); `current-release.md`.

## 13. Acceptance criteria
- **Milestone M5:** the app is reachable over HTTPS on the production domain.
- A worker renders a video.
- A private test upload succeeds.
- Backups run and a restore was tested.
- The security checklist passes.
- Rollback was tested once.

## 14. Completion checklist
- [ ] deploy/ files
- [ ] Release CI
- [ ] Provisioning
- [ ] TLS
- [ ] Spaces
- [ ] Monitoring
- [ ] Security verification
- [ ] Soak test
- [ ] Restore drill
- [ ] Rollback test
- [ ] Go-live checklist
- [ ] Docs

## 15. Known limitations
Single region. The MySQL instance is self-managed on the web VPS (consider DigitalOcean Managed MySQL later). Manual
deployment approval.

---

## Cursor prompt
```text
Implement PHASE 16<A|B> (16A = early dev/staging infrastructure; 16B = production go-live) of Kids Klub Studio.
State which part you are executing; for 16A do only the dev/staging scope in section 3.
Read: docs/07-deployment/production-deployment.md (entire), docs/07-deployment/environment-configuration.md,
docs/07-deployment/backup-and-recovery.md, docs/07-deployment/monitoring.md, docs/02-architecture/deployment-architecture.md,
docs/04-integrations/digitalocean-storage-integration.md, and docs/implementation-prompts/phase-16-deployment.md.
Inspect the repository first. Create the deploy/ files (systemd, Apache, env example, release/backup/restore/smoke
scripts) and the tag-based release workflow. NEVER commit secrets or real hostnames/IPs that are sensitive; use
placeholders and env vars. Scripts must quote variables and avoid eval. Provide step-by-step operator instructions
for what must be done manually on the servers. Do not claim production is live unless the smoke test was run.
Finish: list of files, operator runbook summary, update phase-status.md and docs.
```
