# UI/UX Design

**Admin shell:** layouts, sidebar chrome, tables, cards, and form primitives come from the **`nimbus-theme`** Maven
dependency ([nimbus-theme-integration.md](nimbus-theme-integration.md), [ADR-031](../02-architecture/architecture-decisions.md#adr-031-nimbus-theme-maven-dependency-for-admin-ui)).
This document defines Kids Klub **branding**, **information architecture**, **screen contents**, and **domain-specific**
fragments (status badges, media previews).

## 1. Design goals
A professional admin console for adults producing kids' content: **clean, colourful accents, calm surfaces**. It is
not a child-facing UI. Priorities are clarity of production status, fast review, and safe actions (confirmations for
destructive or publishing actions).

## 2. Visual system

| Token | Value | Use |
|---|---|---|
| `--kk-primary` | `#6C5CE7` (crayon violet) | Primary buttons, active nav |
| `--kk-secondary` | `#00B894` (mint) | Success, published |
| `--kk-accent-1` | `#FDCB6E` (sunshine) | Highlights, warnings |
| `--kk-accent-2` | `#FF7675` (coral) | Errors, failed |
| `--kk-accent-3` | `#74B9FF` (sky) | Info, in-progress |
| `--kk-surface` | `#F8F9FC` | Page background |
| `--kk-card` | `#FFFFFF` | Cards, radius 14 px, soft shadow |
| `--kk-text` | `#2D3436` | Body text (contrast ≥ 7:1 on white) |
| Fonts (video/Java2D) | **Baloo 2** (headings, 600/700), **Nunito** (body 400/600) | Self-hosted under `fonts/`, OFL |
| Fonts (admin UI) | Nimbus default **Inter**; optional host override in `kidsklub-theme.css` | See [nimbus-theme-integration.md](nimbus-theme-integration.md) |
| Icons | Bootstrap Icons | |
| Motion | Animate.css: `animate__fadeInUp` for cards (once), `animate__pulse` for status badges in progress. Respects `prefers-reduced-motion` | |

Status badge colours:
- QUEUED (grey)
- RUNNING (sky, pulsing)
- AWAITING_INPUT (sunshine)
- SUCCEEDED/APPROVED/PUBLISHED (mint)
- FAILED/QC_FAILED/REJECTED (coral)
- SCHEDULED (violet)

## 3. Layout
```text
┌──────────────────────────────────────────────────────────────────────┐
│ Top bar: logo · global search · job activity indicator · user menu   │
├────────────┬─────────────────────────────────────────────────────────┤
│ Sidebar    │ Breadcrumbs                                              │
│ Dashboard  │ Page title + primary action                              │
│ Content ▸  │ ┌─────────────── content cards / tables ───────────────┐ │
│  Categories│ │                                                      │ │
│  Topics    │ │                                                      │ │
│ Production▸│ └──────────────────────────────────────────────────────┘ │
│  Projects  │                                                          │
│  Jobs      │                                                          │
│  Approvals │                                                          │
│ Publishing▸│                                                          │
│  Calendar  │                                                          │
│  Channels  │                                                          │
│ Analytics  │                                                          │
│ Library ▸  │                                                          │
│  Templates │                                                          │
│  Voices    │                                                          │
│  Audio     │                                                          │
│ Settings ▸ │ Footer: version · environment badge (LOCAL/DEV/PROD)     │
└────────────┴─────────────────────────────────────────────────────────┘
```
Responsive: the sidebar collapses to an offcanvas below 992 px, tables become stacked cards below 576 px, and the
video player is fluid.

## 4. Thymeleaf structure
```text
# From dependency JAR (do not duplicate in this repo):
#   templates/nimbus/layouts/*   app | auth | blank | horizontal | front
#   templates/nimbus/fragments/* navbar, sidebar shell, assets, …
#   templates/nimbus/components/* stat-card, table, form fields, modals, …

templates/
├── fragments/
│   ├── kidsklub-head.html        # extra CSS/JS after Nimbus assets (kidsklub-theme.css)
│   ├── kidsklub-modals.html      # confirmModal with CSRF wrapping nimbus modal component
│   ├── status-badge.html         # VideoJob / VideoProject statuses → Tone via StatusTones + kk colours
│   └── media.html                # videoPlayer(url,poster), artworkPreview(svgUrl), stageGallery(stages)
├── dashboard/index.html          # layout:decorate ~{nimbus/layouts/app}
├── categories/{list,form}.html
├── topics/{list,form,detail,suggestions}.html
├── projects/{list,new,detail}.html     # detail tabs: overview, script, artwork, audio, video, qc, publishing, history
├── jobs/{list,detail}.html
├── approvals/{queue,review}.html
├── calendar/index.html
├── channels/{list,detail}.html
├── analytics/index.html
├── library/{templates,voices,audio}/...
├── settings/{general,ai-providers,users,audit}.html
└── error/{404,403,500}.html
```

## 5. Key screens

| Screen | Contents | Interactions |
|---|---|---|
| Dashboard | 6 KPI cards; "This month's AI cost" card with sparkline; production chart (stacked bar by status, Chart.js); upcoming schedule (next 14 days); recent activity; worker health | Cards link to filtered lists |
| Topics list | Filters (category tree select, status, difficulty, age), search, paginated table, bulk actions | "Suggest topics" modal (AI), CSV import |
| Topic detail | Info, keywords, production history (projects per format) | "Create video" button opens the format/template/voice modal |
| Project detail | Status header with stepper (Script → Artwork → Audio → Video → QC → Approval → Publish); tabs | Regenerate from step (modal), view versions |
| Artwork tab | Inline SVG preview with **play animation** (CSS dashoffset), stage gallery (thumbnails per stage), validation findings | Regenerate, upload SVG, approve gate |
| Job detail | Timeline of steps with durations, attempts, failure reason, progress bar; polling JSON every 3 s | Retry from step, cancel (confirm modal) |
| Login | Branding, username/password, CSRF; **one generic error** for all failures (ADR-030); no "user not found" | Submit (button shows spinner on post) |
| Approval review | Video player, thumbnail variants, metadata preview (exactly as YouTube will receive it), QC report (mandatory failures highlighted), reviewer checklist | Approve / Reject / Request changes |
| Calendar | Month/week grid; slots from rules; scheduled items as coloured chips | Click an empty slot to choose an approved video; drag to reschedule (S) |
| Analytics | Date range, KPIs, views over time (line), category performance (bar), cost per 1k views table; "—" with a tooltip for unavailable metrics | Export CSV (S) |
| Settings → AI providers | Table of configs, "secret configured ✔/✖", test connection | |

## 6. Interaction patterns
- **Forms:** server-side Bean Validation is authoritative. Client-side Bootstrap validation is for UX only. Errors use
  `th:errors` with the `is-invalid` class.
- **Toasts:** flash attributes (`success`, `warning`, `error`) rendered by `notifications.html` and auto-dismissed
  after 5 s (errors persist).
- **Loading indicators:** buttons show a spinner and are disabled on submit (prevents double submit). Long operations
  are always asynchronous jobs.
- **Confirmations:** delete, cancel job, publish now, and disconnect channel all use `confirmModal`.
- **Previews:** video via a presigned URL in a `<video controls preload="metadata">`. SVG artwork is loaded through
  `<img src>` (sanitised SVG served with `Content-Type: image/svg+xml` and a CSP), never inline-injected from
  untrusted data.
- **Accessibility:** semantic landmarks, `aria-live="polite"` for job progress, visible focus outlines, colour plus
  icon for status (not colour alone).

## 7. Static assets
**Nimbus (dependency JAR):** `static/nimbus/css/nimbus.css` and `nimbus.js` — do not edit in Kids Klub.

**Host-only:** `static/css/kidsklub-theme.css` (maps `--nm-*` tokens to §2 `--kk-*` palette), `static/js/` ES modules:
`job-progress.js`, `confirm.js`, `toasts.js`, `calendar.js`, `charts.js`, `artwork-preview.js` (use `Nimbus.charts.create`
for Chart.js where applicable). WebJars: Bootstrap 5.3.8, Bootstrap Icons 1.13.x (aligned with `nimbus-theme`), Animate.css,
Chart.js 4.

CSP (prod): `default-src 'self'; img-src 'self' data: https://*.digitaloceanspaces.com; media-src 'self' https://*.digitaloceanspaces.com; script-src 'self'; style-src 'self' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; frame-ancestors 'none'`.
No inline scripts; nonces are used if one is ever unavoidable.
