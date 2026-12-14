# Application Flow

## 1. Navigation map (routes)

| Area | Route | Method | Role | Controller |
|---|---|---|---|---|
| Auth | `/login`, `/logout` | GET/POST | public / any | `LoginController`, Spring Security (`LoginAttemptService` before authenticate, ADR-030) |
| Auth (16B) | `/mfa/enrol`, `/mfa/verify` | GET/POST | authenticated | `MfaController` (TOTP required for ADMIN in prod) |
| Dashboard | `/` | GET | any | `DashboardController` |
| Categories | `/categories`, `/categories/new`, `/categories/{id}/edit`, `/categories/{id}/deactivate`, `/categories/{id}/delete` | GET/POST | ADMIN, CONTENT_MANAGER | `CategoryController` |
| Topics | `/topics`, `/topics/new`, `/topics/{id}`, `/topics/{id}/edit`, `/topics/suggest`, `/topics/import` | GET/POST | ADMIN, CONTENT_MANAGER (VIEWER read) | `TopicController` |
| Projects | `/projects`, `/projects/new?topic={id}`, `/projects/{id}`, `/projects/{id}/regenerate` | GET/POST | ADMIN, CONTENT_MANAGER | `ProjectController` |
| Script | `/projects/{id}/script`, `/projects/{id}/script/edit`, `/projects/{id}/script/approve-gate` | GET/POST | … | `ScriptController` |
| Artwork | `/projects/{id}/artwork`, `/projects/{id}/artwork/upload`, `/projects/{id}/artwork/approve-gate`, `/artwork/{id}/svg/{variant}` | GET/POST | … | `ArtworkController` |
| Jobs | `/jobs`, `/jobs/{id}`, `/jobs/{id}/progress` (JSON), `/jobs/{id}/retry`, `/jobs/{id}/cancel` | GET/POST | ADMIN, CONTENT_MANAGER | `JobController` |
| Approvals | `/approvals`, `/approvals/{projectId}`, `/approvals/{projectId}/decision` | GET/POST | ADMIN, REVIEWER | `ApprovalController` |
| Calendar | `/calendar`, `/calendar/events` (JSON), `/calendar/rules`, `/calendar/schedule`, `/calendar/schedule/{id}/cancel` | GET/POST | ADMIN, CONTENT_MANAGER | `CalendarController` |
| Channels | `/channels`, `/channels/connect`, `/oauth2/callback/google`, `/channels/{id}`, `/channels/{id}/disconnect` | GET/POST | ADMIN | `ChannelController`, `YouTubeOAuthController` |
| Analytics | `/analytics`, `/analytics/sync` | GET/POST | any / ADMIN | `AnalyticsController` |
| Library | `/library/templates…`, `/library/voices…`, `/library/audio…` | GET/POST | ADMIN, CONTENT_MANAGER | various |
| Settings | `/settings`, `/settings/ai-providers…`, `/settings/users…`, `/settings/audit` | GET/POST | ADMIN | various |
| Media (dev) | `/media/{token}` | GET | authenticated | `LocalMediaController` |
| Actuator | `/actuator/health` (public, minimal), `/actuator/**` | GET | ADMIN or localhost | Actuator |

All state-changing operations use POST with a CSRF token (PRG pattern: Post → Redirect → Get).

## 2. Primary user journey

```mermaid
flowchart LR
    A[Login] --> B[Dashboard]
    B --> C[Topics]
    C -->|New or AI suggest| D[Topic detail]
    D -->|Create video| E[Project created + job queued]
    E --> F[Job page: live progress]
    F -->|gate?| G[Review script/artwork]
    G --> F
    F -->|QC passed| H[Approvals queue]
    F -->|QC failed| I[Project: QC tab → regenerate]
    I --> F
    H -->|Approve| J[Calendar: assign slot]
    H -->|Request changes| F
    J --> K[Scheduled]
    K -->|lead time| L[Uploading]
    L --> M[Published]
    M --> N[Analytics]
```

## 3. Request handling flow (web)

```mermaid
flowchart TB
    R[HTTP request] --> AP[Apache: TLS, headers] --> SF[Spring Security filters<br/>auth, CSRF, headers, rate limit]
    SF --> C[Controller: bind + @Valid form]
    C -->|errors| V[Re-render view with errors]
    C --> S[Service: @Transactional, @PreAuthorize]
    S --> RP[Repositories]
    S --> AU[Audit]
    S -->|async work| J[JobApi.createJob]
    C --> RD[Redirect + flash toast]
    S -.exception.-> GE[GlobalExceptionHandler → error view]
```
