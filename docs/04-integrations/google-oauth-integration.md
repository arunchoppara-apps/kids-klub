# Google OAuth 2.0 Integration (Channel Authorisation and Token Lifecycle)

> Status: **Designed, not implemented** (Phase 12). Admin login to Kids Klub Studio is **not** Google-based. OAuth
> is used only to authorise the application to act on a YouTube channel.

## 1. Overview
- Flow: authorisation code flow for a confidential web-server client, with `access_type=offline` to obtain a
  **refresh token**.
- The consenting Google account must own or manage the target YouTube channel (or brand account).

## 2. Architecture
```mermaid
sequenceDiagram
    participant A as Admin (browser)
    participant C as YouTubeOAuthController
    participant G as Google OAuth
    participant S as GoogleCredentialStore
    participant Y as YouTube Data API
    A->>C: GET /channels/connect
    C->>C: state = random 32B, store in session (+ nonce, expires 10 min)
    C-->>A: 302 to accounts.google.com/o/oauth2/v2/auth?client_id&redirect_uri&response_type=code&scope&access_type=offline&prompt=consent&include_granted_scopes=true&state
    A->>G: consent
    G-->>A: 302 /oauth2/callback/google?code&state
    A->>C: callback
    C->>C: verify state (constant-time) & session, single use
    C->>G: POST oauth2.googleapis.com/token (code, client_secret)
    G-->>C: access_token, refresh_token, expires_in, scope
    C->>Y: channels.list(part=snippet,mine=true)
    C->>S: save(channel, encrypted tokens, scopes)
    C-->>A: redirect /channels with success toast (audited)
```

## 3. Prerequisites
A Google account with access to the channel, a Google Cloud project, and an HTTPS domain for the production redirect
URI.

## 4. Account setup (Google Cloud)
1. console.cloud.google.com → create the project **kidsklub-prod** (and **kidsklub-dev**).
2. **APIs & Services → Library**: enable **YouTube Data API v3** and **YouTube Analytics API**.
3. **OAuth consent screen** (Google Auth Platform → Branding/Audience/Data access):
   - User type **External** (unless you use Google Workspace and only internal accounts manage the channel).
   - App name, support email, logo, **app domain**, privacy policy URL and terms URL (required for verification;
     host them on the brand website).
   - Scopes (ADR-023): `https://www.googleapis.com/auth/youtube.upload`,
     `https://www.googleapis.com/auth/youtube.force-ssl` (needed for `videos.update` reschedules and playlists; it
     also covers reads) and `https://www.googleapis.com/auth/yt-analytics.readonly`.
   - Test users: add the channel owner's account while in Testing.
4. **Publishing status:** in *Testing*, refresh tokens for external apps **expire after 7 days**.
   - Switch to *In production* as soon as end-to-end testing begins (ADR-023).
   - An unverified production app shows an "unverified app" warning and is limited to 100 users. That is acceptable
     when only the channel owner connects.
   - YouTube scopes are *sensitive*. Pursue **Google verification** (allow several weeks), but keep it off the
     critical path, and verify the current policy at the time.

## 5. API setup: OAuth client
**Credentials → Create credentials → OAuth client ID → Web application**:
- Authorised redirect URIs:
  - `http://localhost:8080/oauth2/callback/google` (local)
  - `https://studio.<your-domain>/oauth2/callback/google` (prod)
- Download the client id and secret. Store them as `GOOGLE_OAUTH_CLIENT_ID` and `GOOGLE_OAUTH_CLIENT_SECRET` in the
  env file.

## 6. Authentication and token lifecycle

| Token | Lifetime | Storage | Handling |
|---|---|---|---|
| Authorisation code | ~minutes, single use | never stored | exchanged immediately |
| Access token | ~1 hour (`expires_in`) | `oauth_credential.access_token_enc` | Refreshed when `expires_at - 5 min < now`, or on a 401 |
| Refresh token | Long-lived until revoked; 7 days in Testing status; invalidated after 6 months unused, or if the user changes their password (with Gmail scopes) | `refresh_token_enc` | Used to refresh. On `invalid_grant` → channel `REAUTH_REQUIRED` |

Google may not return a new refresh token on later consents; `prompt=consent` forces it. Keep the existing one if
the response omits it.

**Refresh concurrency:** refresh happens under a per-channel lock: optimistic `version` on `oauth_credential`, plus
a JVM `ReentrantLock` keyed by channel. This stops two threads from refreshing at once and overwriting each other.

**Revocation (disconnect):** `POST https://oauth2.googleapis.com/revoke?token={refresh_token}`, then delete the
`oauth_credential` row, set the channel `DISCONNECTED`, and audit.

## 7. Configuration
```yaml
kidsklub:
  youtube:
    oauth:
      client-id-ref: GOOGLE_OAUTH_CLIENT_ID
      client-secret-ref: GOOGLE_OAUTH_CLIENT_SECRET
      redirect-uri: ${KIDSKLUB_PUBLIC_BASE_URL}/oauth2/callback/google
      scopes:
        - https://www.googleapis.com/auth/youtube.upload
        - https://www.googleapis.com/auth/youtube.force-ssl
        - https://www.googleapis.com/auth/yt-analytics.readonly
```

## 8. Java implementation (token encryption)
```java
@Component
public class AesGcmEncryptor {
    private static final int IV_LEN = 12, TAG_BITS = 128;
    private final EncryptionKeyRing keys;              // from KIDSKLUB_ENCRYPTION_KEYS / ACTIVE_KEY
    private final SecureRandom random = new SecureRandom();

    /** @param aad binds ciphertext to its row/column, e.g. "oauth_credential:{channelPublicId}:refresh_token" (ADR-025) */
    public String encrypt(String plaintext, String aad) {
        var key = keys.active();
        byte[] iv = new byte[IV_LEN]; random.nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key.secretKey(), new GCMParameterSpec(TAG_BITS, iv));
        c.updateAAD(aad.getBytes(UTF_8));
        byte[] ct = c.doFinal(plaintext.getBytes(UTF_8));          // ct includes the 16-byte tag
        return "v1:" + key.id() + ":" + Base64.getEncoder().encodeToString(concat(iv, ct));
    }
    public String decrypt(String value, String aad) { /* parse v1:{kid}:{b64}, look up key by kid, split iv|ct, verify tag with aad */ }
}
```
Key generation: `openssl rand -base64 32`. Env format:
`KIDSKLUB_ENCRYPTION_KEYS=k2026a:BASE64KEY`, `KIDSKLUB_ENCRYPTION_ACTIVE_KEY=k2026a`.
Rotation: add the new key, switch the active key, then run `TokenReEncryptionJob` (ADMIN action), and remove the
old key after verification.

The Google client's `Credential` objects are built in memory from decrypted values for each call and are never
cached beyond the request.

## 9. Request/response examples
Token exchange:
```http
POST https://oauth2.googleapis.com/token
Content-Type: application/x-www-form-urlencoded

code=4/0Ab...&client_id=...apps.googleusercontent.com&client_secret=***&redirect_uri=https%3A%2F%2Fstudio.example.com%2Foauth2%2Fcallback%2Fgoogle&grant_type=authorization_code
```
```json
{"access_token":"ya29.a0...","expires_in":3599,"refresh_token":"1//0g...","scope":"https://www.googleapis.com/auth/youtube.upload https://www.googleapis.com/auth/youtube.force-ssl https://www.googleapis.com/auth/yt-analytics.readonly","token_type":"Bearer"}
```
Refresh: `grant_type=refresh_token&refresh_token=...&client_id&client_secret`.

## 10. Error handling

| Error | Meaning | Action |
|---|---|---|
| `error=access_denied` on callback | User declined | Toast "authorisation cancelled" |
| state mismatch or missing | CSRF or expired | 400 page, audit as FAILURE |
| `invalid_grant` on exchange | Code reused or expired | Ask the user to retry |
| `invalid_grant` on refresh | Revoked or expired refresh token | `REAUTH_REQUIRED`, pause the channel's publish jobs (QUEUED, not failed), alert |
| Missing scopes in the response | User unticked scopes (granular consent) | Show the missing scopes; request again |
| `redirect_uri_mismatch` | Console config | Fix the URIs in the console |

## 11. Testing
- Unit: state generation and verification, encryption round trip, key rotation, and expiry computation.
- Integration: WireMock imitating the token endpoint (exchange, refresh, `invalid_grant`); MockMvc for the callback
  controller (state checks).
- Manual: a real dev project with a test channel (see the [phase 12 prompt](../implementation-prompts/phase-12-youtube-oauth.md)).

## 12. Deployment
The production redirect URI must exactly match `https://studio.<domain>/oauth2/callback/google`. Apache forwards
`X-Forwarded-Proto` so that Spring generates https URLs (`server.forward-headers-strategy=framework`).

## 13. Security considerations
- Request the minimal scopes.
- Use the `state` parameter (CSRF protection).
- Tokens are encrypted at rest and never logged (the masking converter matches `ya29.` and `1//` patterns).
- The client secret is kept in env only.
- Only ADMIN can connect a channel, and that action is audited.
- Add the session cookie attribute `SameSite=Lax`, which is required for the top-level redirect back from Google.

## 14. Troubleshooting

| Symptom | Fix |
|---|---|
| Refresh token missing | Use `access_type=offline` and `prompt=consent`; revoke the app in Google Account → Security → Third-party access, then reconnect |
| Tokens die after 7 days | The app is still in Testing; publish it to production |
| "This app isn't verified" screen | Expected before verification; test users can proceed via "Advanced" |
| Wrong channel connected | The account owns several channels or brand accounts; choose the correct channel in Google's account picker |
