# Scope and Exclusions

## In scope: MVP (Release 1.0, phases 1–16)

- Single-tenant admin web application (Thymeleaf), roles, audit log.
- Category tree and topic management with duplicate prevention and AI suggestions.
- AI-generated lesson scripts (structured JSON) for SHORT and STANDARD formats.
- **Vector drawing-plan artwork** in one style (SIMPLE_CARTOON), outline and colour, stage subsets.
- Java2D drawing-animation engine (progressive strokes, fills, stage transitions).
- OpenAI TTS narration with voice profiles, licensed music library, ducking, loudness normalisation.
- FFmpeg rendering for Shorts (1080×1920) and Standard (1920×1080), templates with intro, outro and watermark.
- Thumbnails (template-based, from vector artwork).
- Automated QC and mandatory human approval.
- One connected YouTube channel (schema supports many), resumable upload, scheduling, history.
- Content calendar with recurring rules.
- Daily analytics sync (Analytics API metrics that are accessible).
- Local filesystem storage (dev) and DigitalOcean Spaces (prod).
- Deployment to DigitalOcean (web VPS + worker VPS), Apache, Certbot, systemd, MySQL, backups.

## In scope: "Should" (MVP if time allows)
Compilation videos, thumbnail A/B variants, sound effects, raster hero images, CSV topic import, script and artwork
review gates, pencil cursor sprite.

## Out of scope for MVP (future, see [future-enhancements.md](../08-product-roadmap/future-enhancements.md))

- Multiple channels active at once in the UI, and multi-tenancy or SaaS.
- Languages other than English for narration (the schema carries a `language` field).
- Non-drawing content pipelines (crafts, worksheets, PDFs).
- Public website, Android app, user-generated requests.
- Other social platforms (TikTok, Instagram).
- Message broker or Redis queue.
- AI performance optimisation (title testing, auto-topic selection by analytics).
- Live captions/subtitles (`.srt` from script timing is a *should* candidate in Phase 17).

## Explicit exclusions (will not do)

- **No child accounts, no child data, no comments moderation for children.**
- **No auto-publishing that bypasses failed mandatory QC.** No auto-publishing at all unless an admin enables the
  per-channel flag.
- **No claim that vector plans faithfully reproduce a raster AI image.** Raster images are optional references only.
- **No use of copyrighted characters** (Disney, Pokémon and similar). Prompts and validators block known franchise
  names, and the "Cartoon Characters" category means *original* characters.
- **No scraping** of other channels' content.
- No storage of video binaries in the database.
