# Phase 3: Admin Authentication, Security and UI Framework

## 1. Phase objective
Secure the application (form login, RBAC, CSRF, headers, lockout, audit) and build the reusable Thymeleaf and
Bootstrap admin UI framework (layout, fragments, design system) used by all later screens.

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

**Out:** business screens beyond users, settings and audit.

## 3. Prerequisites
Phase 2 (`app_user`, `audit_log`, `application_configuration` tables).

## 4. Dependencies
Phase 2.

## 5. Detailed implementation tasks
1. Add the dependencies `spring-boot-starter-security`, `thymeleaf-extras-springsecurity6` and Bucket4j.
2. `SecurityConfig`:
   - form login at `/login` (custom page), logout POST;
   - CSRF on;
   - session fixation protection, and a maximum of 3 sessions per user;
   - headers: CSP from `ui-ux-design.md §7`, frame-options DENY, HSTS in prod, referrer policy;
   - URL rules per `application-flow.md §1`;
   - `/actuator/health` permitAll (minimal details); other actuator endpoints require ADMIN;
   - `/h2-console/**` only in the `local` profile, for ADMIN, with frame-options SAMEORIGIN for that path only;
   - `@EnableMethodSecurity`.
3. `JpaUserDetailsService`, `PasswordConfig` (DelegatingPasswordEncoder, bcrypt strength 12), and `AdminBootstrapper`.
   The bootstrapper creates an admin from env vars when the user table is empty, and fails startup in prod if the
   vars are missing.
4. `LoginAttemptService` (Bucket4j keyed by username plus IP; after 5 failures in 15 minutes, set `locked_until`) and
   an authentication event listener that audits success and failure.
5. User management (ADMIN): list, create, edit roles, enable or disable, reset password. Rules: password ≥ 12 chars;
   an admin cannot disable themselves; at least one active ADMIN must remain. Users can change their own password.
6. `AuditApi`/`DefaultAuditService` (REQUIRES_NEW, masks details), an audit log page (filters: actor, action,
   entity, date; paginated).
7. `settings`:
   - `AppSettings` (YAML defaults plus DB overrides, cached with a 30 s TTL and evicted on save);
   - `FeatureFlags`;
   - `SecretResolver` (env/Environment lookup, `isConfigured`, never logs);
   - a validator that rejects secret-like keys;
   - `SettingsController`, a general page listing editable configs and secrets status (✔/✖).
8. `shared.crypto`: `EncryptionKeyRing` (parses `KIDSKLUB_ENCRYPTION_KEYS`), `AesGcmEncryptor`, `EncryptedValue`.
   A local profile dev key is allowed only in `application-local.yml` with an obvious name (`k-local-dev`).
9. `SecretMaskingConverter`: a Logback converter that masks `sk-[A-Za-z0-9_-]{10,}`, `ya29\.[\w-]+`, `1//[\w-]+`,
   `Bearer \S+`, and `password=\S+`. Register it in `logback-spring.xml`.
10. `GlobalExceptionHandler` and error templates 403, 404 and 500 (with an error reference id; no stack traces).
11. UI framework:
    - `layout/main.html` (Layout Dialect), `layout/auth.html`;
    - fragments: header, sidebar (role-aware), footer (version and environment badge), breadcrumbs, notifications
      (toasts), modals (`confirmModal` with CSRF), pagination, forms (input, select, textarea with errors),
      status-badge, empty-state, media placeholders;
    - `static/css/app.css` with the design tokens from `ui-ux-design.md §2`;
    - `static/js/{toasts,confirm,forms}.js` (ES modules, no inline JS);
    - fonts (Baloo 2, Nunito) in `static/fonts` with `OFL.txt`.
12. Replace the Phase 1 placeholder home with a dashboard shell (`/`) showing empty KPI cards (real data in Phase 4).

## 6. Classes/packages
- `security.{config.SecurityConfig, service.JpaUserDetailsService, service.UserService, service.LoginAttemptService, service.AdminBootstrapper, web.LoginController, web.UserAdminController, web.UserForm, web.PasswordChangeForm}`
- `audit.{api.AuditApi, api.AuditEvent, service.DefaultAuditService, web.AuditLogController}`
- `settings.{api.AppSettings, api.FeatureFlags, api.SecretResolver, service.*, web.SettingsController}`
- `shared.crypto.*`, `shared.logging.SecretMaskingConverter`, `shared.web.GlobalExceptionHandler`, `dashboard.web.DashboardController` (shell)

## 7. Database changes
None expected. If needed, add `V9__...` (for example an index on `app_user.enabled`).

## 8. Integration changes
None.

## 9. UI changes
Login page, layout, sidebar, dashboard shell, users, settings, audit pages, error pages.

## 10. Unit testing requirements
LoginAttemptService lockout; password policy; AesGcmEncryptor round trip, tamper detection (tag failure) and key
rotation; SecretMaskingConverter patterns; AppSettings override precedence; secret-key validator.

## 11. Integration testing requirements
- MockMvc security matrix: for each route group × role (anonymous, VIEWER, REVIEWER, CONTENT_MANAGER, ADMIN), check
  the expected status (302 to login, 403, or 200). Use a parameterised test.
- A POST without CSRF returns 403.
- Error page has no stack trace.
- Canary test: configure a fake `OPENAI_API_KEY=sk-canary...`, trigger logging, and assert the canary value is absent
  from captured logs and HTML.
- Bootstrapper creates an admin once.

## 12. Documentation updates
`phase-status.md`. Update the `ui-ux-design.md` fragment list if it changed. `implementation-decisions.md`
(Bucket4j version, CSP specifics).

## 13. Acceptance criteria
- Every page except `/login` and `/actuator/health` requires authentication.
- Role restrictions are enforced (tests).
- Login lockout works.
- Audit records login success and failure.
- The UI framework renders responsively at 360 px, 768 px and 1280 px (manual check, with screenshots in the PR).

## 14. Completion checklist
- [ ] Security config
- [ ] Users/roles + bootstrap
- [ ] Lockout + audit
- [ ] Settings/flags/secrets
- [ ] Crypto
- [ ] Log masking
- [ ] Error handling
- [ ] Layout + fragments + assets
- [ ] Tests
- [ ] Docs

## 15. Known limitations
Rate limiting is in-memory (single web node). No MFA (Phase 17 candidate). Dashboard cards are empty.

---

## Cursor prompt
```text
Implement PHASE 3 (Admin authentication, security and UI framework) of Kids Klub Studio.

Read first: docs/02-architecture/architecture-decisions.md (ADR-011, 017, 019, 020), docs/02-architecture/low-level-design.md
(§3.1–3.4), docs/05-design/ui-ux-design.md, docs/05-design/application-flow.md, docs/01-requirements/user-roles-and-use-cases.md,
docs/07-deployment/production-deployment.md §13 (security checklist), docs/04-integrations/google-oauth-integration.md §8 (encryption),
and docs/implementation-prompts/phase-03-security-ui.md. Inspect existing code (Phases 1–2) first.

Implement sections 5–14 of the phase file: Spring Security form login + RBAC + CSRF + headers + lockout, admin
bootstrap from env vars, user management, AuditApi + audit viewer, settings (AppSettings, FeatureFlags, SecretResolver),
AES-GCM encryptor with key ring, log secret masking, GlobalExceptionHandler + error pages, and the reusable Thymeleaf
layout/fragments/design system with a dashboard shell.

Constraints: no inline scripts (CSP), th:text only for dynamic data, secrets only from env, method security on services,
small cohesive classes. Do not implement business modules yet.

Finish: run ./mvnw verify and report; manually verify login and responsive layout (describe results); update
phase-status.md and affected docs; list known limitations.
```
