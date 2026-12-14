# Phase 3: Admin Authentication, Security and UI Framework

## 1. Phase objective
Secure the application (form login, RBAC, CSRF, headers, **login brute-force protection** per ADR-030, audit) and build
the reusable admin UI by integrating the **`nimbus-theme`** Maven library (layouts, components, base CSS/JS) plus
Kids Klub navigation, branding, and domain fragments used by all later screens ([nimbus-theme-integration.md](../05-design/nimbus-theme-integration.md), ADR-031).

## 2. Scope
**In:**
- `security` module: users, roles, login, user admin;
- `audit` module: AuditApi and audit log viewer;
- `settings` module basics: `AppSettings`, `FeatureFlags`, `SecretResolver`, settings page shell;
- `shared.crypto` (AES-GCM encryptor + key ring, needed later for tokens; implemented and tested now);
- `SecretMaskingConverter` for logs;
- `GlobalExceptionHandler` and error pages;
- the UI layout and fragments;
- static assets.

**Out:** business screens beyond users, settings and audit; **TOTP MFA** (Phase 16B, FR-SEC-08); optional login IP
allowlist at Apache (documented in Phase 16B, FR-SEC-09).

## 3. Prerequisites
Phase 2 (`app_user`, `audit_log`, `application_configuration` tables).

## 4. Dependencies
Phase 2.

## 5. Detailed implementation tasks
1. Add the dependencies `spring-boot-starter-security`, `thymeleaf-extras-springsecurity6`, Bucket4j, and
   **`com.admintheme:nimbus-theme`** (`0.1.0-SNAPSHOT`). Install the JAR first: `..\admin-theme\nimbus-theme` →
   `..\mvnw.cmd install`. Pin Bootstrap / Bootstrap Icons WebJar versions to match `nimbus-theme` (see integration doc).
2. `SecurityConfig`:
   - form login at `/login` (custom page), logout POST;
   - CSRF on;
   - session fixation protection, and a maximum of 3 sessions per user;
   - headers: CSP from `ui-ux-design.md §7`, frame-options DENY, HSTS in prod, referrer policy;
   - URL rules per `application-flow.md §1`;
   - `/actuator/health` permitAll (minimal details); other actuator endpoints require ADMIN;
   - `/h2-console/**` only in the `local` profile, for ADMIN, with frame-options SAMEORIGIN for that path only;
   - optional `LoginAllowedCidrFilter` when `kidsklub.security.login-allowed-cidrs` is non-empty (no-op by default);
   - `@EnableMethodSecurity`.
3. `JpaUserDetailsService`, `PasswordConfig` (DelegatingPasswordEncoder, bcrypt strength 12), and `AdminBootstrapper`.
   The bootstrapper creates an admin from env vars when the user table is empty, and fails startup in prod if the
   vars are missing. Reject login when `locked_until > now` (same generic error as bad password).
4. **`LoginAttemptService` and handlers (ADR-030, FR-SEC-06):**
   - `SecurityProperties` / `kidsklub.security.lockout.*` defaults: IP cap **30** POST `/login` / **15 min**; per
     **(username, IP)** cap **5** failures / **15 min**; per **username** cap **10** failures / **15 min** → set
     `locked_until = now + 15 min` (use DB time or app clock consistently with `JpaUserDetailsService`).
   - **Progressive delay** before credential check: `min(2^(n-1), 8)` seconds from consecutive failures for that username.
   - **`LoginAuthenticationFailureHandler`:** increment counters, apply lock when thresholds hit, audit
     `LOGIN_FAILURE` and `LOGIN_LOCKOUT` (IP in details JSON masked/truncated); redirect with flash *"Invalid username
     or password."* only — never distinguish unknown user, bad password, disabled or locked.
   - **Success handler:** clear per-username and per-(username,IP) buckets; audit `LOGIN_SUCCESS`; update `last_login_at`.
   - **HTTP 429** or equivalent when the IP bucket is exhausted (generic message).
5. User management (ADMIN): list, create, edit roles, enable or disable, reset password, **`unlock` (clears
   `locked_until`, audits `LOGIN_UNLOCK`)**, show lockout expiry on the user form. Rules: password ≥ 12 chars;
   an admin cannot disable themselves; at least one active ADMIN must remain. Users can change their own password
   (FR-SEC-03).
6. `AuditApi`/`DefaultAuditService` (REQUIRES_NEW, masks details), an audit log page (filters: actor, action,
   entity, date; paginated).
7. `settings`:
   - `AppSettings` (YAML defaults plus DB overrides, cached with a 30 s TTL and evicted on save);
   - `FeatureFlags`;
   - `SecretResolver` (env/Environment lookup, `isConfigured`, never logs);
   - a validator that rejects secret-like keys;
   - `SettingsController`, a general page listing editable configs and secrets status (✔/✖).
8. `shared.crypto`: `EncryptionKeyRing` (parses `KIDSKLUB_ENCRYPTION_KEYS`) and `AesGcmEncryptor`, with the
   ADR-025 format `v1:{kid}:{base64(iv‖ct‖tag)}` and a **caller-supplied AAD** (`encrypt(plaintext, aad)` and
   `decrypt(value, aad)`). There's no JPA converter.
   A local profile dev key is allowed only in `application-local.yml` with an obvious name (`k-local-dev`).
9. `SecretMaskingConverter`: a Logback converter that masks `sk-[A-Za-z0-9_-]{10,}`, `ya29\.[\w-]+`, `1//[\w-]+`,
   `Bearer \S+`, and `password=\S+`. Register it in `logback-spring.xml`.
10. `GlobalExceptionHandler` and error templates 403, 404 and 500 (with an error reference id; no stack traces).
11. UI framework (**Nimbus** + Kids Klub):
    - `@SpringBootApplication` scans `com.admintheme.nimbus` (or equivalent import of `NimbusModelAdvice`).
    - `dashboard.nav.KidsKlubNavigation` implements `NavigationRegistry` (role-aware items per `ui-ux-design.md §3`).
    - Pages use `layout:decorate="~{nimbus/layouts/app}"` or `auth`; compose `nimbus/components/*` fragments.
    - Host fragments: `kidsklub-head.html`, `kidsklub-modals.html` (CSRF confirm), `status-badge.html`, `media.html`.
    - `static/css/kidsklub-theme.css` — map Nimbus tokens to `ui-ux-design.md §2`; do not copy `templates/nimbus/`.
    - `static/js/{toasts,confirm,forms}.js` (ES modules, no inline JS).
    - Video fonts (Baloo 2, Nunito) under `fonts/` for Java2D; admin UI follows Nimbus unless overridden in host CSS.
    - **Login page:** `nimbus/layouts/auth`, single generic error (ADR-030).
12. Replace the Phase 1 placeholder home with a dashboard shell (`/`) showing empty Nimbus stat cards (real data in Phase 4).

## 6. Classes/packages
- `security.{config.SecurityConfig, config.SecurityProperties, service.JpaUserDetailsService, service.UserService, service.LoginAttemptService, service.AdminBootstrapper, web.LoginAuthenticationFailureHandler, web.LoginAuthenticationSuccessHandler, web.LoginController, web.UserAdminController, web.UserForm, web.PasswordChangeForm, filter.LoginAllowedCidrFilter}` (CIDR filter optional)
- `audit.{api.AuditApi, api.AuditEvent, service.DefaultAuditService, web.AuditLogController}`
- `settings.{api.AppSettings, api.FeatureFlags, api.SecretResolver, service.*, web.SettingsController}`
- `shared.crypto.*`, `shared.logging.SecretMaskingConverter`, `shared.web.GlobalExceptionHandler`, `dashboard.web.DashboardController` (shell), `dashboard.nav.KidsKlubNavigation`

## 7. Database changes
None expected. If needed, add `V9__...` (for example an index on `app_user.enabled`). MFA columns come in **V10** (Phase
16B).

## 8. Integration changes
None.

## 9. UI changes
Login page, layout, sidebar, dashboard shell, users (with unlock), settings, audit pages, error pages.

## 10. Unit testing requirements
`LoginAttemptService`: per-IP cap; per-(username,IP) cap; per-username lock sets `locked_until`; progressive delay cap;
success clears counters. Password policy (≥ 12 chars). AesGcmEncryptor round trip, tamper detection (tag failure) and key
rotation; SecretMaskingConverter patterns; AppSettings override precedence; secret-key validator.

## 11. Integration testing requirements
- MockMvc security matrix: for each route group × role (anonymous, VIEWER, REVIEWER, CONTENT_MANAGER, ADMIN), check
  the expected status (302 to login, 403, or 200). Use a parameterised test.
- A POST without CSRF returns 403.
- **Login:** unknown username and wrong password return the **same** flash/body text; after 10 failures for one username
  (spread across two mocked IPs), `locked_until` is set; locked user gets the same generic message; ADMIN unlock clears it.
- Error page has no stack trace.
- Canary test: configure a fake `OPENAI_API_KEY=sk-canary...`, trigger logging, and assert the canary value is absent
  from captured logs and HTML.
- Bootstrapper creates an admin once.

## 12. Documentation updates
`phase-status.md`. Update the `ui-ux-design.md` fragment list if it changed. `implementation-decisions.md`
(Bucket4j version, CSP specifics, lockout defaults).

## 13. Acceptance criteria
- Every page except `/login` and `/actuator/health` requires authentication.
- Role restrictions are enforced (tests).
- Login lockout matches ADR-030; generic errors only (AC-17a).
- Audit records login success, failure, lockout and admin unlock.
- The UI framework renders responsively at 360 px, 768 px and 1280 px (manual check, with screenshots in the PR).

## 14. Completion checklist
- [ ] Security config
- [ ] Users/roles + bootstrap
- [ ] Lockout + audit (ADR-030)
- [ ] Settings/flags/secrets
- [ ] Crypto
- [ ] Log masking
- [ ] Error handling
- [ ] Layout + fragments + assets
- [ ] Tests
- [ ] Docs

## 15. Known limitations
Lockout buckets are in-memory (single web node; shared store in Phase 17). **MFA is mandatory for ADMIN in prod at
go-live (Phase 16B).** Dashboard cards are empty. Lockout does not stop an attacker with a **stolen valid password**
(R25 — MFA addresses that for admins).

---

## Cursor prompt
```text
Implement PHASE 3 (Admin authentication, security and UI framework) of Kids Klub Studio.

Read first: docs/02-architecture/architecture-decisions.md (ADR-011, 017, 019, 020, 030), docs/02-architecture/low-level-design.md
(§3.1–3.4), docs/05-design/ui-ux-design.md, docs/05-design/application-flow.md, docs/01-requirements/user-roles-and-use-cases.md,
docs/01-requirements/functional-requirements.md (FR-SEC-06/07), docs/07-deployment/production-deployment.md §13 (security checklist),
docs/04-integrations/google-oauth-integration.md §8 (encryption), and docs/implementation-prompts/phase-03-security-ui.md.
Inspect existing code (Phases 1–2) first.

Implement sections 5–14 of the phase file: Spring Security form login + RBAC + CSRF + headers + ADR-030 lockout, admin
bootstrap from env vars, user management (including unlock), AuditApi + audit viewer, settings (AppSettings, FeatureFlags,
SecretResolver), AES-GCM encryptor with key ring, log secret masking, GlobalExceptionHandler + error pages, and the reusable
Thymeleaf layout/fragments/design system with a dashboard shell.

Constraints: no inline scripts (CSP), th:text only for dynamic data, secrets only from env, method security on services,
small cohesive classes. Do not implement MFA yet (Phase 16B). Do not implement business modules yet.

Finish: run ./mvnw verify and report; manually verify login and responsive layout (describe results); update
phase-status.md and affected docs; list known limitations.
```