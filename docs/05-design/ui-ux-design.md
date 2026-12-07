# UI/UX Design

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
| Fonts | **Baloo 2** (headings, 600/700), **Nunito** (body 400/600) | Self-hosted, OFL |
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
templates/
├── layout/main.html              # Layout Dialect decorator: head, topbar, sidebar, content, footer, toasts
├── layout/auth.html              # login page layout
├── fragments/
│   ├── header.html               # topbar
│   ├── sidebar.html              # role-aware nav (sec:authorize)
│   ├── footer.html
│   ├── breadcrumbs.html          # th:fragment="breadcrumbs(items)"
│   ├── notifications.html        # flash → toast container
│   ├── modals.html               # confirmModal(id, title, body, actionUrl, method) with CSRF
│   ├── pagination.html           # pagination(page, baseUrl, params)
│   ├── forms.html                # input(field,label,type,help), select(...), textarea(...), errors
│   ├── status-badge.html         # badge(status)
│   ├── media.html                # videoPlayer(url,poster), artworkPreview(svgUrl), stageGallery(stages)
│   └── empty-state.html
├── dashboard/index.html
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
`static/css/app.css` (design tokens and components), `static/js/` (ES modules: `job-progress.js`, `confirm.js`,
`toasts.js`, `calendar.js`, `charts.js`, `artwork-preview.js`). WebJars: Bootstrap 5.3, Bootstrap Icons, Animate.css
4, Chart.js 4.

CSP (prod): `default-src 'self'; img-src 'self' data: https://*.digitaloceanspaces.com; media-src 'self' https://*.digitaloceanspaces.com; script-src 'self'; style-src 'self'; frame-ancestors 'none'`.
No inline scripts; nonces are used if one is ever unavoidable.
