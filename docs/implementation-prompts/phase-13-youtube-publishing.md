# Phase 13: YouTube Upload and Publishing

## 1. Phase objective
Publish approved, QC-passed videos to a connected channel: resumable upload, correct metadata (made-for-kids, synthetic
media disclosure, AI-voice and music attribution), thumbnail upload, playlist assignment, and verification. Track
quota and handle failures safely and idempotently.

## 2. Scope
**In:**
- `publishing` module (`YouTubeMetadataBuilder`, `PublishService`, upload, thumbnail and verify step handlers);
- `QuotaService`;
- `youtube_upload` records;
- the Publish Now UI with a metadata preview and edit;
- playlist mapping per category;
- error mapping and retry rules.

**Out:** scheduling calendar (Phase 14), analytics (Phase 15).

## 3. Prerequisites
Phase 12 with a live-tested channel. Admin: a YouTube API **audit/compliance request submitted** (without it, uploads
are locked to private; see `youtube-integration.md §2`).

## 4. Dependencies
Phases 11 and 12.

## 5. Detailed implementation tasks
1. `YouTubeMetadataBuilder.build(project, version, channel)`:
   - title ≤ 100 characters (strip `<>`); description ≤ 5,000 bytes (UTF-8) composed of the script description, the
     steps summary, the **AI-voice disclosure line**, music attribution(s) and channel footer; tags ≤ 500 characters
     total (quoted when they contain spaces), deduplicated;
   - categoryId (template or channel default: 27 Education, or 24/22 by config);
   - `defaultLanguage` and `defaultAudioLanguage`;
   - `status.selfDeclaredMadeForKids` (explicit, from project, template or channel; never null);
   - `status.containsSyntheticMedia` (config; default true for AI-generated narration and visuals; document the
     reasoning);
   - `privacyStatus` (privacy and `publishAt` handled in Phase 14);
   - `#Shorts` hashtag in the title or description for the SHORT format (config).
   - Snapshot the metadata into `youtube_upload.metadata_json` at publish time.
2. Metadata preview and edit page (before publish): editable title, description and tags with live limit counters;
   the edits are stored on the project (an audited override) and re-validated by `MetadataCheck`.
3. `PublishService.publishNow(projectId, channelId, privacy, user)`:
   - preconditions: status APPROVED or SCHEDULED (the trigger comes from the scheduler); `approved_version` has a
     publishable QC report (**re-checked at publish time**); channel CONNECTED; quota available
     (`QuotaService.reserve(uploadCost + thumbnailCost + verifyCost)`); no active PUBLISH job
     (`active_project_guard = -projectId`);
   - creates a PUBLISH job (YOUTUBE_UPLOAD → YOUTUBE_THUMBNAIL_UPLOAD → YOUTUBE_VERIFY);
   - status PUBLISHING.
4. `YouTubeUploadStepHandler` (IO):
   - **idempotency:** if `youtube_upload` has a `video_id` for this project and version, skip; if it has a
     `resumable_session_uri` that is not expired, resume (query the uploaded range); otherwise start a new upload;
   - `MediaHttpUploader` with a chunk size of 8 MB, persisting the session URI after initiation (via a progress
     listener) and progress percentages into the step;
   - on success, store `video_id`, `uploaded_at` and the response `status`; if `privacyStatus` comes back `private`
     even though public was requested, flag `PRIVATE_LOCKED` (an unaudited project) and alert, without failing.
5. `YouTubeThumbnailStepHandler`: `thumbnails.set` with the selected variant (JPEG < 2 MB). A 403 (the channel isn't
   verified for custom thumbnails) is a WARNING, not a failure, and the step is recorded as `SKIPPED_WITH_WARNING`.
6. Playlist assignment (inside the verify step or a separate call): `playlistItems.insert` into the category's mapped
   playlist (config on the channel detail page; 50 units).
7. `YouTubeVerifyStepHandler`: `videos.list(id, part=status,processingDetails,snippet)` until processing is
   `succeeded` (polling with backoff ≤ 30 min; re-queue rather than block a thread); confirms the made-for-kids
   status matches; sets the project PUBLISHED and `published_at`, and saves the URL; on `failed` or `rejected`, sets
   PUBLISH_FAILED and alerts.
8. `QuotaService`:
   - a per-day (Pacific time) ledger in `youtube_quota_usage` with configured costs per operation (**values must be
     verified against current Google docs and stored in config**);
   - `reserve` and `commit` or `release`;
   - the daily limit is from config (default 10,000);
   - the dashboard shows used and remaining quota and the projected uploads left.
9. Error mapping (`youtube-integration.md §10`):
   - `quotaExceeded`: re-queue for after the Pacific reset, project stays PUBLISHING with the reason;
   - `uploadLimitExceeded`: same;
   - 401: refresh once, then REAUTH_REQUIRED;
   - 5xx and network errors: resume and retry with exponential backoff (max 5);
   - 400 invalid metadata: PUBLISH_FAILED (no retry), with the error shown.
10. UI:
    - "Publish now" on approved projects (choose a channel, privacy defaults to the channel default, show the
      metadata preview);
    - the publishing tab with upload progress, video link, and the status of each step;
    - Retry on PUBLISH_FAILED (a new PUBLISH job; resumes if the session is still valid).
11. Safety switch: `feature.youtube-publish` (default false in local and dev) plus a `kidsklub.youtube.dry-run=true`
    mode that runs the full pipeline against WireMock or a no-op uploader returning a fake id `DRYRUN-…`, clearly
    labelled in the UI.

## 6. Classes/packages
`publishing.{api.PublishingApi, domain.YoutubeUpload, domain.YoutubeQuotaUsage, service.YouTubeMetadataBuilder, service.PublishService, service.QuotaService, service.YouTubeErrorMapper, integration.youtube.YouTubeUploader, integration.youtube.DryRunUploader, job.YouTubeUploadStepHandler, job.YouTubeThumbnailStepHandler, job.YouTubeVerifyStepHandler, web.PublishController}`

## 7. Database changes
None expected (V7). Add `metadata_override_json` on the project only via a migration with a decision log entry, if it
isn't already present.

## 8. Integration changes
YouTube Data API v3: `videos.insert` (resumable), `thumbnails.set`, `playlistItems.insert`, `videos.list`.

## 9. UI changes
Metadata preview and edit, publish modal, publishing tab, quota card.

## 10. Unit testing requirements
Metadata limits (byte-length descriptions with emojis, tag quoting and the 500-character total); MFK never null;
disclosure present; quota reserve, commit and release across the Pacific day boundary (fixed `Clock`); error mapping
table.

## 11. Integration testing requirements
- WireMock resumable upload protocol: initiate, upload chunks, a 503 mid-way, resume via a `Content-Range` query,
  completion. Thumbnail 403 is a warning. Verify-polling transitions.
- **Publish blocked when QC is not publishable** (even if the status was manipulated).
- Idempotency: re-running the upload step after a success makes no second insert.
- Dry-run E2E.

## 12. Documentation updates
`phase-status.md` (YouTube upload verified live only after a manual private upload to a test channel);
`youtube-integration.md` (costs verified, the date); `troubleshooting.md` (publishing errors).

## 13. Acceptance criteria
- **Milestone M4:** an approved video uploads to a test channel as private (manual live test), with the correct MFK
  and synthetic-media flags, description disclosures, thumbnail (or a warning) and playlist; the project becomes
  PUBLISHED with a URL.
- No duplicate uploads on retries.
- Quota is tracked.

## 14. Completion checklist
- [ ] Metadata builder + preview
- [ ] Publish service + preconditions
- [ ] Upload (resumable, idempotent)
- [ ] Thumbnail
- [ ] Playlist
- [ ] Verify
- [ ] Quota
- [ ] Error mapping
- [ ] UI
- [ ] Dry-run + flag
- [ ] Tests
- [ ] Manual live test
- [ ] Docs

## 15. Known limitations
Until the API audit is approved, uploads are private-only. Custom thumbnails require a verified channel. Quota allows
only ~6 uploads per day by default.

---

## Cursor prompt
```text
Implement PHASE 13 (YouTube upload and publishing) of Kids Klub Studio.
Read: docs/04-integrations/youtube-integration.md (entire), docs/02-architecture/low-level-design.md §3.17,
docs/05-design/sequence-diagrams.md (#10, #11, #12), docs/02-architecture/diagrams/state-machines.md,
docs/01-requirements/functional-requirements.md (FR-YT), docs/01-requirements/acceptance-criteria.md (D),
and docs/implementation-prompts/phase-13-youtube-publishing.md. Inspect existing code first.
Implement sections 5–14. Re-check QC publishability at publish time; never publish a non-publishable version. Uploads
must be idempotent and resumable. selfDeclaredMadeForKids must always be explicit. Keep feature.youtube-publish off by
default; provide dry-run mode. Quota costs from config, verified against current Google docs.
Finish: ./mvnw verify results, manual private-upload result (or state it was not run), update phase-status.md and docs.
```
