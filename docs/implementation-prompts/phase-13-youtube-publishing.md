# Phase 13: YouTube Upload and Publishing

> Revised by the architecture review (2026-12-07):
> - aligned with LLD §3.17 and the V7 tables (`youtube_video`, `publishing_history`, `youtube_quota_usage`);
> - our own resumable-upload client (ADR-022);
> - frozen publish metadata (ADR-027);
> - manual-upload export fallback and the audit flag (ADR-024);
> - playlists deferred.

## 1. Phase objective
Publish approved, QC-passed videos to a connected channel:
- an idempotent, crash-safe resumable upload;
- the exact metadata the reviewer approved (made-for-kids, synthetic media, AI-voice and music attribution);
- thumbnail upload;
- verification.

Track quota and handle failures safely. Provide a manual-upload export, so go-live doesn't depend on the YouTube API
audit.

## 2. Scope
**In:**
- `PublishingService`;
- `YouTubeMetadataMapper` (from frozen `publish_metadata`);
- `YouTubeUploadService` and `YouTubeResumableUploadClient`;
- `YouTubeThumbnailService`;
- the step handlers `UploadStepHandler`, `ThumbnailUploadStepHandler` and `VerifyUploadStepHandler`;
- `QuotaLedger`;
- `publishing_history`;
- `ManualUploadExportService`;
- the Publish Now UI;
- the dry-run uploader;
- error mapping.

**Out:** scheduling (Phase 14), analytics (Phase 15), playlists (post-MVP backlog).

## 3. Prerequisites
Phase 12, with a live-tested channel.

## 4. Dependencies
Phases 11 (frozen metadata, publishability) and 12.

## 5. Detailed implementation tasks
1. `YouTubeMetadataMapper`:
   - maps the **frozen** `publish_metadata` row to a `Video` resource (snippet: title, description, tags,
     categoryId, defaultLanguage and defaultAudioLanguage; status: `privacyStatus`, `selfDeclaredMadeForKids`,
     `containsSyntheticMedia`, `embeddable`, `license`);
   - re-enforces the limits (title ≤ 100 characters, with no `<` or `>`; description ≤ 5,000 bytes in UTF-8; tags ≤
     500 characters including the quotes for multi-word tags);
   - refuses to map when `frozen_at` is null.
2. `PublishingService.publishNow(projectId, channelId, privacy, user)`:
   - preconditions, **re-checked at publish time**:
     - the project is APPROVED;
     - `QualityApi.isPublishable(approvedVersion)`;
     - the metadata is frozen for `approvedVersion`;
     - the channel is CONNECTED;
     - `feature.youtube-publish=true`, or dry-run mode;
     - `privacy=PUBLIC` is allowed only when `youtube.api-audited=true`, otherwise only PRIVATE or UNLISTED is
       offered, with the reason shown;
   - creates a PUBLISH job (guard `-projectId`) and sets the project to PUBLISHING.
3. `UploadStepHandler` (IO), idempotent by the unique (`project_id`, `project_version`, `channel_id`) on
   `youtube_video`:
   - if the row has a `youtube_video_id`, return SUCCEEDED (skip);
   - otherwise create the row (UPLOADING), `QuotaLedger.reserve(videos.insert)` (when exhausted, return
     `DEFERRED(next Pacific midnight)`), download `final.mp4` to scratch, and call `YouTubeUploadService`;
   - write `publishing_history` entries (UPLOAD_STARTED, UPLOAD_COMPLETED, FAILED).
4. `YouTubeResumableUploadClient` (ADR-022):
   - initiate with `POST …/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status` and the JSON
     metadata, plus `X-Upload-Content-Length` and `X-Upload-Content-Type`;
   - **persist** `upload_session_uri_enc` (ADR-025 format) before sending any bytes;
   - `PUT` 8 MiB chunks (multiples of 256 KiB), updating `bytes_uploaded` after each `308`;
   - on retry, query with `PUT` and `Content-Range: bytes */{total}`:
     - `308` means resume from `Range`;
     - `200`/`201` means it already completed, so parse the video id;
     - `404`/`410` means the session expired, so clear it and initiate again (the quota is charged again; record it);
   - fallback when a session was never persisted but an earlier attempt may have uploaded: before creating a new
     session, list the most recent items of `uploads_playlist_id` (1 unit) and match an exact title plus an upload
     time after `youtube_video.created_at`. A match links the id; ambiguity fails the step for manual resolution.
5. `ThumbnailUploadStepHandler`: `thumbnails.set` with the selected thumbnail.
   - A 403 (channel not eligible) or the SHORT format failing becomes `THUMBNAIL_SKIPPED` (advisory), and the step
     returns SUCCEEDED with a warning;
   - sets `thumbnail_set` on success.
6. `VerifyUploadStepHandler`:
   - `videos.list(id, part=status,processingDetails)`;
   - while processing, return `DEFERRED(now + backoff)` (30 s → 5 min, maximum age 2 h; ADR-021, no blocked
     thread);
   - when processed, confirm that the made-for-kids value YouTube returns (`status.madeForKids`) matches, and warn on
     a mismatch, because YouTube can override it;
   - a `privacyStatus` of private when public was requested is recorded as `PRIVATE_LOCKED` with an alert;
   - finally: project PUBLISHED, `publish_state` (LIVE, PRIVATE or SCHEDULED_ON_YOUTUBE), URL;
   - rejected or failed: PUBLISH_FAILED plus an alert.
7. `QuotaLedger`:
   - a `youtube_quota_usage` row per Pacific day, created if it doesn't exist (insert, falling back to a select on a
     unique violation);
   - reservation is an **atomic conditional update**:
     `UPDATE youtube_quota_usage SET units_used = units_used + :u WHERE id = :id AND units_used + :u <= units_budget`.
     Zero rows updated means the quota is exhausted. There's no read-modify-write;
   - the costs come from config (`kidsklub.youtube.quota.costs.*`, **verified against current Google docs**, with the
     date recorded);
   - `reserve` and `release` on failure before initiation;
   - dashboard card: used, remaining, and the uploads still possible today.
8. Error mapping (`youtube-integration.md §10`):

   | Error | Handling |
   |---|---|
   | `quotaExceeded`, `uploadLimitExceeded` | DEFERRED until after the Pacific reset |
   | 401 | Refresh once, then REAUTH_REQUIRED (non-retryable) |
   | 5xx and network errors | Resume, then retry with backoff (maximum 5 attempts) |
   | 400 invalid metadata | PUBLISH_FAILED with no retry, and the message shown |

9. `ManualUploadExportService` (ADR-024):
   - for APPROVED projects, "Download upload package" streams a ZIP containing `video.mp4`, `thumbnail.jpg` and
     `metadata.txt` (the frozen title, description, tags, category, made-for-kids and synthetic-media values, plus
     instructions);
   - "Link YouTube video" takes a pasted video id or URL, validates the format, optionally verifies it with
     `videos.list` (1 unit), creates `youtube_video` (`publish_state=MANUAL`) and marks the project PUBLISHED;
   - audited.
10. Dry-run: `kidsklub.youtube.dry-run=true` (the default outside prod) swaps in `DryRunUploadClient`, which returns
    `DRYRUN-{uuid}` ids. The UI labels it clearly.
11. UI:
    - "Publish now" on approved projects: channel, privacy (limited when unaudited) and a read-only view of the
      frozen metadata;
    - publishing tab: step progress, bytes uploaded, video link, history;
    - Retry on PUBLISH_FAILED (a new PUBLISH job that resumes the session if it's still valid);
    - manual-upload export and link actions.

## 6. Classes/packages
`publishing.{service.PublishingService, service.YouTubeMetadataMapper, service.YouTubeUploadService, service.YouTubeThumbnailService, service.QuotaLedger, service.ManualUploadExportService, service.YouTubeErrorMapper, integration.YouTubeResumableUploadClient, integration.DryRunUploadClient, job.UploadStepHandler, job.ThumbnailUploadStepHandler, job.VerifyUploadStepHandler, web.PublishController, domain.YouTubeVideo, domain.PublishingHistory, domain.YouTubeQuotaUsage}`

## 7. Database changes
None (V7 includes `youtube_video.publish_metadata_id`, the unique target constraint and `publish_state=MANUAL`).

## 8. Integration changes
YouTube Data API v3: `videos.insert` (raw resumable protocol), `thumbnails.set`, `videos.list`, and
`playlistItems.list` (fallback check).

## 9. UI changes
Publish modal, publishing tab, quota card, manual export and link.

## 10. Unit testing requirements
- Mapper limits: byte-length descriptions with emojis, tag quoting and the total length; refusal when metadata isn't
  frozen.
- Quota across the Pacific day boundary (fixed `Clock`, including DST).
- The error-mapping table.
- The privacy restriction when unaudited.
- Video id or URL parsing for manual linking.

## 11. Integration testing requirements
- WireMock resumable protocol:
  - initiate, then chunks, then a 503 mid-way, then a status query, then resume, then completion;
  - **completion detected on retry** (the status query returns 200 with the video, so no second initiate);
  - an expired session restarts.
- Publish blocked when QC isn't publishable or the metadata isn't frozen, even via a direct POST.
- Thumbnail 403 becomes a warning; verify transitions with DEFERRED.
- Dry-run end to end; manual export ZIP contents; manual link.

## 12. Documentation updates
- `phase-status.md`: mark YouTube upload as verified only after a manual private upload to a test channel.
- `youtube-integration.md` (verified costs, with the date); `troubleshooting.md` (publishing errors).

## 13. Acceptance criteria
- **Milestone M4 (part 1):** an approved video uploads to a test channel as private, through a manual live test, with
  the frozen metadata, the made-for-kids and synthetic-media flags, the disclosures, and a thumbnail (or a warning).
  The project becomes PUBLISHED with a URL.
- Killing the worker mid-upload and restarting resumes without a duplicate video.
- The manual export and link work.

## 14. Completion checklist
- [ ] Mapper (frozen metadata)
- [ ] Publishing service + preconditions
- [ ] Resumable client
- [ ] Upload step (idempotent)
- [ ] Thumbnail
- [ ] Verify (DEFERRED)
- [ ] Quota ledger
- [ ] Error mapping
- [ ] Manual export/link
- [ ] Dry-run
- [ ] UI
- [ ] Tests
- [ ] Manual live test
- [ ] Docs

## 15. Known limitations
- Until the API audit is approved, API uploads are private (locked). Use the manual export for public releases.
- Custom thumbnails require an eligible channel.
- The default quota allows about 6 uploads per day.
- Playlists are deferred.

---

## Cursor prompt
```text
Implement PHASE 13 (YouTube upload and publishing) of Kids Klub Studio.
Read: docs/architecture-review.md, docs/04-integrations/youtube-integration.md (entire),
docs/02-architecture/architecture-decisions.md (ADR-021, 022, 024, 025, 027), docs/02-architecture/low-level-design.md §3.16–3.17,
docs/03-database/schema-ddl.md (V6 publish_metadata, V7), docs/05-design/sequence-diagrams.md (#11, #19),
docs/02-architecture/diagrams/state-machines.md, and docs/implementation-prompts/phase-13-youtube-publishing.md.
Inspect existing code first. Implement sections 5–14. Re-check QC publishability and frozen metadata at publish time;
never publish a non-publishable version. Persist the resumable session URI before sending bytes; detect completed
sessions on retry (no duplicate uploads). selfDeclaredMadeForKids must always be explicit. Keep
feature.youtube-publish off and dry-run on by default. Quota costs from config, verified against current Google docs.
Finish: ./mvnw verify results, manual private-upload result (or state it was not run), update phase-status.md and docs.
```
