# Phase 12: Google OAuth and YouTube Channel Integration

## 1. Phase objective
Securely connect one or more YouTube channels via Google OAuth 2.0 (offline access). Store tokens encrypted
(AES-256-GCM with key rotation), refresh them automatically, detect revocation, and show the channel connection
status. This phase uploads nothing.

## 2. Scope
**In:**
- `channel` module (connect flow, callback with `state`, token storage, refresh, revocation handling, disconnect);
- `AesGcmEncryptor` with a key ring;
- `CredentialService`;
- the channel list and detail UI;
- a health indicator;
- the token re-encryption job for key rotation;
- the admin checklist for the Google Cloud setup.

**Out:** uploads (Phase 13).

## 3. Prerequisites
Phase 11. **Admin lead-time tasks done:** a Google Cloud project with the YouTube Data API v3 and YouTube Analytics
API enabled; an OAuth consent screen; OAuth client (web) credentials in env vars; the redirect URI registered
(local and dev). See `google-oauth-integration.md §3`.

## 4. Dependencies
Phases 3 (security) and 11.

## 5. Detailed implementation tasks
1. `AesGcmEncryptor`:
   - key ring from `KIDSKLUB_ENCRYPTION_KEYS` (`kid:base64,...`) and `KIDSKLUB_ENCRYPTION_ACTIVE_KEY`;
   - 12-byte random IV;
   - ciphertext format `v1:{kid}:{base64(iv||ct||tag)}`;
   - AAD = `channel:{publicId}:{tokenType}`;
   - fails fast at startup in `prod` if keys are missing or shorter than 32 bytes;
   - a `local` profile key is generated per run (warns that it is not persistent) unless one is configured.
2. `GoogleOAuthService`:
   - `buildAuthorizationUrl(user)`: `state` = a random 32 bytes, stored server-side in the session with a 10-minute
     expiry and bound to the user; scopes `youtube.upload`, `youtube.readonly`, `yt-analytics.readonly` (plus
     `youtube.force-ssl` only if required for thumbnails or captions; document the decision); `access_type=offline`;
     `prompt=consent`; `include_granted_scopes=true`;
   - `handleCallback(code, state)`: validate `state` (constant-time compare, single use); exchange the code via the
     Google client library; fetch `channels.list(mine=true, part=snippet,contentDetails,status)`; upsert
     `youtube_channel` (status CONNECTED, title, thumbnail URL, uploads playlist id, granted scopes); store the
     encrypted refresh and access tokens and expiry; audit.
   - The refresh token is missing on reconnect: keep the existing one if present, otherwise fail with guidance.
3. `ChannelCredentialProvider.credentialFor(channelId)`: decrypts and refreshes when < 5 min to expiry (with a
   per-channel lock to avoid refresh storms), persists the new access token, and maps `invalid_grant` to channel
   status `REAUTH_REQUIRED` with an alert.
4. `ChannelHealthJob` (ShedLock, every 6 h): a cheap `channels.list` call per channel (1 unit); updates
   `last_verified_at` and the status; warns when the consent screen is in Testing mode (the token is older than 6
   days, from the `GOOGLE_OAUTH_TESTING_MODE=true` env).
5. Disconnect: revoke via `https://oauth2.googleapis.com/revoke`, delete the tokens, status DISCONNECTED, audit.
   Blocked if the channel has SCHEDULED or PUBLISHING items unless forced (ADMIN), which unschedules them.
6. Key rotation: `TokenReEncryptionJob` (manual trigger in admin settings) re-encrypts all tokens with the active key.
   Also documents the runbook in `production-deployment.md` (key rotation section).
7. Channel UI: list (avatar, title, status badge, last verified, quota used today, Phase 13); detail (defaults:
   privacy, category id, made-for-kids default, language, default tags, playlist mapping placeholder for Phase 13);
   connect, reconnect and disconnect buttons (ADMIN only).
8. Security:
   - tokens never appear in logs (Logback mask pattern plus a test);
   - DTOs never contain tokens;
   - CSRF on all POSTs; the callback is GET with state;
   - redirect URIs come from config (exact match).
9. `YouTubeChannelHealthIndicator` (DOWN if any channel needs re-auth; details have no secrets).

## 6. Classes/packages
- `channel.{api.ChannelApi, domain.YoutubeChannel, domain.ChannelCredential, service.GoogleOAuthService, service.ChannelCredentialProvider, service.ChannelService, job.ChannelHealthJob, job.TokenReEncryptionJob, web.ChannelController, web.OAuthCallbackController, integration.google.GoogleClientFactory}`
- `shared.crypto.AesGcmEncryptor`, `shared.crypto.KeyRing`

## 7. Database changes
None expected (V4 channel tables). Add columns only via a new migration with a justification.

## 8. Integration changes
Google OAuth 2.0 and YouTube Data API v3 (`channels.list`). WireMock for tests. Live verification is manual.

## 9. UI changes
Channels list and detail; dashboard channel status card.

## 10. Unit testing requirements
- Encryptor: roundtrip; tamper detection (modified ciphertext or AAD fails); decryption with a non-active key; a
  missing kid fails.
- State: expiry, single use, user binding.
- Refresh threshold; `invalid_grant` mapping.

## 11. Integration testing requirements
- WireMock token endpoint and channels endpoint: full callback flow; tokens persisted encrypted (assert the DB value
  doesn't contain the plaintext); refresh flow; revocation.
- Log capture test: no token strings in logs.
- Security: VIEWER can't connect.

## 12. Documentation updates
`phase-status.md` (integration verification table: OAuth **only after a manual live test**);
`google-oauth-integration.md` (final scopes); `production-deployment.md` (key rotation); `environment-configuration.md`.

## 13. Acceptance criteria
- A real test channel connects on dev (manual, documented with the date).
- Tokens are encrypted at rest.
- Refresh works.
- A revoked token leads to REAUTH_REQUIRED and an alert.

## 14. Completion checklist
- [ ] Encryptor + key ring
- [ ] OAuth service
- [ ] Credential provider
- [ ] Health job
- [ ] Disconnect
- [ ] Re-encryption job
- [ ] UI
- [ ] Log masking
- [ ] Tests
- [ ] Manual live test
- [ ] Docs

## 15. Known limitations
In Testing mode, refresh tokens expire after 7 days. Brand-account channels require selecting the right account
during consent.

---

## Cursor prompt
```text
Implement PHASE 12 (Google OAuth + YouTube channel connection) of Kids Klub Studio.
Read: docs/04-integrations/google-oauth-integration.md (entire), docs/04-integrations/youtube-integration.md §1–§4,
docs/02-architecture/architecture-decisions.md (ADR-011, ADR-012), docs/02-architecture/low-level-design.md §3.16,
docs/02-architecture/diagrams/state-machines.md (channel), docs/07-deployment/environment-configuration.md,
and docs/implementation-prompts/phase-12-youtube-oauth.md. Inspect existing code first.
Implement sections 5–14. Never log, render or return tokens/secrets. Credentials only from env vars. Use WireMock for
tests; do not mark the integration functional until a manual live test succeeds (record date in phase-status.md).
Finish: ./mvnw verify results, manual test instructions/results, update phase-status.md and docs.
```
