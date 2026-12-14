# YouTube Integration (Data API v3 + Analytics API v2)

> Status: **Designed, not implemented** (Phases 12, 13, 15). Quota costs, limits and policies change. Verify them
> against the official YouTube API documentation and the quota calculator during implementation.

## 1. Overview
Capabilities:
- connect a channel (see [google-oauth-integration.md](google-oauth-integration.md));
- upload videos with resumable upload;
- set metadata, privacy and **Made for Kids**;
- schedule with `publishAt`;
- upload thumbnails;
- verify processing;
- track history and quota;
- sync analytics.

## 2. Architecture
```mermaid
flowchart LR
    PS[PublishingService] --> J[(PUBLISH job)]
    J --> U[UploadStepHandler] --> YUS[YouTubeUploadService]
    J --> T[ThumbnailUploadStepHandler] --> YTS[YouTubeThumbnailService]
    J --> V[VerifyUploadStepHandler] --> YVS[videos.list]
    YUS & YTS & YVS --> F[YouTubeClientFactory] --> CS[GoogleCredentialStore]
    YUS --> Q[QuotaLedger]
    YUS --> ST[StorageService: download final.mp4 to scratch]
    AN[AnalyticsSyncService] --> F
```

## 3. Prerequisites
- A Google Cloud project with YouTube Data API v3 and YouTube Analytics API enabled.
- An OAuth client configured (see the OAuth doc).
- A YouTube channel that is **phone-verified**; custom thumbnails need verified or intermediate feature access.
- Policy compliance: YouTube API Services Terms of Service, the Developer Policies, and YouTube's children's content
  (COPPA) requirements.

## 4. Account setup: important compliance steps
1. **API project audit:** videos uploaded via `videos.insert` from **unverified API projects created after
   28 July 2020 are restricted to private viewing** until the project passes a compliance audit. Submit the *YouTube
   API Services Audit and Quota Extension* form once a working demo exists (after the Phase 13 dry-run). The audit
   reviews a functioning client, a privacy policy and a public website.
   - Until it is approved, the system uploads only as private (`youtube.api-audited=false`).
   - **Don't assume** API-uploaded private videos can be switched to public in YouTube Studio; Google describes them as
     *locked* private (verify current behaviour with a test upload).
   - The go-live fallback is the **manual-upload export** (ADR-024): approved MP4, thumbnail and metadata uploaded via
     YouTube Studio, then linked back by video id.
2. **Quota:** the default allocation is 10,000 units/day per project. `videos.insert` is expensive; it has
   historically been documented as 1,600 units, so check the current value. `thumbnails.set` costs about 50 and
   `videos.list` 1. That allows roughly 6 uploads/day at default quota. Request an increase through the same audit
   form if needed.
3. **Made for Kids:** every upload sets `status.selfDeclaredMadeForKids=true` (from template and channel defaults,
   which can never be null). Consequences to accept: comments disabled, no personalised ads, no notification bell
   and some features limited.
4. **Altered or synthetic content:** `status.containsSyntheticMedia` comes from the template (default `false`) and
   is frozen in `publish_metadata` (ADR-027).
   - YouTube's disclosure targets *realistic* altered or synthetic content. Clearly animated cartoon drawings
     generally fall outside it, but the AI-voice line in the description is always added.
   - The value must be explicit (never null), is shown on the review page, and is part of the reviewer checklist.
     Re-check the policy quarterly (R8).

## 5. API setup
Maven dependencies (versions managed in Phase 12; use the latest `google-api-services-*` revisions):
```xml
<dependency><groupId>com.google.apis</groupId><artifactId>google-api-services-youtube</artifactId></dependency>
<dependency><groupId>com.google.apis</groupId><artifactId>google-api-services-youtubeAnalytics</artifactId></dependency>
<dependency><groupId>com.google.oauth-client</groupId><artifactId>google-oauth-client</artifactId></dependency>
<dependency><groupId>com.google.http-client</groupId><artifactId>google-http-client-jackson2</artifactId></dependency>
```

## 6. Authentication
OAuth bearer from `GoogleCredentialStore.credentialFor(channelId)`. It refreshes when needed and raises
`ChannelReauthRequiredException` on `invalid_grant`.

## 7. Configuration
```yaml
kidsklub:
  youtube:
    application-name: KidsKlubStudio/1.0
    upload-chunk-size: 8MB             # multiple of 256 KB
    quota:
      daily-budget: 10000
      reserve-units: 500               # keep headroom for list/analytics
      costs: { videos-insert: 1600, thumbnails-set: 50, videos-list: 1, videos-update: 50 }
    defaults:
      category-id: "27"                # Education
      privacy: PRIVATE
      made-for-kids: true
    disclosure-line: "Narration voice is AI-generated. Artwork created with the help of AI tools and reviewed by our team."
```

## 8. Java implementation

### 8.1 Client factory
```java
public YouTube youTube(long channelId) {
    Credential credential = credentialStore.credentialFor(channelId);   // decrypted, refreshed
    return new YouTube.Builder(httpTransport, jsonFactory, request -> {
                credential.initialize(request);
                request.setConnectTimeout(20_000);
                request.setReadTimeout(120_000);
                request.setUnsuccessfulResponseHandler(new HttpBackOffUnsuccessfulResponseHandler(
                        new ExponentialBackOff()).setBackOffRequired(BackOffRequired.ON_SERVER_ERROR));
            })
            .setApplicationName(props.applicationName())
            .build();
}
```

### 8.2 Metadata mapping
```java
Video video = new Video()
    .setSnippet(new VideoSnippet()
        .setTitle(meta.title())                          // <= 100 chars, no '<' '>'
        .setDescription(meta.descriptionWithDisclosure()) // <= 5000 bytes, no '<' '>'
        .setTags(meta.tags())                            // total <= 500 chars (incl. quotes for tags with spaces)
        .setCategoryId(meta.categoryId())
        .setDefaultLanguage(meta.language())
        .setDefaultAudioLanguage(meta.language()))
    .setStatus(new VideoStatus()
        .setPrivacyStatus("private")                     // required when publishAt is set
        .setPublishAt(meta.publishAt() == null ? null : new DateTime(meta.publishAt().toEpochMilli()))
        .setSelfDeclaredMadeForKids(meta.madeForKids())
        .setContainsSyntheticMedia(meta.containsSyntheticMedia())
        .setEmbeddable(true)
        .setLicense("youtube"));
```
- Scheduled publish: `privacyStatus=private` plus a future `publishAt` (UTC). YouTube flips the video to public at
  that time.
- Immediate public publish: `privacyStatus=public` with no `publishAt`, and only when the API project is audited.
- Shorts: there is no API flag. Vertical aspect plus a duration of at most 3 minutes qualifies. `#Shorts` in the
  title or description is optional.

### 8.3 Resumable upload with progress
```java
public UploadOutcome upload(long channelId, Path file, Video metadata, UploadProgressSink sink) throws IOException {
    var content = new InputStreamContent("video/mp4", new BufferedInputStream(Files.newInputStream(file)));
    content.setLength(Files.size(file));
    YouTube.Videos.Insert insert = youTube(channelId).videos()
            .insert(List.of("snippet", "status"), metadata, content)
            .setNotifySubscribers(true);
    MediaHttpUploader uploader = insert.getMediaHttpUploader();
    uploader.setDirectUploadEnabled(false);
    uploader.setChunkSize((int) props.uploadChunkSize().toBytes());
    uploader.setProgressListener(u -> {
        switch (u.getUploadState()) {
            case MEDIA_IN_PROGRESS -> sink.progress(u.getNumBytesUploaded(), content.getLength());
            case MEDIA_COMPLETE -> sink.progress(content.getLength(), content.getLength());
            default -> { }
        }
    });
    quotaLedger.reserve(QuotaOperation.VIDEOS_INSERT);   // throws QuotaExceededException (non-consuming retry later)
    Video uploaded = insert.execute();
    return new UploadOutcome(uploaded.getId(), uploaded.getStatus().getUploadStatus());
}
```
> **Superseded for production use by ADR-022.** The snippet above shows the library approach for reference only.
> `MediaHttpUploader` can't persist or resume a session across processes, so a crash after completion but before the
> DB update would cause a **duplicate upload**. Phase 13 implements `YouTubeResumableUploadClient`:
> 1. initiate, and persist the encrypted session URI **before the first byte**;
> 2. `PUT` the chunks, updating `bytes_uploaded` after each `308`;
> 3. on retry, query with `Content-Range: bytes */{total}`:
>    - `308` means resume from `Range`;
>    - `200`/`201` means already complete, so read the video id from the body;
>    - `404`/`410` means the session expired, so start a new one.
>
> The quota for `videos.insert` is charged at initiation, so a restarted session costs the units again.

### 8.4 Thumbnail upload
```java
youTube(channelId).thumbnails()
    .set(videoId, new FileContent("image/jpeg", thumbFile.toFile()))
    .execute();      // JPEG/PNG, <= 2 MB, 1280x720 recommended
```
Custom thumbnails on Shorts are not reliably supported by YouTube. For SHORT format, thumbnail failure is treated as
**advisory** and the history records `THUMBNAIL_SKIPPED`.

### 8.5 Verification
`videos.list(part=status,processingDetails, id=videoId)`: poll with backoff until `uploadStatus=processed`, or
`rejected`/`failed`, recording `processing_status`. Then `publish_state` becomes `SCHEDULED_ON_YOUTUBE` or `LIVE`.

### 8.6 Unschedule or change time
`videos.update(part=status)` with the new `publishAt`, or with `privacyStatus=private` and no `publishAt`. This
requires `youtube.force-ssl`, which is **now part of the requested scopes** (ADR-023). `playlistItems.insert`
requires the same scope; playlists are deferred to post-MVP to keep Phase 13 small.

## 9. Request/response examples
```http
POST https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status
Authorization: Bearer ya29.***
X-Upload-Content-Type: video/mp4
X-Upload-Content-Length: 48234567
Content-Type: application/json; charset=UTF-8

{"snippet":{"title":"How to Draw a Cute Elephant 🐘 Easy Drawing for Kids","description":"...","tags":["how to draw an elephant","easy drawing for kids"],"categoryId":"27","defaultLanguage":"en","defaultAudioLanguage":"en"},
 "status":{"privacyStatus":"private","publishAt":"2026-12-12T10:30:00Z","selfDeclaredMadeForKids":true,"containsSyntheticMedia":false}}

200 OK
Location: https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&upload_id=xa298sd_...
```
Then `PUT {Location}` with chunks (`Content-Range: bytes 0-8388607/48234567`) → `308 Resume Incomplete` … the final
response is `200` with the `Video` resource (`id`, `status.uploadStatus="uploaded"`).

Analytics query:
```http
GET https://youtubeanalytics.googleapis.com/v2/reports?ids=channel==MINE&startDate=2026-12-01&endDate=2026-12-06
    &metrics=views,estimatedMinutesWatched,averageViewDuration,averageViewPercentage,likes,subscribersGained,subscribersLost
    &dimensions=video,day&filters=video==abc123,def456&sort=day
```
Retention: `metrics=audienceWatchRatio,relativeRetentionPerformance&dimensions=elapsedVideoTimeRatio&filters=video==abc123`.
Impressions and CTR are **not** exposed by the Analytics API `reports.query`. They are stored as NULL with
`UNAVAILABLE_API`. The YouTube Reporting API bulk reports can be evaluated in Phase 17. Some metrics also have
privacy thresholds (low view counts return nothing), which are stored as `THRESHOLD_NOT_MET`.

## 10. Error handling

| HTTP / reason | Meaning | Action |
|---|---|---|
| 401 `authError` | Token expired | Refresh once and retry |
| 400 `invalid_grant` (refresh) | Revoked | `REAUTH_REQUIRED`; publish steps → READY with `not_before` +1 h; alert |
| 403 `quotaExceeded` / `dailyLimitExceeded` | Quota exhausted | Step → READY with `not_before` = next midnight PT (no attempt consumed); alert |
| 403 `forbidden` / `insufficientPermissions` | Wrong scopes or channel | Fail; reconnect with the correct scopes |
| 400 `invalidTitle`, `invalidDescription`, `invalidTags`, `invalidPublishAt` | Metadata | Non-retryable; QC should have caught it → bug |
| 400 `uploadLimitExceeded` | Channel daily upload limit | Retry next day |
| 403 `thumbnails.set forbidden` | Channel not verified for custom thumbnails | Advisory; record |
| 5xx, `backendError` | Transient | Backoff and retry (max 5) |
| Network interruption mid-upload | — | Resumable continue |

## 11. Testing
- Unit: metadata mapper limits (title 100 chars, description 5000 bytes, tags 500 chars, angle brackets stripped,
  disclosure appended, made-for-kids never null); quota ledger with Pacific-time day boundaries.
- Contract: WireMock for the upload init, chunk PUTs (308/200), thumbnails.set, videos.list, analytics reports. The
  Google client is pointed at WireMock via `setRootUrl`.
- Manual E2E: a dedicated **test channel** with uploads as private, in a dev GCP project.
- `MockYouTubePublisher` (profile `local`) simulates uploads, so the full workflow runs without Google.

## 12. Deployment
- Env: `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET`, `KIDSKLUB_PUBLIC_BASE_URL`.
- The worker needs outbound access to `www.googleapis.com`, `youtube.googleapis.com` and `oauth2.googleapis.com`.
- Monitor quota in the GCP console, alongside the app's ledger.

## 13. Security considerations
Least-privilege scopes, encrypted tokens and session URIs, audit of every publish action, and no publish without
`QualityApi.isPublishable` plus an approved version. Default privacy is private, so mistakes don't go public.

## 14. Troubleshooting

| Symptom | Fix |
|---|---|
| Uploaded videos are always private, and "locked" | API project not audited; submit the audit; publish manually in Studio meanwhile |
| `publishAt` ignored | `privacyStatus` must be `private`, and the time must be in the future (UTC ISO 8601) |
| Thumbnail 403 | Verify the channel (phone) and enable intermediate features |
| Quota exhausted early | Check the ledger; avoid polling `videos.list` too often; request more quota |
| Video stuck "processing" | Large file or YouTube backlog; verify step polls up to 2 h, then advisory |
