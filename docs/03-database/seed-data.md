# Seed and Reference Data

Timestamps use a fixed literal in SQL seeds for determinism. `public_id` values are fixed UUIDs, so tests can
reference them.

## 1. `V8__reference_data.sql` (all environments)

```sql
-- Default templates (settings_json abbreviated here; full JSON in video-generation-workflow.md §4)
INSERT INTO video_template (public_id, name, format, width, height, fps, min_duration_sec, max_duration_sec,
  settings_json, youtube_category_id, made_for_kids, contains_synthetic_media, is_default, active,
  created_at, updated_at, created_by, updated_by, version)
VALUES
('00000000-0000-0000-0000-000000000101', 'Default Short (9:16)', 'SHORT', 1080, 1920, 30, 20, 60,
  '{"encoding":{"videoCodec":"libx264","profile":"high","pixFmt":"yuv420p","crf":20,"preset":"medium","audioCodec":"aac","audioBitrate":"192k","audioSampleRate":48000},"pacing":{"minStrokeMs":250,"maxStrokeSpeedPx":900,"fillMs":700,"stageHoldMs":400},"intro":{"type":"LOGO_STING","durationMs":1500},"outro":{"type":"CARD","durationMs":2000},"overlays":{"stepNumbers":true},"transitions":{"type":"fade","durationMs":300},"loudness":{"targetLufs":-14,"truePeak":-1.5}}',
  '27', TRUE, FALSE, TRUE, TRUE, '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0),
('00000000-0000-0000-0000-000000000102', 'Default Standard (16:9)', 'STANDARD', 1920, 1080, 30, 180, 480,
  '{"encoding":{"videoCodec":"libx264","profile":"high","pixFmt":"yuv420p","crf":20,"preset":"medium","audioCodec":"aac","audioBitrate":"192k","audioSampleRate":48000},"pacing":{"minStrokeMs":500,"maxStrokeSpeedPx":500,"fillMs":1500,"stageHoldMs":1200},"intro":{"type":"LOGO_STING","durationMs":4000},"outro":{"type":"CARD","durationMs":8000},"overlays":{"stepNumbers":true,"stepTitles":true},"transitions":{"type":"fade","durationMs":500},"loudness":{"targetLufs":-14,"truePeak":-1.5}}',
  '27', TRUE, FALSE, TRUE, TRUE, '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0),
('00000000-0000-0000-0000-000000000103', 'Default Compilation (16:9)', 'COMPILATION', 1920, 1080, 30, 600, 1800,
  '{"encoding":{"videoCodec":"libx264","profile":"high","pixFmt":"yuv420p","crf":21,"preset":"medium","audioCodec":"aac","audioBitrate":"192k","audioSampleRate":48000},"chapterCards":true,"transitions":{"type":"fade","durationMs":800},"loudness":{"targetLufs":-14,"truePeak":-1.5}}',
  '27', TRUE, FALSE, TRUE, TRUE, '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0);

-- Voice profiles
INSERT INTO voice_profile (public_id, name, provider_type, voice_id, language, speed, tone_instructions,
  output_format, is_default, active, created_at, updated_at, created_by, updated_by, version)
VALUES
('00000000-0000-0000-0000-000000000201', 'Friendly Teacher (OpenAI coral)', 'OPENAI', 'coral', 'en-US', 1.00,
  'Warm, cheerful and encouraging, like a kind art teacher speaking to young children. Clear and slightly slow.',
  'wav', TRUE, TRUE, '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0),
('00000000-0000-0000-0000-000000000202', 'Mock Voice', 'MOCK', 'mock', 'en-US', 1.00, NULL,
  'wav', FALSE, TRUE, '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0);

-- AI provider configurations (model names are EXAMPLES; verify current models before enabling)
INSERT INTO ai_provider_configuration (public_id, name, provider_type, capability, base_url, model, api_key_ref,
  timeout_seconds, max_retries, priority, enabled, settings_json, created_at, updated_at, created_by, updated_by, version)
VALUES
('00000000-0000-0000-0000-000000000301', 'OpenAI Text',   'OPENAI', 'TEXT',   'https://api.openai.com/v1', 'gpt-4.1-mini',    'OPENAI_API_KEY', 120, 3, 10, FALSE, '{"temperature":0.7}', '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0),
('00000000-0000-0000-0000-000000000302', 'OpenAI Image',  'OPENAI', 'IMAGE',  'https://api.openai.com/v1', 'gpt-image-1',     'OPENAI_API_KEY', 180, 2, 10, FALSE, '{"quality":"medium","size":"1536x1024"}', '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0),
('00000000-0000-0000-0000-000000000303', 'OpenAI Speech', 'OPENAI', 'SPEECH', 'https://api.openai.com/v1', 'gpt-4o-mini-tts', 'OPENAI_API_KEY', 120, 3, 10, FALSE, '{"responseFormat":"wav"}', '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0),
('00000000-0000-0000-0000-000000000311', 'Mock Text',   'MOCK', 'TEXT',   NULL, 'mock', NULL, 5, 0, 1000, TRUE, NULL, '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0),
('00000000-0000-0000-0000-000000000312', 'Mock Image',  'MOCK', 'IMAGE',  NULL, 'mock', NULL, 5, 0, 1000, TRUE, NULL, '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0),
('00000000-0000-0000-0000-000000000313', 'Mock Speech', 'MOCK', 'SPEECH', NULL, 'mock', NULL, 5, 0, 1000, TRUE, NULL, '2026-01-01 00:00:00', '2026-01-01 00:00:00', 'system', 'system', 0);

-- Application configuration & feature flags
INSERT INTO application_configuration (config_key, config_value, value_type, category, description, editable,
  created_at, updated_at, created_by, updated_by, version) VALUES
('feature.gate.script-review',  'false', 'BOOLEAN', 'FEATURE', 'Pause production after script generation for review', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('feature.gate.artwork-review', 'true',  'BOOLEAN', 'FEATURE', 'Pause production after artwork generation for review (default ON, ADR-026)', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('feature.artwork-critic',      'false', 'BOOLEAN', 'FEATURE', 'Advisory vision-model scoring of artwork candidates (ADR-026)', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('feature.youtube-publish',     'false', 'BOOLEAN', 'FEATURE', 'Allow real YouTube API uploads (otherwise dry-run only)', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('youtube.api-audited',         'false', 'BOOLEAN', 'YOUTUBE', 'Set TRUE only after the YouTube API audit is approved; enables public/scheduled publishing (ADR-024)', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('feature.raster-hero-image',   'false', 'BOOLEAN', 'FEATURE', 'Generate raster hero images for thumbnails', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('feature.compilation',         'false', 'BOOLEAN', 'FEATURE', 'Enable compilation videos', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('feature.sound-effects',       'false', 'BOOLEAN', 'FEATURE', 'Enable sound effects in mixes', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('ai.spend.daily-cap-usd',      '10.00', 'DECIMAL', 'AI', 'Daily AI spend cap (USD)', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('ai.spend.monthly-cap-usd',    '150.00','DECIMAL', 'AI', 'Monthly AI spend cap (USD)', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('approval.four-eyes',          'false', 'BOOLEAN', 'GENERAL', 'Producer cannot approve own video', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('qc.blank-frame.max-seconds',  '1.0',   'DECIMAL', 'VIDEO', 'Max continuous black duration allowed', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('qc.freeze.max-seconds',       '6.0',   'DECIMAL', 'VIDEO', 'Max frozen segment duration (holds are intentional; showcase excluded)', TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0);
```

## 2. `R__local_seed_data.sql` (local/dev only)

```sql
-- Categories
INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, prompt_guidance, icon,
  display_order, active, created_at, updated_at, created_by, updated_by, version) VALUES
('10000000-0000-0000-0000-000000000001', NULL, 'Animals', 'animals', 'Friendly animals from farm, jungle and home', 'DRAWING',
  'Use round, friendly shapes and big eyes. Never scary or aggressive poses.', 'bi-emoji-smile', 1, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('10000000-0000-0000-0000-000000000002', NULL, 'Birds', 'birds', 'Common and colourful birds', 'DRAWING',
  'Simple body ovals, triangle beaks, clear wing shapes.', 'bi-feather', 2, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('10000000-0000-0000-0000-000000000003', NULL, 'Fruits', 'fruits', 'Fruits with cute faces optional', 'DRAWING',
  'Basic geometric shapes; optional smiling faces for ages 3-5.', 'bi-apple', 3, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('10000000-0000-0000-0000-000000000004', NULL, 'Vegetables', 'vegetables', 'Everyday vegetables', 'DRAWING', NULL, 'bi-flower1', 4, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('10000000-0000-0000-0000-000000000005', NULL, 'Vehicles', 'vehicles', 'Cars, trucks, trains, boats, planes', 'DRAWING',
  'Use rectangles and circles; side view; wheels last.', 'bi-truck', 5, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('10000000-0000-0000-0000-000000000006', NULL, 'Cartoon Characters', 'cartoon-characters', 'ORIGINAL characters only (no franchises)', 'DRAWING',
  'Invent original characters. Never reference existing franchises or trademarks.', 'bi-stars', 6, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0),
('10000000-0000-0000-0000-000000000007', NULL, 'Festivals', 'festivals', 'Seasonal and festival artwork', 'DRAWING',
  'Inclusive, culturally respectful depictions; no religious figures.', 'bi-balloon', 7, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0);

-- Subcategories
INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, display_order, active,
  created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000011', id, 'Jungle Animals', 'jungle-animals', 'Elephants, lions, monkeys', 'DRAWING', 1, TRUE,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0 FROM art_category WHERE slug='animals';
INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, display_order, active,
  created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000012', id, 'Farm Animals', 'farm-animals', 'Cows, pigs, hens', 'DRAWING', 2, TRUE,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0 FROM art_category WHERE slug='animals';

-- Topics
INSERT INTO art_topic (public_id, category_id, title, normalized_key, difficulty, age_group, status, source,
  production_count, created_at, updated_at, created_by, updated_by, version)
SELECT '20000000-0000-0000-0000-000000000001', id, 'Cute Elephant', 'cute elephant', 'EASY', 'AGE_3_5', 'READY', 'MANUAL', 0,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0 FROM art_category WHERE slug='jungle-animals';
INSERT INTO art_topic (public_id, category_id, title, normalized_key, difficulty, age_group, status, source,
  production_count, created_at, updated_at, created_by, updated_by, version)
SELECT '20000000-0000-0000-0000-000000000002', id, 'Happy Cow', 'happy cow', 'EASY', 'AGE_3_5', 'READY', 'MANUAL', 0,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0 FROM art_category WHERE slug='farm-animals';
INSERT INTO art_topic (public_id, category_id, title, normalized_key, difficulty, age_group, status, source,
  production_count, created_at, updated_at, created_by, updated_by, version)
SELECT '20000000-0000-0000-0000-000000000003', id, 'Red Apple', 'red apple', 'EASY', 'AGE_3_5', 'READY', 'MANUAL', 0,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0 FROM art_category WHERE slug='fruits';
INSERT INTO art_topic (public_id, category_id, title, normalized_key, difficulty, age_group, status, source,
  production_count, created_at, updated_at, created_by, updated_by, version)
SELECT '20000000-0000-0000-0000-000000000004', id, 'Fire Truck', 'fire truck', 'MEDIUM', 'AGE_6_8', 'READY', 'MANUAL', 0,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0 FROM art_category WHERE slug='vehicles';
INSERT INTO art_topic (public_id, category_id, title, normalized_key, difficulty, age_group, status, source,
  production_count, created_at, updated_at, created_by, updated_by, version)
SELECT '20000000-0000-0000-0000-000000000005', id, 'Parrot on a Branch', 'parrot on branch', 'MEDIUM', 'AGE_6_8', 'READY', 'MANUAL', 0,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0 FROM art_category WHERE slug='birds';

INSERT INTO topic_keyword (topic_id, keyword) SELECT id, 'elephant' FROM art_topic WHERE normalized_key='cute elephant';
INSERT INTO topic_keyword (topic_id, keyword) SELECT id, 'easy drawing' FROM art_topic WHERE normalized_key='cute elephant';
INSERT INTO topic_keyword (topic_id, keyword) SELECT id, 'drawing for kids' FROM art_topic WHERE normalized_key='cute elephant';
```

Note on repeatable migrations: `R__` scripts re-run when their checksum changes. Write them idempotently. Either
prefix them with deletes of seed rows by fixed `public_id`, or use `INSERT ... SELECT ... WHERE NOT EXISTS`. Phase 2
must pick one approach and document it. The recommended one is `WHERE NOT EXISTS`, because it is portable across H2
and MySQL.

## 3. Test fixtures (`src/test/resources/fixtures/`)
- `ai/lesson-script-elephant-short.json`, `ai/lesson-script-elephant-standard.json`
- `ai/drawing-plan-elephant.json` (≈ 35 strokes, 5 stages), `ai/drawing-plan-invalid-*.json` (out-of-bounds, bad path, too many strokes)
- `media/tone-3s.wav`, `media/black-5s.mp4`, `media/valid-short-10s.mp4` (generated by test setup with FFmpeg when available, marked `@EnabledIf("ffmpegAvailable")`)
- `youtube/videos-insert-response.json`, `youtube/analytics-report.json`
- `openai/chat-completion-structured.json`, `openai/error-429.json`
