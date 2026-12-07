# DEV Environment Setup

Purpose: a shared environment for testing with **real providers** (OpenAI, Google test channel, Spaces `dev/`
prefix) at low spend caps, before production.

## Option A: developer machine with the `dev` profile
- Profile `dev`: H2 file DB (separate `./data-dev`), real OpenAI (daily cap $3), storage local or Spaces
  (`KIDSKLUB_STORAGE_PREFIX=dev`), YouTube OAuth against the **dev GCP project** and a **test channel**.
- Redirect URI: `http://localhost:8080/oauth2/callback/google`.

## Option B: small dev droplet (recommended from Phase 12)
- 1 droplet (2 vCPU/4 GB), `web,worker` roles, H2 or MySQL, Apache + Certbot on `dev-studio.<domain>`.
- Same procedure as [production-deployment.md](production-deployment.md), with these differences:
  - one node;
  - `SPRING_PROFILES_ACTIVE=dev`;
  - basic-auth in front of Apache as an extra layer (optional);
  - spend caps low;
  - `feature.auto-publish` off;
  - YouTube uploads forced to `PRIVATE` (`kidsklub.youtube.force-private=true`).

## `application-dev.yml` key differences

| Setting | dev value |
|---|---|
| `kidsklub.ai.default-provider` | `openai` |
| `kidsklub.ai.spend.daily-cap-usd` | `3.00` |
| `kidsklub.youtube.force-private` | `true` |
| `logging.level.com.kidsklub` | `DEBUG` |
| `spring.h2.console.enabled` | `false` (unless on localhost) |
| `kidsklub.storage.key-prefix` | `dev` |

## Data reset
Dev data may be wiped at any time. Never point dev at the production DB or the production Spaces prefix. The keys are
different and are scoped to the dev bucket or prefix.
