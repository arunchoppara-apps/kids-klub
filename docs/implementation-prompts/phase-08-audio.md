# Phase 8: Voiceover and Audio Processing

## 1. Phase objective
Generate per-scene AI narration through the TTS abstraction, measure durations so the timeline uses them, manage a
licensed music and SFX library, and produce a ducked, loudness-normalised mix aligned to the timeline.

## 2. Scope
**In:**
- `SpeechSynthesisProvider` (OpenAI + mock);
- voice profiles (CRUD + preview);
- `NarrationService` + `NarrationStepHandler`;
- `MeasuredNarrationDurationProvider` (replaces the Phase 7 placeholder);
- the audio library (upload, licence metadata, attribution);
- `AudioMixService` + `AudioMixStepHandler`;
- audio previews in the UI;
- the AI-voice disclosure text configuration.

**Out:** final muxing with video (Phase 9).

## 3. Prerequisites
Phase 7 (media module, timeline).

## 4. Dependencies
Phases 5 and 7.

## 5. Detailed implementation tasks
1. `OpenAiSpeechProvider` (`POST /audio/speech`, model and voice from profile and config, `instructions`,
   `response_format` wav, optional speed) and `MockSpeechProvider` (a pure-Java 16-bit PCM WAV of estimated duration;
   a quiet 440 Hz tone, so QC can detect audio).
2. `TextForSpeechNormalizer`: numbers to words (simple English up to 1,000), strip emojis, markdown and URLs,
   collapse whitespace, and apply the pronunciation dictionary from config.
3. `NarrationService.synthesiseAll(project, version)`: per scene (including intro and outro narration), compute the
   hash; skip if an `AudioAsset` with the same key and hash exists; otherwise synthesise; split at 4,096 characters on
   sentence boundaries and concatenate. Then trim silence (FFmpeg `silenceremove`), probe the duration, store
   `narration-scene-NN.wav`, save the `AudioAsset`, and update `video_scene.actual_duration_ms`.
4. Pipeline order: VOICE_GENERATION runs **before** ANIMATION_RENDERING (already in `PipelineDefinition`; verify).
   Replace the estimated provider with `MeasuredNarrationDurationProvider` (reads `actual_duration_ms`; fails if
   missing). Remove the PLACEHOLDER marker.
5. Audio library:
   - `AudioLibraryService` uploads (mp3, wav, m4a; ≤ 50 MB; magic-byte sniffing; FFprobe check; duration) with
     **required licence fields** (type, source, URL, attribution flag and text, optional proof PDF or image, expiry);
   - list and filter by kind and mood; deactivate;
   - placeholder seed: a generated soft "pad" music track via FFmpeg `lavfi` (`sine` + `aecho`), clearly labelled
     `PLACEHOLDER – replace with licensed music`, licence type `OWN`.
6. `AudioMixService.mix(project, version, timeline)`:
   - build the narration track against the **full programme timeline** (ADR-028: template intro, scenes and outro,
     with transitions as overlaps). Place each scene's narration at the absolute `sceneStart + narrationLeadMs`.
     Prefer concatenation with generated silences of exact sample lengths over `adelay`/`amix` (it's more
     deterministic), and test the sample-exact alignment;
   - the intro jingle and the outro music are placed from the same timeline;
   - choose music: the template mood, active, licence not expired, least-recently-used in the category (variety);
   - loop or trim to the timeline duration with a fade in and out;
   - duck with `sidechaincompress`;
   - two-pass `loudnorm` to the template target;
   - write `mix.wav` (48 kHz stereo PCM) and save the `AudioAsset(MIX)` with the measured loudness.
7. Sound effects (flag `feature.sound-effects`): optional "pop" at fill starts and "sparkle" at the showcase, placed
   from timeline events.
8. Voice profiles UI: CRUD and "Preview voice" (synthesises a sample sentence, stores `sample_object_id`, plays it).
9. Project audio tab: per-scene narration players, the mix player, music track, licence and attribution, measured
   loudness.
10. Configuration: `kidsklub.youtube.disclosure-line` (used in Phase 13) is shown in settings now. The music
    attribution text is collected for the metadata builder.

## 6. Classes/packages
- `audio.{api.*, service.NarrationService, service.TextForSpeechNormalizer, service.AudioMixService, service.MusicSelector, service.AudioLibraryService, service.VoiceProfileService, job.NarrationStepHandler, job.AudioMixStepHandler, web.*}`
- `ai.integration.openai.OpenAiSpeechProvider`, `ai.integration.mock.MockSpeechProvider`
- `animation.service.MeasuredNarrationDurationProvider`

## 7. Database changes
None expected.

## 8. Integration changes
OpenAI TTS: WireMock contract. Live test optional.

## 9. UI changes
Voice profiles, audio library, project audio tab.

## 10. Unit testing requirements
Normaliser cases; segmentation; hash stability; music selection rules (expired licence excluded, LRU); filter-graph
construction for the mix (golden argument list).

## 11. Integration testing requirements
- FFmpeg-enabled: mix narration (tones) and music; assert duration equals the timeline duration ±20 ms, and
  integrated loudness within ±1 LU of target (via `ebur128`).
- Narration step idempotency: a second run makes no provider calls.
- WireMock TTS success and 429.

## 12. Documentation updates
`phase-status.md` (+ integration table); `text-to-speech-integration.md` notes; `implementation-decisions.md`
(alignment approach).

## 13. Acceptance criteria
- Scene durations follow the measured narration.
- The mix is ducked and normalised.
- The licence is recorded for every music track used.
- Previews play in the UI.

## 14. Completion checklist
- [ ] TTS adapters
- [ ] Normaliser
- [ ] Narration step
- [ ] Measured durations
- [ ] Library + licences
- [ ] Mixer + loudnorm
- [ ] SFX (flag)
- [ ] Voice UI
- [ ] Audio tab
- [ ] Tests
- [ ] Docs

## 15. Known limitations
The placeholder music must be replaced with licensed tracks before production. There is no word-level alignment or
captions yet.

---

## Cursor prompt
```text
Implement PHASE 8 (Voiceover and audio processing) of Kids Klub Studio.
Read: docs/04-integrations/text-to-speech-integration.md, docs/04-integrations/ffmpeg-integration.md §7.3,
docs/05-design/video-generation-workflow.md §3, docs/02-architecture/low-level-design.md §3.12,
docs/05-design/sequence-diagrams.md (#6), docs/01-requirements/functional-requirements.md (FR-AUD),
and docs/implementation-prompts/phase-08-audio.md. Inspect existing code (media, animation timeline, ai) first.
Implement sections 5–14; replace the Phase 7 estimated-duration placeholder with measured durations.
Licence metadata is mandatory for every audio track. No real API calls in normal tests.
Finish: ./mvnw verify results (FFmpeg tests ran?), loudness measurements, update phase-status.md and docs.
```
