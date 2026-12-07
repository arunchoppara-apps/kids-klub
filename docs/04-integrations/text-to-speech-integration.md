# Text-to-Speech Integration

> Status: **Designed, not implemented** (Phase 8). The voice and model values are examples; confirm them against
> current OpenAI documentation.

## 1. Overview
Each scene's narration is synthesised separately, so that:
- scene timing comes from the measured audio durations;
- a scene can be regenerated cheaply when only its text changes.

Narration uses OpenAI's speech endpoint behind the `SpeechSynthesisProvider` port. Other providers (ElevenLabs,
Azure, Google TTS) can be added later.

**Disclosure:** OpenAI's usage policies require telling listeners that the voice is AI-generated, not human. The
`YouTubeMetadataMapper` appends a configurable line, for example *"Narration voice is AI-generated."*, and the
`LicenceAttributionCheck`/`MetadataCheck` QC verifies that it is present.

## 2. Architecture
```mermaid
flowchart LR
    NS[NarrationService] --> P["SpeechSynthesisProvider (port)"]
    P --> O[OpenAiSpeechProvider] --> API[(POST /v1/audio/speech)]
    P --> M["MockSpeechProvider (Java WAV generator)"]
    NS --> FP[FfprobeClient: duration] --> DB[(audio_asset)]
    NS --> ST[StorageService]
```

## 3–6. Prerequisites, setup, authentication
Same OpenAI project and key as the text integration (`OPENAI_API_KEY`).

## 7. Configuration (`voice_profile` + provider config)

| Field | Example | Notes |
|---|---|---|
| model | `gpt-4o-mini-tts` (supports `instructions` for tone) or `tts-1`/`tts-1-hd` | in provider config, or `voice_profile.model_override` |
| voice | `coral`, `nova`, `shimmer`, `alloy`, `sage`, ... | `voice_profile.voice_id`, validated against `settings_json.allowedVoices` |
| speed | 0.25–4.0 (default 1.0; kids content 0.9–1.0) | Support varies by model; the adapter omits it when unsupported |
| instructions | "Warm, cheerful, encouraging art teacher; clear, slightly slow" | `voice_profile.tone_instructions` |
| response_format | `wav` (lossless, preferred for mixing) | `mp3`, `aac`, `flac`, `opus`, `pcm` also available |

## 8. Java implementation
```java
public record SpeechRequest(String text, VoiceSettings voice, String idempotencyKey, Long projectId, Long jobStepId) {}
public record SpeechResult(byte[] audio, String format, Long usageLogId, boolean fromCache) {}
```

### Narration segmentation
- One request per scene (intro, each scene, outro).
- Text is normalised first: numbers spelled out for young children ("3" becomes "three"), emojis and markup removed,
  whitespace collapsed.
- A request carries at most 4,096 characters (provider input limit). Longer text is split at sentence boundaries
  into sub-segments, which are concatenated.
- The idempotency key is `tts:{sceneId}:{sha256(normalizedText + voiceId + model + speed + instructions)}`.

### Generation and synchronisation flow
1. Synthesise → WAV bytes.
2. Write to scratch, then run `ffprobe` to get `duration_ms`.
3. Optionally trim leading and trailing silence: `silenceremove=start_periods=1:start_threshold=-50dB`, and the
   reverse for the end.
4. Upload to `.../v{n}/audio/narration-scene-{order}.wav`, then the `audio_asset` row, then update
   `video_scene.actual_duration_ms`.
5. `TimelineBuilder` uses `actual_duration_ms + padding` as the scene duration, never shorter than the minimum drawing
   time.

### Audio storage
WAV 24 kHz mono from the provider is kept as-is. The final mix is resampled to 48 kHz stereo AAC in Phase 9.

### Retry handling
Same policy as the text integration (429/5xx retryable). Per-scene idempotency means a retry only re-synthesises the
missing scenes.

## 9. Request/response example
```http
POST /v1/audio/speech
Authorization: Bearer ***
Content-Type: application/json

{"model":"gpt-4o-mini-tts","voice":"coral","input":"Let's start with a big round circle for the elephant's head!",
 "instructions":"Warm, cheerful, encouraging art teacher speaking to young children.","response_format":"wav"}

200 OK  (Content-Type: audio/wav, binary body)
```
Cost recording: the input character count and audio seconds are stored (`input_characters`, `audio_seconds`), and the
cost is estimated from the pricing config.

## 10. Error handling
Empty body or zero duration → validation failure → one retry. A clipped or very quiet result is detected by
`ebur128` in mixing and flagged in QC.

## 11. Testing
- Unit: text normalisation (numbers, emojis), segmentation over 4,096 chars, idempotency key stability.
- Contract: WireMock returns a fixture WAV (`fixtures/media/tone-3s.wav`).
- Mock provider: generates a 16-bit PCM WAV tone or silence with duration = words / 2.5 wps, so the pipeline works
  offline and without FFmpeg for TTS.

## 12. Deployment
The key is on the worker. Voice profiles are seeded by `V8__reference_data.sql`.

## 13. Security
No personal data in narration. AI voice disclosure is mandatory. Voice cloning of real people is **prohibited**: no
custom voice uploads in MVP.

## 14. Troubleshooting

| Symptom | Fix |
|---|---|
| Robotic or too fast for toddlers | Lower speed to 0.9, refine instructions, try another voice |
| Mispronounced words | Add a phonetic hint dictionary (`audio.pronunciations` config) applied in normalisation |
| Narration longer than the target | The timeline stretches the drawing; if the result exceeds the format max, QC `DurationCheck` fails → regenerate the script with a tighter word budget |
