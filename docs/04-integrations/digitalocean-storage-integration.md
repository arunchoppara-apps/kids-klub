# DigitalOcean Spaces (S3-Compatible) Storage Integration

> Status: **Designed, not implemented** (Phase 6). Prices and limits are indicative; check the DigitalOcean pricing
> page.

## 1. Overview
All binary artefacts (SVG, PNG, WAV, MP4, JPEG) are stored in object storage behind `StorageService`. Development
uses the local filesystem, and production uses DigitalOcean Spaces through the AWS SDK for Java v2.

## 2. Architecture
```mermaid
flowchart LR
    M[Modules] --> SS["StorageService (port)"]
    SS --> L[LocalFileSystemStorageService]
    SS --> S[S3CompatibleStorageService] --> SDK[AWS SDK v2 S3Client / S3Presigner] --> DO[(blr1.digitaloceanspaces.com)]
    SS --> DB[(stored_object)]
```

## 3. Prerequisites
A DigitalOcean account and team; a Spaces subscription (about $5/month base, which includes 250 GiB of storage and
1 TiB of outbound transfer; overage is roughly $0.02/GiB stored and $0.01/GiB transferred; verify current pricing).

## 4. Account setup: bucket creation
1. Control panel → **Spaces Object Storage** → Create bucket:
   - Region **BLR1** (same as the droplets, giving low latency and free in-region transfer).
   - Name `kidsklub-media` (globally unique within the region, DNS-compatible).
   - **CDN: off** for MVP. Media is private and served through presigned URLs.
   - File listing: **Restricted** (private).
2. Create a second bucket, `kidsklub-backups`, also private, with a lifecycle rule to expire objects after 35 days.

## 5. API setup: access keys
Control panel → Spaces Object Storage → **Access Keys** → create a key with **limited access** to `kidsklub-media`
(read/write/delete). Create a separate key for `kidsklub-backups` (write-only where possible) for the backup script.
Store the keys as `SPACES_ACCESS_KEY_ID` / `SPACES_SECRET_ACCESS_KEY`.

## 6. Authentication
AWS Signature V4 with the Spaces keys. The region string for the SDK can be `us-east-1` (Spaces ignores it, but the
SDK requires a value), and the endpoint override is `https://blr1.digitaloceanspaces.com`.

## 7. Configuration
```yaml
kidsklub:
  storage:
    provider: ${KIDSKLUB_STORAGE_PROVIDER:local}      # local | s3
    key-prefix: ${KIDSKLUB_STORAGE_PREFIX:local}      # local | dev | prod
    local:
      root: ${KIDSKLUB_STORAGE_ROOT:./storage}
      signing-secret-ref: KIDSKLUB_MEDIA_SIGNING_SECRET
    s3:
      endpoint: https://blr1.digitaloceanspaces.com
      region: us-east-1
      bucket: kidsklub-media
      access-key-ref: SPACES_ACCESS_KEY_ID
      secret-key-ref: SPACES_SECRET_ACCESS_KEY
      multipart-threshold: 64MB
      presign-ttl: 30m
```

## 8. Java implementation
```java
@Bean
S3Client s3Client(StorageProperties p, SecretResolver secrets) {
    var creds = AwsBasicCredentials.create(secrets.resolve(p.s3().accessKeyRef()), secrets.resolve(p.s3().secretKeyRef()));
    return S3Client.builder()
            .endpointOverride(URI.create(p.s3().endpoint()))
            .region(Region.of(p.s3().region()))
            .credentialsProvider(StaticCredentialsProvider.create(creds))
            .forcePathStyle(false)
            // AWS SDK >= 2.30 adds default CRC checksums that some S3-compatible services reject:
            .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
            .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
            .overrideConfiguration(o -> o.retryStrategy(AwsRetryStrategy.standardRetryStrategy()))
            .build();
}

public StoredObjectRef put(StorageKey key, Path source, String contentType) {
    String sha = Hashing.sha256(source);
    var existing = repo.findByLocation(S3, bucket, fullKey(key));
    if (existing.isPresent() && existing.get().sha256().equals(sha)) return existing.get().ref();  // idempotent
    s3.putObject(PutObjectRequest.builder().bucket(bucket).key(fullKey(key))
            .contentType(contentType).acl(ObjectCannedACL.PRIVATE)
            .metadata(Map.of("sha256", sha)).build(), RequestBody.fromFile(source));
    return repo.upsert(key, sha, Files.size(source), contentType).ref();
}
```
Large files (over 64 MB) use the multipart upload via `S3TransferManager`, or manual multipart with the same
checksum settings.

**Downloads:** `s3.getObject(..., ResponseTransformer.toFile(target))` into the scratch dir.
**Previews:** `S3Presigner.presignGetObject` with a 30 min TTL. The browser streams the video directly from Spaces
(supports HTTP Range).

### Object naming and organisation
```text
{prefix}/channels/{channelSlug|_unassigned}/topics/{categorySlug}/{topicSlug}-{topicPublicId8}/projects/{projectPublicId}/v{version}/
    prompts/      script-request.json, plan-request.json            (masked)
    metadata/     lesson-script.json, drawing-plan.json, youtube-metadata.json
    artwork/      outline.svg, coloured.svg, preview.png, hero-1.png
    drawing-stages/ stage-01.svg ... stage-05.svg
    audio/        narration-scene-01.wav ..., narration-track.wav, mix.wav
    videos/       clip-scene-01.mp4 ..., intro.mp4, outro.mp4, final.mp4
    thumbnails/   thumb-1.jpg, thumb-2.jpg
    qc/           qc-report.json
{prefix}/library/audio/{kind}/{trackPublicId}.{ext}
{prefix}/library/templates/{templatePublicId}/intro.mp4, outro.mp4, watermark.png
{prefix}/library/licences/{trackPublicId}.pdf
```
Rules:
- Slugs are `[a-z0-9-]`.
- Public ids give uniqueness, so renaming a topic doesn't break keys (keys are never renamed).
- Versioning is done by the `v{n}` segment.

## 9. Request/response example
`PUT https://kidsklub-media.blr1.digitaloceanspaces.com/prod/channels/doodleklub/topics/jungle-animals/cute-elephant-3f2a9c1d/projects/7b6e.../v2/videos/final.mp4`
→ `200 OK, ETag: "..."`.

## 10. Error handling
The SDK standard retry handles 5xx and 503 SlowDown. A `NoSuchKey` on download raises `NotFoundException`, and the
step fails with "artefact missing" (the operator can regenerate from that step). A checksum mismatch after download
raises `IntegrityException`, which triggers one retry.

## 11. Testing
- Unit tests with the local implementation (temp dir), including path traversal attempts (`../`, absolute paths,
  `%2e%2e`).
- S3 contract test: Testcontainers **MinIO** (S3-compatible) exercising put, get, presign and multipart, with the
  same checksum configuration.
- Optional live test against a `kidsklub-dev` Space (opt-in env var).

## 12. Deployment
Set the keys and `KIDSKLUB_STORAGE_PROVIDER=s3` and `KIDSKLUB_STORAGE_PREFIX=prod` on both nodes. Add CORS on the
bucket only if the browser needs XHR access; HTML5 `<video src=presigned>` does not need CORS.

## 13. Security / access policies
- Buckets are private, objects use the `private` ACL, and access is only through presigned URLs with a short TTL.
- Limited-scope access keys, separate per bucket.
- Keys are never sent to the browser.
- Local mode serves files only via HMAC-signed `/media/{token}` URLs, so the storage root is never exposed.

## 14. Retention, cleanup and cost

| Data | Retention |
|---|---|
| Scratch dirs (worker local) | Deleted at step end; failed jobs kept 3 days for debugging |
| Superseded versions | 30 days, then the `ArtefactRetentionJob` deletes them |
| Scene clips of published projects | 90 days (only the final, thumbnails and metadata are kept forever), configurable |
| Backups | 35 days (bucket lifecycle) |

Rough cost estimate: a Standard final MP4 is about 150 MB and its intermediates about 400 MB; a Short is about 30 MB
plus 80 MB. At 100 Shorts and 12 Standards per month, the steady state stays well within the 250 GiB included tier.

### Troubleshooting

| Symptom | Fix |
|---|---|
| `SignatureDoesNotMatch` | Wrong secret, clock skew (enable NTP), or a key containing `/` mishandled |
| `XAmzContentChecksumMismatch` or 400 on PUT with a new SDK | Set `WHEN_REQUIRED` for checksum calculation and validation |
| 403 AccessDenied | The limited key is not scoped to the bucket |
| Slow uploads from the worker | Droplet and Space in different regions; co-locate them in BLR1 |
