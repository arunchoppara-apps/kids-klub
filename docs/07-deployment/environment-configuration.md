# Environment Configuration

## 1. Profiles

| Profile | Files loaded | Purpose |
|---|---|---|
| (base) | `application.yml` | Defaults shared by all |
| `local` | `application-local.yml` + optional `.env.local` | Developer machine, H2, mocks |
| `dev` | `application-dev.yml` | Real providers, low caps, test channel |
| `prod` | `application-prod.yml` + `/etc/kidsklub/kidsklub.env` (systemd) + optional `/etc/kidsklub/application-prod.yml` | Production |
| `test` | `src/test/resources/application-test.yml` | Automated tests |

## 2. Environment variables

| Variable | Required in | Secret | Description |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | all | no | `local`, `dev`, `prod` |
| `KIDSKLUB_NODE_ROLES` | all | no | `web,worker` (default), `web`, `worker` |
| `KIDSKLUB_FLYWAY_ENABLED` | prod | no | `true` on web, `false` on worker |
| `KIDSKLUB_PUBLIC_BASE_URL` | dev/prod | no | External URL (OAuth redirect, links) |
| `SERVER_PORT` | prod | no | 8081 web / 8091 worker |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME` | prod | no | MySQL connection |
| `DB_PASSWORD` | prod | **yes** | MySQL password |
| `KIDSKLUB_ENCRYPTION_KEYS` | all (local may use a dev key) | **yes** | `kid:base64key[,kid:base64key]` |
| `KIDSKLUB_ENCRYPTION_ACTIVE_KEY` | all | no | Active key id |
| `KIDSKLUB_BOOTSTRAP_ADMIN_USERNAME` / `_EMAIL` / `_DISPLAY_NAME` / `_PASSWORD` | first start | **yes** (password) | Initial admin creation if no users exist (all four required; `local` profile supplies defaults in `application-local.yml`) |
| `KIDSKLUB_SECURITY_LOGIN_ALLOWED_CIDRS` | prod | no | Comma-separated CIDRs allowed to `POST /login` (empty = all; FR-SEC-09). Prefer Apache `Require ip` when possible |
| `KIDSKLUB_MEDIA_SIGNING_SECRET` | local/dev (local storage) | **yes** | HMAC for `/media/{token}` |
| `OPENAI_API_KEY` | dev/prod | **yes** | Referenced by `ai_provider_configuration.api_key_ref` |
| `KIDSKLUB_AI_DEFAULT_PROVIDER` | optional | no | `mock` / `openai` |
| `GOOGLE_OAUTH_CLIENT_ID` | dev/prod | no (treat as sensitive) | OAuth client |
| `GOOGLE_OAUTH_CLIENT_SECRET` | dev/prod | **yes** | OAuth client secret |
| `KIDSKLUB_STORAGE_PROVIDER` | all | no | `local` / `s3` |
| `KIDSKLUB_STORAGE_PREFIX` | all | no | `local` / `dev` / `prod` |
| `KIDSKLUB_STORAGE_ROOT` | local | no | Local storage root |
| `SPACES_ACCESS_KEY_ID` / `SPACES_SECRET_ACCESS_KEY` | s3 | **yes** (secret) | Spaces keys |
| `KIDSKLUB_FFMPEG_PATH` / `KIDSKLUB_FFPROBE_PATH` | worker | no | Binary paths |
| `KIDSKLUB_WORKER_SCRATCH_DIR` | worker | no | Scratch dir |
| `KIDSKLUB_LIVE_TESTS` | tests only | no | Enables live API tests |

`.env.example` (committed) lists all variables with placeholder values and comments. Real `.env*` files are
git-ignored.

## 3. `application.yml` skeleton (Phase 1 creates it; values grow per phase)
```yaml
spring:
  application.name: kids-klub
  config.import: optional:file:.env.local[.properties]
  jpa.open-in-view: false
  threads.virtual.enabled: false
  servlet.multipart: { max-file-size: 50MB, max-request-size: 60MB }
  thymeleaf.cache: true
server:
  port: ${SERVER_PORT:8080}
  address: ${SERVER_ADDRESS:0.0.0.0}
  forward-headers-strategy: framework
  error: { include-stacktrace: never, include-message: never }
  servlet.session: { timeout: 8h, cookie: { http-only: true, same-site: lax } }
management:
  endpoints.web.exposure.include: health,info,metrics,prometheus
  endpoint.health: { show-details: when-authorized, probes.enabled: true }
kidsklub:
  node.roles: ${KIDSKLUB_NODE_ROLES:web,worker}
  brand: { name: "Kids Klub Studio", channel-brand: "DoodleKlub" }
  worker:
    poll-interval: 5s
    lease-duration: 2m
    permits: { light: 4, heavy: 1, io: 1 }
    min-free-disk: 10GB
    scratch-dir: ${KIDSKLUB_WORKER_SCRATCH_DIR:./scratch}
  retention: { superseded-days: 30, failed-scratch-days: 3, job-days: 180 }
```

## 4. Configuration precedence
1. Environment variables / system properties.
2. `/etc/kidsklub/application-prod.yml` (`spring.config.additional-location`).
3. `application-{profile}.yml`.
4. `application.yml`.
5. **DB `application_configuration`**, for the subset of runtime-editable keys read through `AppSettings`. These
   override YAML defaults for those keys only.

Secrets are only ever resolved from steps 1–2.
