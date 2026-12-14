# Functional Requirements

Requirement IDs: `FR-<module>-<nn>`. Priority: **M** = MVP (must), **S** = should (MVP if time allows), **F** = future.
The *Phase* column maps each requirement to its [implementation phase](../06-implementation/implementation-roadmap.md).

## FR-DSH: Dashboard (Module 1)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-DSH-01 | Show KPI cards: total topics, generated artworks, generated videos, pending approval, published, failed jobs | M | 4 (cards), 11/13 (live data) |
| FR-DSH-02 | Show upcoming publishing schedule (next 14 days) | M | 14 |
| FR-DSH-03 | Show recent activity feed (from audit log) | M | 4 ✅ |
| FR-DSH-04 | Show generation statistics chart (videos per week by format/status) | S | 11 |
| FR-DSH-05 | Show AI API usage and estimated cost (current month, per provider, per video) | M | 5 |
| FR-DSH-06 | Show worker health (active jobs, queue depth, disk free) | S | 9 |

## FR-CAT: Category management (Module 2)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-CAT-01 | CRUD categories with name, slug, description, icon, display order | M | 4 ✅ |
| FR-CAT-02 | Parent–child hierarchy (max depth 3), cycle prevention | M | 4 ✅ |
| FR-CAT-03 | Category-specific prompt guidance (appended to AI prompts) | M | 4 ✅ |
| FR-CAT-04 | Default video template per category and per format | M | 10 |
| FR-CAT-05 | Activate/deactivate; inactive categories excluded from generation and auto-scheduling | M | 4 ✅ |
| FR-CAT-06 | Delete only if no topics; otherwise deactivate (soft delete) | M | 4 ✅ |
| FR-CAT-07 | Category content type (DRAWING, COLOURING, CRAFT, ALPHABET, NUMBER) | M (field), F (non-drawing pipelines) | 4 ✅ |

## FR-TOP: Topic management (Module 3)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-TOP-01 | Create topics manually (title, category, difficulty, age group, keywords, notes) | M | 4 ✅ |
| FR-TOP-02 | AI topic suggestions for a category (N suggestions, excludes existing topics) | M | 5 |
| FR-TOP-03 | Difficulty: EASY, MEDIUM, HARD; Age group: 3–5, 6–8, 9–12 | M | 4 ✅ |
| FR-TOP-04 | Keywords (many per topic, normalised lowercase) | M | 4 ✅ |
| FR-TOP-05 | Topic status: IDEA → READY → IN_PRODUCTION → PRODUCED → PUBLISHED; ARCHIVED | M | 4 ✅ |
| FR-TOP-06 | Duplicate prevention: normalised key unique per category; fuzzy similarity warning ≥ 0.85 | M | 4 ✅ |
| FR-TOP-07 | History: list all projects/videos produced from a topic, per format | M | 4 (view), 9 (data) |
| FR-TOP-08 | Search, filter (category, status, difficulty), paginate | M | 4 ✅ |
| FR-TOP-09 | Bulk import topics from CSV | S | 4 ✅ |

## FR-SCR: Content and script generation (Module 4)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-SCR-01 | Generate structured lesson script (JSON schema) per topic + format | M | 5 |
| FR-SCR-02 | Script contains: learning objective, intro, ordered scenes, drawing stages per scene, narration per scene, outro | M | 5 |
| FR-SCR-03 | Each scene declares target duration; each stage declares relative weight | M | 5 |
| FR-SCR-04 | Generate YouTube title (≤ 100 chars), description (≤ 5000 bytes), tags (≤ 500 chars total), hashtags | M | 5 |
| FR-SCR-05 | Generate thumbnail concept (headline text ≤ 4 words, composition notes) | M | 5 |
| FR-SCR-06 | Validate AI output: JSON schema, length limits, banned-content list, scene count bounds, reading-level heuristic | M | 5 |
| FR-SCR-07 | Store raw response, parsed script, prompt template version, model, and usage | M | 5 |
| FR-SCR-08 | Manual edit of script with version history (new version, never overwrite) | M | 5 |
| FR-SCR-09 | Optional "script review" gate before artwork generation (feature flag) | S | 5 |

## FR-ART: Artwork generation (Module 5)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-ART-01 | Generate **vector drawing plan** (JSON primitives → SVG) per script; see [ADR-005](../02-architecture/architecture-decisions.md#adr-005-artwork-strategy-hybrid-structured-vector-drawing-plan) | M | 6 |
| FR-ART-02 | Outline (line-art) and coloured variants derived from one plan, which keeps stages consistent | M | 6 |
| FR-ART-03 | Intermediate stages are cumulative subsets of the same plan | M | 7 |
| FR-ART-04 | Drawing styles: SIMPLE_CARTOON (MVP), KAWAII, BOLD_OUTLINE (template-driven style rules) | M (1 style), S (others) | 6 |
| FR-ART-05 | Store prompts, model, seed, validation report, and provenance for every artwork version | M | 6 |
| FR-ART-06 | Regenerate artwork (new version; previous retained) | M | 6 |
| FR-ART-07 | Optional raster reference/hero image via image provider (thumbnail background) | S | 6/10 |
| FR-ART-08 | "Artwork review" gate (feature flag, **default ON**, per the architecture review / ADR-026) | **M** | 6 |
| FR-ART-09 | Upload a hand-made SVG to replace generated artwork (validated + sanitised) | **M** (primary fallback, per the review) | 6 |
| FR-ART-10 | *(review)* Generate N candidate plans per topic; advisory vision-model ranking; the reviewer picks one | M | 6 |
| FR-ART-11 | *(review)* Topics too complex for the shape-first grammar are flagged (HARD), and the system recommends an SVG upload | S | 6 |

## FR-ANI: Drawing animation (Module 6)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-ANI-01 | Progressive stroke drawing (partial path rendering by arc length) | M | 7 |
| FR-ANI-02 | Stroke-by-stroke ordering defined by plan (stage → stroke order) | M | 7 |
| FR-ANI-03 | Shape rendering (circle, ellipse, rect, polygon, path) | M | 7 |
| FR-ANI-04 | Colour-fill animation (fade, radial wipe, brush wipe) | M (fade, wipe) | 7 |
| FR-ANI-05 | Stage transitions (hold, highlight new strokes in accent colour) | M | 7 |
| FR-ANI-06 | Timing derived from narration duration and stage weights | M | 7/8 |
| FR-ANI-07 | Configurable background (paper texture, solid colour) and canvas dimensions | M | 7 |
| FR-ANI-08 | Browser preview (SVG + CSS stroke-dashoffset) and rendered preview clip (MP4) | M | 7 |
| FR-ANI-09 | Optional pencil/hand cursor sprite following the stroke tip | S | 7 |

## FR-AUD: Audio and voiceover (Module 7)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-AUD-01 | TTS narration per scene via provider abstraction | M | 8 |
| FR-AUD-02 | Voice profiles: provider, voice id, speed, tone instructions, language | M | 8 |
| FR-AUD-03 | Measure per-scene audio duration (FFprobe) and feed timing | M | 8 |
| FR-AUD-04 | Concatenate narration with configurable gaps | M | 8 |
| FR-AUD-05 | Background music library with licence metadata (source, licence, attribution text, proof file) | M | 8 |
| FR-AUD-06 | Sound effects (pencil scribble, pop, sparkle) with licence metadata | S | 8 |
| FR-AUD-07 | Ducking music under narration; loudness normalisation (EBU R128, target −14 LUFS integrated, configurable) | M | 8 |
| FR-AUD-08 | Audio preview in UI | M | 8 |
| FR-AUD-09 | AI-voice disclosure line automatically appended to description | M | 8/13 |

## FR-VID: Video generation (Module 8)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-VID-01 | Render Short (1080×1920) and Standard (1920×1080), H.264 + AAC, MP4, `+faststart` | M | 9 |
| FR-VID-02 | Compilation of approved projects with transitions + continuous music | S | 10 |
| FR-VID-03 | Templates: intro, outro, logo watermark, fonts, colours, text-overlay styles, transitions | M | 10 |
| FR-VID-04 | Text overlays (step number, step title) | M | 9 |
| FR-VID-05 | Scene transitions (crossfade, slide) via FFmpeg `xfade` | M | 9 |
| FR-VID-06 | Rendered video preview (HTML5 player, signed URL) | M | 9 |
| FR-VID-07 | Regenerate video (from any step forward; reuse completed upstream artefacts) | M | 9 |
| FR-VID-08 | All encoding settings come from template/config, never hard-coded | M | 9 |
| FR-VID-09 | FFprobe verification of output properties | M | 9/11 |
| FR-VID-10 | *(review)* Captions (SRT from narration timings) uploaded to YouTube; improves accessibility and reach | S | 17 |
| FR-VID-11 | *(review)* Artefact retention: intermediate assets (scene clips, narration WAVs) of superseded versions purged after N days (config); final, approved assets retained | M | 9/16B |

## FR-THM: Thumbnail generation (Module 9)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-THM-01 | Generate 1280×720 JPEG (< 2 MB) from final artwork + template + headline | M | 10 |
| FR-THM-02 | Thumbnail templates (layout, font, colours, badge) | M | 10 |
| FR-THM-03 | Multiple variants (A/B candidates), choose one | S | 10 |
| FR-THM-04 | Preview + approve thumbnail as part of video approval | M | 11 |

## FR-QC: Quality control (Module 10)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-QC-01 | Check resolution, codec, pixel format, frame rate against template | M | 11 |
| FR-QC-02 | Check duration within format bounds | M | 11 |
| FR-QC-03 | Check audio stream presence and loudness range | M | 11 |
| FR-QC-04 | Detect black/blank frames (`blackdetect`) and frozen segments (`freezedetect`) beyond thresholds | M | 11 |
| FR-QC-05 | Detect silence where narration is expected (`silencedetect`) | M | 11 |
| FR-QC-06 | Validate scene sequence and count vs script | M | 11 |
| FR-QC-07 | Validate metadata presence/limits (title, description, tags, thumbnail, made-for-kids flag) | M | 11 |
| FR-QC-08 | Checks have severity MANDATORY or ADVISORY; any failed MANDATORY check blocks approval and publishing | M | 11 |
| FR-QC-09 | Manual approval workflow: approve / reject with reason / request regeneration of step | M | 11 |
| FR-QC-10 | Reviewer checklist (child-safety, accuracy, audio, visuals) recorded with decision | M | 11 |
| FR-QC-11 | *(review)* The reviewer approves the exact publish metadata. It's frozen on approval, and changing it requires re-approval (ADR-027) | M | 11 |

## FR-YT: YouTube integration (Module 11)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-YT-01 | Connect channel via Google OAuth 2.0 (offline access) | M | 12 |
| FR-YT-02 | Encrypted token storage, automatic access-token refresh, revocation detection | M | 12 |
| FR-YT-03 | Resumable upload with progress tracking and retry | M | 13 |
| FR-YT-04 | Set snippet (title, description, tags, category, language) and status (privacy, publishAt, selfDeclaredMadeForKids, containsSyntheticMedia) | M | 13 |
| FR-YT-05 | Thumbnail upload (best-effort for Shorts) | M | 13 |
| FR-YT-06 | Scheduled publishing via `status.publishAt` (private until publish time) | M | 13 |
| FR-YT-07 | Publishing history, YouTube video ID tracking, status sync | M | 13 |
| FR-YT-08 | Quota accounting (estimated units/day) and upload blocking near quota | M | 13 |
| FR-YT-09 | Multiple channels | F (schema ready in MVP) | 17 |
| FR-YT-10 | *(review)* Crash-safe upload: no duplicate YouTube video on retry or restart (ADR-022) | M | 13 |
| FR-YT-11 | *(review)* Manual-upload export package plus linking a manually uploaded video id (fallback while the API audit is pending) | M | 13 |
| FR-YT-12 | *(review)* Public and scheduled API publishing enabled only when `youtube.api-audited=true` | M | 13/14 |
| FR-YT-13 | Playlist assignment per category | F (deferred by the review) | 17 |

## FR-CAL: Content calendar (Module 12)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-CAL-01 | Recurring publishing rules per channel (e.g., Shorts daily 16:00, Standard Sat 10:00) in channel time zone | M | 14 |
| FR-CAL-02 | Calendar view (month/week) of scheduled/published items | M | 14 |
| FR-CAL-03 | Manual scheduling of an approved video to a slot | M | 14 |
| FR-CAL-04 | Auto-fill slots from approved backlog (category rotation) | S | 14 |
| FR-CAL-05 | Duplicate prevention: one video per slot; one active schedule per video | M | 14 |
| FR-CAL-06 | DST-safe time handling (store UTC + zone id) | M | 14 |

## FR-ANL: Analytics (Module 13)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-ANL-01 | Daily sync of per-video views, watch time, average view duration, likes | M | 15 |
| FR-ANL-02 | Channel subscribers gained/lost | M | 15 |
| FR-ANL-03 | Audience retention curve where accessible | S | 15 |
| FR-ANL-04 | Impressions / CTR where accessible (marked UNAVAILABLE otherwise) | S | 15 |
| FR-ANL-05 | Category and format performance roll-ups | M | 15 |
| FR-ANL-06 | Production cost per video vs. performance | M | 15 |
| FR-ANL-07 | Metrics distinguish `null`/UNAVAILABLE from zero | M | 15 |

## FR-CFG: System configuration (Module 14)

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-CFG-01 | AI provider configs (type, base URL, models per capability, secret reference, enabled) | M | 5 |
| FR-CFG-02 | Voice, video, storage, scheduler, YouTube settings editable in UI (non-secret) | M | 4+ |
| FR-CFG-03 | FFmpeg/FFprobe paths configurable + health check | M | 7 |
| FR-CFG-04 | Secrets never stored in plain configuration tables; UI shows only "configured/not configured" | M | 3+ |
| FR-CFG-05 | Feature flags (gates, auto-publish, raster artwork, compilation) | M | 4 ✅ |

## FR-SEC / FR-AUD-LOG: Cross-cutting

| ID | Requirement | Pri | Phase |
|---|---|---|---|
| FR-SEC-01 | Form login, roles ADMIN, CONTENT_MANAGER, REVIEWER, VIEWER | M | 3 |
| FR-SEC-02 | User management (ADMIN only) | M | 3 |
| FR-SEC-03 | *(review)* Self-service password change, and admin-initiated password reset (temporary password with forced change; no email flow in MVP) | M | 3 |
| FR-SEC-04 | *(review)* Encryption key rotation with re-encryption job and runbook | M | 12 |
| FR-SEC-05 | *(review)* Public privacy-policy and terms pages (static, on the brand domain), required by Google OAuth and the YouTube audit | M | 16A |
| FR-SEC-06 | Brute-force protection on `/login`: per-IP request cap, per-username failure counter across all IPs, account `locked_until`, progressive delay before checking credentials, **same generic error** for bad password / unknown user / locked account (no username enumeration) | M | 3 |
| FR-SEC-07 | ADMIN can clear `locked_until`, view lockout status on the user record; lockouts are audited (`LOGIN_LOCKOUT`, `LOGIN_UNLOCK`) | M | 3 |
| FR-SEC-08 | TOTP MFA (RFC 6238) **required for users with role ADMIN** in production before go-live; enrolment and recovery (admin clears MFA secret to force re-enrol) | M | 16B |
| FR-SEC-09 | Optional login IP allowlist documented and configurable at Apache (`Require ip …`) or `kidsklub.security.login-allowed-cidrs` filter; recommended for internet-facing production | S | 16B |
| FR-LOG-01 | Audit log for logins, config changes, approvals, publishing, deletions, OAuth connect/disconnect | M | 3+ |
| FR-JOB-01 | Job list with status, progress, step timeline, logs, retry, cancel | M | 5 |
