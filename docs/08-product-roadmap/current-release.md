# Current Release: MVP 1.0

**Goal:** a single operator can reliably produce, review and schedule original drawing-tutorial Shorts and standard
videos to one YouTube channel, with full cost and quality visibility.

## MVP feature list (must)
- Admin console: auth, roles, audit, settings, feature flags.
- Categories (hierarchical) and topics with duplicate prevention; AI topic suggestions.
- AI lesson scripts and YouTube metadata (structured, validated, versioned).
- Vector drawing-plan artwork (one style), stages, SVG previews.
- Java2D drawing animation: progressive strokes, fills, stage highlights.
- OpenAI TTS narration, licensed music, ducking, loudness normalisation.
- FFmpeg rendering of Shorts and Standard videos with templates, intro, outro, watermark and overlays.
- Template-based thumbnails.
- Automated QC with mandatory checks; human approval workflow.
- YouTube channel OAuth, resumable upload, Made for Kids, scheduled publishing, history, quota ledger.
- Content calendar with recurring rules and manual scheduling.
- Basic analytics: views, watch time, average view duration, subscribers.
- DigitalOcean production deployment, backups, monitoring.

## Should (included if time permits)
Compilations, thumbnail variants, calendar auto-fill, sound effects, raster hero backgrounds, CSV import, script and
artwork review gates, pencil cursor.

## Release criteria
See [acceptance-criteria.md](../01-requirements/acceptance-criteria.md).

## Target
About 19–21 weeks from the start of Phase 1 (see the [roadmap](../06-implementation/implementation-roadmap.md)).
