# User Roles and Use Cases

## 1. Roles

All users are adults operating the studio. There is no public or child-facing access.

| Role | Description | Key permissions |
|---|---|---|
| `ADMIN` | Platform owner | Everything, including users, providers, channels, OAuth, secrets status, feature flags, deletes |
| `CONTENT_MANAGER` | Plans and produces content | Categories, topics, scripts, generation, regeneration, templates, scheduling (not approval of own work if four-eyes enabled) |
| `REVIEWER` | Quality and child-safety gatekeeper | View everything content-related, approve/reject videos, scripts, artwork |
| `VIEWER` | Read-only stakeholder | Dashboards, analytics, read-only lists |

A user may hold several roles. The optional **four-eyes rule** (`kidsklub.approval.four-eyes=true`) stops the user who
triggered a production from approving it.

### Permission matrix (summary)

| Capability | ADMIN | CONTENT_MANAGER | REVIEWER | VIEWER |
|---|:-:|:-:|:-:|:-:|
| View dashboard/analytics | ✔ | ✔ | ✔ | ✔ |
| Manage categories/topics | ✔ | ✔ | – | – |
| Trigger generation / retry / cancel jobs | ✔ | ✔ | – | – |
| Edit scripts/artwork | ✔ | ✔ | – | – |
| Approve/reject videos | ✔ | (✔ if four-eyes off) | ✔ | – |
| Schedule/publish | ✔ | ✔ | – | – |
| Connect YouTube channel | ✔ | – | – | – |
| Provider/system configuration | ✔ | – | – | – |
| User management | ✔ | – | – | – |
| View audit log | ✔ | – | – | – |

## 2. Use cases

### UC-01 Create topic manually
**Actor:** Content manager. **Pre:** active category exists.
1. Opens *Topics → New*, enters title "Cute elephant", picks category *Animals*, difficulty EASY, age 3–5, keywords.
2. The system normalises the title to the key `cute elephant` and checks it against existing keys and fuzzy similarity.
3. On an exact duplicate it rejects the topic with a link to the existing one. On a near duplicate it warns, and the
   manager can confirm.
4. The topic is saved with status `READY` and the action is audited.

### UC-02 Generate AI topic suggestions
1. Manager selects a category and clicks *Suggest topics* (count = 10).
2. The system calls the LLM with the category guidance and the list of existing topic keys to exclude.
3. Suggestions are validated and deduplicated, then shown as a selectable list. The chosen ones are saved with status `IDEA`.

### UC-03 Produce a video (core flow)
1. Manager opens a topic and clicks *Create video*, choosing format SHORT or STANDARD, a template and a voice profile.
2. The system creates a `VideoProject` (DRAFT) and a `VideoJob` (PRODUCTION) with steps, then returns at once.
3. The worker runs the steps: script → artwork plan → drawing stages → voice → audio mix → animation → composition →
   thumbnail → quality validation.
4. The project ends in `PENDING_APPROVAL` if all mandatory checks passed, otherwise in `QC_FAILED`.
5. The manager sees progress live on the job page (polling every 3 s).

**Alternative flows.** If a step fails, it retries with backoff up to its maximum attempts, then the job becomes
`FAILED` and the manager can retry from the failed step. If a gate is enabled (script or artwork review), the job
pauses as `AWAITING_INPUT` until the gate is approved.

### UC-04 Review and approve
1. Reviewer opens *Approvals*, plays the video, inspects thumbnail, metadata, QC report and stage previews.
2. Completes the checklist, then picks one of:
   - **Approve**: the project becomes `APPROVED`.
   - **Reject**: a reason is required and the project becomes `REJECTED`.
   - **Request changes**: choose a step to regenerate from, which spawns a new job version.

### UC-05 Connect YouTube channel
Admin clicks *Connect channel*, consents with Google, and the system stores encrypted tokens and channel details.

### UC-06 Schedule and publish
Manager assigns an approved project to a calendar slot. Before the slot (default 6 h lead time) the publisher uploads
the video as private with `publishAt`, YouTube makes it public at the slot time, and the system records the history.

### UC-07 Retry failed job
Manager opens a failed job, reviews the error, and clicks *Retry from failed step* or *Retry from step X*.

### UC-08 Create compilation
Manager selects five approved standard projects in one category. The system creates a COMPILATION project that reuses
their rendered scene clips, adds transitions and continuous music, and sends the result through QC and approval.

### UC-09 View analytics
Viewer opens *Analytics* to see views and watch time per video, category roll-ups, and cost-per-view.

### UC-10 Configure providers
Admin sets the OpenAI provider (models per capability, secret reference `OPENAI_API_KEY`), tests connectivity, and
enables it.
