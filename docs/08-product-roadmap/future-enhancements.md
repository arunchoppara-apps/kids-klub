# Future Enhancements

## Security (Phase 17 backlog)
- Distributed login rate-limit store (JDBC/Redis) when multiple web nodes run (ADR-019).
- Optional CAPTCHA on `/login` after N failures if abuse continues despite ADR-030 + MFA.
- SSO / OIDC for admin login (when operator count grows beyond MVP).

| # | Feature | Release | Architectural readiness in MVP | Work required |
|---|---|---|---|---|
| 1 | Multiple YouTube channels | 1.1 | `youtube_channel` table, `channel_id` on projects and schedules, per-channel defaults | Channel switcher UI, per-channel calendars and analytics |
| 2 | Multiple languages | 1.2 | `language` on project, script and voice; message bundles | Multilingual prompts; per-language voices; translated metadata (`localizations` in the YouTube API) |
| 3 | Different narration voices | 1.1 | `voice_profile` table | Voice A/B, per-category voice defaults |
| 4 | Multiple AI image providers | 1.2 | `ImageGenerationProvider` port | New adapters (e.g. Stability, Google Imagen) |
| 5 | Multiple TTS providers | 1.2 | `SpeechSynthesisProvider` port | ElevenLabs/Azure adapters; voice catalogue sync |
| 6 | AI colouring worksheets | 2.0 | `content_type` on category; vector plan → outline SVG exists | Worksheet layout renderer (A4/Letter) |
| 7 | Printable PDF worksheets | 2.0 | Outline + stage SVGs exist | PDF generation (OpenPDF or Apache PDFBox), step sheets |
| 8 | Website with embedded tutorials | 2.0 | Published video ids, metadata | Public site (separate app or static), SEO pages |
| 9 | Android app | 3.0 | — | Separate client; API layer (REST) needed |
| 10 | User drawing requests (adult moderation) | 2.1 | Topic `source` field | Public request form (parents only), moderation queue, abuse controls; COPPA review |
| 11 | Drawing challenges | 2.1 | — | Challenge entity, calendar integration |
| 12 | Creative learning courses | 3.0 | Category tree, compilation | Course/lesson entities, ordering, progress (website) |
| 13 | Other social platforms | 2.0 | `PublishingApi` abstraction | TikTok/Instagram adapters; format variants |
| 14 | AI-assisted performance optimisation | 2.0 | Analytics snapshots + cost data | Topic scoring, title/thumbnail suggestions from performance |
| 15 | Advanced analytics | 1.2 | Snapshot tables | Reporting API bulk reports, retention charts, cohorts |
| 16 | Multi-tenant platform | 3.0 | Modular boundaries | `tenant_id` everywhere, tenant-scoped storage prefixes, row-level filtering, billing |
| 17 | Subscription SaaS | 3.0 | — | Stripe or Razorpay billing, plans, quotas per tenant |
| 18 | Batch generation (hundreds of videos) | 1.3 | DB queue, worker roles, idempotent steps | Batch UI, ephemeral workers, broker queue, quotas; **content variety safeguards** |
| 19 | Vision-model artwork critique | 1.1 | Artwork preview PNG | Optional critic step ("does this look like an elephant?") giving an advisory QC result |
| 20 | Captions/subtitles (.srt) from script timing | 1.1 | Timeline + narration | SRT export + `captions.insert` |
| 21 | Stroke reorder/edit UI for plans | 1.1 | Plan JSON | Visual editor (drag order, tweak points) |
| 22 | Raster→vector "reveal" mode (potrace/vtracer) | 1.2 | ADR-005 strategy B | CLI integration, mask-wipe animation |
