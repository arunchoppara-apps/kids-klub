# Phase 12: Google OAuth and YouTube Channel Integration

> Revised by the architecture review (2026-12-07):
> - aligned with LLD §3.17: the code lives in the `publishing` module, with no separate `channel` module;
> - scopes per ADR-023;
> - encrypted value format and AAD per ADR-025.

## 1. Phase objective
Securely connect one or more YouTube channels via Google OAuth 2.0 (offline access). Store tokens encrypted
(AES-256-GCM with key rotation), refresh them automatically, detect revocation, and show the channel connection
status. This phase uploads nothing.

## 2. Scope
**In:**
- the `publishing` module's channel part: `YouTubeOAuthController` (connect and callback with `state`),
  `GoogleCredentialStore`, `YouTubeClientFactory`, `ChannelController`, `ChannelHealthJob`, `TokenReEncryptionJob`;
- verification of `shared.crypto.AesGcmEncryptor` and `EncryptionKeyRing` (built in Phase 3);
- the channel UI;
- a health indicator;
- the admin checklist for the Google Cloud setup.

**Out:** uploads (Phase 13).

## 3. Prerequisites
Phase 11.

**Admin tasks done:**
- a Google Cloud project with YouTube Data API v3 and YouTube Analytics API enabled;
- an OAuth consent screen, **set to *In production*** (ADR-023), to avoid the 7-day refresh-token expiry of Testing
  mode;
- OAuth web client credentials in env vars;
- redirect URIs registered for local and dev;
- see `google-oauth-integration.md §3–§5`.

## 4. Dependencies
Phases 3 (security) and 11.

## 5. Detailed implementation tasks
1. `AesGcmEncryptor` and `EncryptionKeyRing` **already exist from Phase 3**. Verify them, and extend them only if
   needed to meet these requirements (ADR-011, ADR-025):
   - the key ring comes from `KIDSKLUB_ENCRYPTION_KEYS` (`kid:base64,...`) and `KIDSKLUB_ENCRYPTION_ACTIVE_KEY`;
   - 12-byte random IV, 128-bit tag;
   - value format `v1:{kid}:{base64(iv‖ciphertext‖tag)}`;
   - AAD is passed by the caller, for example `oauth_credential:{channelPublicId}:refresh_token`;
   - fails fast at startup in `prod` if the keys are missing or not exactly 32 bytes;
   - in the `local` profile, a key is generated per run with a WARN (tokens won't survive restarts) unless one is
     configured;
   - no JPA converter: encryption happens explicitly in `GoogleCredentialStore`.
2. `YouTubeOAuthController`:
   - `GET /channels/connect` (ADMIN) generates `state` (32 random bytes, base64url), stores it in the HTTP session
     with the user and a 10-minute expiry, and redirects to Google with:
     - the scopes `youtube.upload`, `youtube.force-ssl` and `yt-analytics.readonly`;
     - `access_type=offline`, `prompt=consent`, `include_granted_scopes=true`;
   - `GET /oauth2/callback/google`:
     - validate `state` (constant-time comparison, single use, same user);
     - handle `error=access_denied` gracefully;
     - exchange the code (google-oauth-client);
     - verify that the granted scopes include all required scopes, otherwise show an error;
     - call `channels.list(mine=true, part=snippet,contentDetails,status)`;
     - upsert `youtube_channel` (`connection_status=CONNECTED`, title, handle, thumbnail URL,
       `uploads_playlist_id`, `connected_by`, `connected_at`);
     - upsert `oauth_credential` (encrypted tokens, `key_id`, scopes, expiry);
     - audit.
   - If the token response omits the refresh token (a reconnect), keep the existing one if present, otherwise fail
     with guidance ("remove app access in the Google account, then reconnect").
3. `GoogleCredentialStore.credentialFor(channelId)`:
   - decrypts the tokens, and refreshes when the token expires in less than 5 minutes, under a per-channel
     `ReentrantLock` plus the optimistic `version` on `oauth_credential`;
   - persists the new access token;
   - `invalid_grant` sets `REAUTH_REQUIRED`, audits, raises an alert (derived, ADR-029) and throws
     `ChannelReauthRequiredException` (non-retryable);
   - builds the Google `Credential` objects in memory per call, and never caches the plaintext beyond that call.
4. `YouTubeClientFactory`: builds `YouTube` and `YouTubeAnalytics` clients per channel, with timeouts and a
   backoff handler (`youtube-integration.md §8.1`).
5. `ChannelHealthJob` (web role, ShedLock, every 6 h):
   - `channels.list(mine)` per CONNECTED channel (1 unit), updating `last_verified_at`;
   - auth failures set `REAUTH_REQUIRED`.
6. Disconnect (ADMIN):
   - revoke via `https://oauth2.googleapis.com/revoke`, delete the `oauth_credential` row, set the status to
     `DISCONNECTED`, and audit;
   - blocked while the channel has active schedules or PUBLISH jobs, unless forced, in which case it cancels them
     with an audit entry.
7. `TokenReEncryptionJob` (manual ADMIN action): re-encrypts rows whose `key_id` isn't the active key, and reports
   counts. Document the runbook in `production-deployment.md` (key rotation).
8. `ChannelController` and UI:
   - list (avatar, title, status badge, last verified);
   - detail with the defaults: privacy, category id, made-for-kids default, language, time zone, upload lead time,
     auto-publish flag;
   - connect, reconnect and disconnect buttons (ADMIN only).
9. Security:
   - tokens never appear in logs (`SecretMaskingConverter` patterns for `ya29.` and `1//`, plus a log-capture test);
   - DTOs never carry tokens;
   - CSRF on all POSTs;
   - redirect URIs come only from config.
10. `YouTubeChannelHealthIndicator`: reports DOWN when any channel is `REAUTH_REQUIRED`. The details contain no
    secrets.

## 6. Classes/packages
- `publishing.{web.YouTubeOAuthController, web.ChannelController, service.GoogleCredentialStore, service.ChannelService, integration.YouTubeClientFactory, job.ChannelHealthJob, job.TokenReEncryptionJob, domain.YouTubeChannel, domain.OAuthCredential}`
- `shared.crypto.{AesGcmEncryptor, EncryptionKeyRing}`

## 7. Database changes
None (V4 already includes `last_verified_at` and `uploads_playlist_id`, added by the review).

## 8. Integration changes
Google OAuth 2.0 and YouTube Data API v3 (`channels.list`). WireMock for tests. Live verification is manual.

## 9. UI changes
Channels list and detail; dashboard channel status card.

## 10. Unit testing requirements
- Encryptor:
  - roundtrip;
  - tampered ciphertext, or a different AAD, fails;
  - decrypting with a non-active key works;
  - an unknown kid fails;
  - a malformed format fails.
- State: expiry, single use, user binding.
- Refresh threshold; `invalid_grant` mapping; missing scopes are rejected.

## 11. Integration testing requirements
- WireMock token, channels and revoke endpoints:
  - full callback flow;
  - the stored DB values never contain the plaintext token;
  - refresh flow, including concurrent refresh from two threads producing one refresh call;
  - revocation.
- Log-capture test: no token strings appear in the logs.
- Security: VIEWER and CONTENT_MANAGER can't connect or disconnect.

## 12. Documentation updates
- `phase-status.md`: in the integration verification table, mark OAuth as verified **only after a manual live test**,
  with the date.
- `google-oauth-integration.md`; `production-deployment.md` (key rotation); `environment-configuration.md`.

## 13. Acceptance criteria
- A real test channel connects on dev (manual, documented with the date).
- Tokens are encrypted at rest with row-bound AAD.
- Refresh works.
- Revocation leads to REAUTH_REQUIRED and an alert.

## 14. Completion checklist
- [ ] Encryptor + key ring
- [ ] Connect/callback
- [ ] Credential store + refresh
- [ ] Client factory
- [ ] Health job
- [ ] Disconnect
- [ ] Re-encryption job
- [ ] UI
- [ ] Log masking
- [ ] Tests
- [ ] Manual live test
- [ ] Docs

## 15. Known limitations
An unverified *In production* app shows a warning screen during consent. Brand-account channels require choosing
the right account during consent. Refresh tokens can still be revoked by the user or by Google.

---

## Cursor prompt
```text
Implement PHASE 12 (Google OAuth + YouTube channel connection) of Kids Klub Studio.
Read: docs/architecture-review.md, docs/04-integrations/google-oauth-integration.md (entire),
docs/04-integrations/youtube-integration.md §1–§8.1, docs/02-architecture/architecture-decisions.md (ADR-011, 012, 023, 025),
docs/02-architecture/low-level-design.md §3.1 (crypto) and §3.17, docs/02-architecture/diagrams/state-machines.md (channel),
docs/07-deployment/environment-configuration.md, and docs/implementation-prompts/phase-12-youtube-oauth.md.
Inspect existing code first. Code lives in the existing `publishing` module (no new `channel` module).
Implement sections 5–14. Never log, render or return tokens/secrets. Credentials only from env vars. Use WireMock for
tests; do not mark the integration functional until a manual live test succeeds (record the date in phase-status.md).
Finish: ./mvnw verify results, manual test instructions/results, update phase-status.md and docs.
```
