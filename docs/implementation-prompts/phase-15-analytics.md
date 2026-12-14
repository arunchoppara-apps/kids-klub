# Phase 15: Analytics and Reporting

## 1. Phase objective
Collect YouTube performance data (Data API statistics and YouTube Analytics API reports) and internal production
metrics (AI cost, render times, QC pass rate). Present dashboards and reports that drive content decisions (which
categories and topics perform best).

## 2. Scope
**In:**
- `analytics` module: the `video_analytics_snapshot` and `channel_analytics_snapshot` tables (V7), sync jobs, and
  availability flags in `metrics_availability_json`. The sync jobs run on the **web** role (ADR-003, ADR-024), and
  the names follow LLD §3.19: `AnalyticsSyncService`, `AnalyticsSyncScheduler`, `AnalyticsQueryService`;
- production metrics aggregation;
- the analytics dashboard (Chart.js);
- CSV export;
- topic performance feedback into topic suggestions (a soft signal).

**Out:** revenue analytics (requires monetisation scopes; future).

## 3. Prerequisites
Phase 13 (published videos exist). The `yt-analytics.readonly` scope was granted in Phase 12 (otherwise the UI shows
a reconnect prompt).

## 4. Dependencies
Phases 12 and 13.

## 5. Detailed implementation tasks
1. `AnalyticsSyncService.syncVideoStats` (triggered by `AnalyticsSyncScheduler`, web role, ShedLock, every 6 h): batches of ≤ 50 ids `videos.list(part=statistics)` (1 unit per
   call) for videos published in the last 90 days (daily after 90 days, weekly after a year); stores snapshots
   (views, likes, comments; note that for made-for-kids videos, comments are disabled and may be absent, so store
   NULL).
2. `AnalyticsSyncService.syncChannelAnalytics` (daily, 03:00 Pacific plus jitter): `reports.query` for `ids=channel==MINE`, the previous
   3 days (data lags 24–72 h; upsert), with metrics `views, estimatedMinutesWatched, averageViewDuration,
   averageViewPercentage, subscribersGained, subscribersLost` and dimensions `day` and per `video` (top 200).
   - **Impressions and CTR are not available via the API:** store NULL with `availability = NOT_AVAILABLE_VIA_API`,
     and in the UI explain that they're visible in YouTube Studio only.
   - Metrics restricted for made-for-kids content are handled gracefully (NULL with a reason).
3. Production metrics (from internal tables): per project AI cost (`ai_usage_log` sum), render durations (step
   timings), regeneration count, QC first-pass rate, time from topic to publish.
4. Dashboards:
   - Overview: views over 30/90 days, watch time, subscribers net, top videos, best categories (views per video, avg
     view %), Shorts vs Standard comparison;
   - Video detail: views curve, retention metrics, production cost, cost per 1k views;
   - Production: AI spend per day vs the cap, QC pass rate, average render time, queue wait;
   - all charts with accessible table fallbacks.
5. CSV export (per video; streaming response; formula-injection safe: prefix `=`, `+`, `-` and `@` with `'`).
6. Topic feedback: `TopicSuggestionService` adds an optional "performance hint" (top categories by average view
   percentage) into the LLM prompt context; flag `feature.analytics-feedback`.
7. Data retention: snapshot thinning (keep daily for 90 days, weekly after) via a monthly job.

## 6. Classes/packages
`analytics.{api.AnalyticsApi, domain.VideoAnalyticsSnapshot, domain.ChannelAnalyticsSnapshot, service.AnalyticsSyncService, service.AnalyticsQueryService, service.ProductionMetricsService, job.AnalyticsSyncScheduler, job.SnapshotThinningJob, web.AnalyticsController, web.AnalyticsExportController}`. The YouTube clients come from `publishing.integration.YouTubeClientFactory`, through the publishing API.

## 7. Database changes
None expected (V7). Indexes for time-range queries are verified by EXPLAIN on MySQL (Testcontainers) and documented.

## 8. Integration changes
YouTube Data API (statistics), YouTube Analytics API v2 `reports.query`.

## 9. UI changes
Analytics overview, video analytics tab, production metrics page, export buttons.

## 10. Unit testing requirements
Snapshot mapping including NULLs; batching; upsert logic for lagged data; CSV escaping; cost per 1k views; thinning
selection.

## 11. Integration testing requirements
WireMock Analytics API responses (including errors and empty rows); sync idempotency (running twice gives no
duplicates); quota recorded for Data API calls.

## 12. Documentation updates
`phase-status.md`; `youtube-integration.md` (analytics, verified metrics list); `monetization-strategy.md` (metrics
to watch).

## 13. Acceptance criteria
- Stats for published test videos appear within 24–72 h.
- The production cost per video is visible.
- Unavailable metrics are clearly labelled, never shown as zero.

## 14. Completion checklist
- [ ] Stats sync
- [ ] Analytics sync
- [ ] Production metrics
- [ ] Dashboards
- [ ] Export
- [ ] Topic feedback (flag)
- [ ] Thinning
- [ ] Tests
- [ ] Docs

## 15. Known limitations
No impressions or CTR via the API. Made-for-kids restrictions may limit some metrics. Data lags 1–3 days.

---

## Cursor prompt
```text
Implement PHASE 15 (Analytics and reporting) of Kids Klub Studio.
Read: docs/04-integrations/youtube-integration.md (§9 analytics), docs/02-architecture/low-level-design.md §3.19,
docs/03-database/schema-ddl.md (V7 analytics tables), docs/01-requirements/functional-requirements.md (FR-ANL),
docs/05-design/ui-ux-design.md (dashboard/analytics), and docs/implementation-prompts/phase-15-analytics.md.
Inspect existing code first. Implement sections 5–14. Never present unavailable metrics as zero; store NULL with an
availability flag. CSV export must be formula-injection safe.
Finish: ./mvnw verify results, update phase-status.md and docs.
```
