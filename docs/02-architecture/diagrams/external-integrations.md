# External Integration Diagram

```mermaid
flowchart LR
    subgraph App["Kids Klub Studio"]
        direction TB
        AIP["ai module<br/>TextGenerationProvider<br/>ImageGenerationProvider<br/>SpeechSynthesisProvider"]
        PUB["publishing module<br/>GoogleCredentialStore<br/>YouTubeUploadService"]
        ANL["analytics module<br/>AnalyticsSyncService"]
        STO["storage module<br/>S3CompatibleStorageService"]
        MED["media module<br/>FfmpegClient / FfprobeClient"]
        SEC["settings.SecretResolver"]
    end

    subgraph OpenAI["OpenAI Platform"]
        CC["POST /v1/chat/completions<br/>(or /v1/responses)<br/>structured outputs"]
        IMG["POST /v1/images/generations"]
        TTS["POST /v1/audio/speech"]
    end
    subgraph Google["Google"]
        OA["accounts.google.com/o/oauth2/v2/auth<br/>oauth2.googleapis.com/token<br/>oauth2.googleapis.com/revoke"]
        YT["YouTube Data API v3<br/>videos.insert (resumable)<br/>thumbnails.set<br/>videos.list / channels.list"]
        YA["YouTube Analytics API v2<br/>reports.query"]
    end
    subgraph DO["DigitalOcean"]
        SP["Spaces (S3 API)<br/>blr1.digitaloceanspaces.com"]
    end
    subgraph OS["Worker OS"]
        FF["ffmpeg"]
        FP["ffprobe"]
    end

    SEC -. API keys .-> AIP
    SEC -. client secret .-> PUB
    SEC -. access keys .-> STO
    AIP -->|Bearer API key, HTTPS| CC & IMG & TTS
    PUB -->|auth code + PKCE-less confidential client| OA
    PUB -->|OAuth bearer| YT
    ANL -->|OAuth bearer| YA & YT
    STO -->|SigV4| SP
    MED -->|ProcessBuilder arg list| FF & FP
```

| Integration | Protocol / auth | Failure mode | Retry | Doc |
|---|---|---|---|---|
| OpenAI text | HTTPS, Bearer key | 429, 5xx, timeout, invalid JSON | Exponential + jitter, honour `Retry-After`; re-prompt on schema failure ×2 | [openai-integration.md](../../04-integrations/openai-integration.md) |
| OpenAI images | HTTPS, Bearer key | 429, 5xx, content policy rejection | Backoff; policy rejection is not retried | [image-generation-integration.md](../../04-integrations/image-generation-integration.md) |
| OpenAI TTS | HTTPS, Bearer key | 429, 5xx | Backoff | [text-to-speech-integration.md](../../04-integrations/text-to-speech-integration.md) |
| Google OAuth | OAuth 2.0 auth code (confidential client) | `invalid_grant` (revoked/expired) | No retry; mark REAUTH_REQUIRED | [google-oauth-integration.md](../../04-integrations/google-oauth-integration.md) |
| YouTube Data | OAuth bearer | 401 (refresh), 403 quotaExceeded, 5xx, upload interruption | Refresh once; resumable resume; quota → next day | [youtube-integration.md](../../04-integrations/youtube-integration.md) |
| YouTube Analytics | OAuth bearer | 403, missing metrics | Backoff; mark UNAVAILABLE | [youtube-integration.md](../../04-integrations/youtube-integration.md) |
| DO Spaces | S3 SigV4 | 5xx, 503 SlowDown | SDK retry (standard mode) | [digitalocean-storage-integration.md](../../04-integrations/digitalocean-storage-integration.md) |
| FFmpeg | Local process | non-zero exit, timeout, OOM | 1 retry on timeout; else fail | [ffmpeg-integration.md](../../04-integrations/ffmpeg-integration.md) |
