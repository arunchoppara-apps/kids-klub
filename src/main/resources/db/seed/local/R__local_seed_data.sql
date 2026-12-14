-- Categories (idempotent via fixed public_id)
INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, prompt_guidance, icon,
  display_order, active, created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000001', NULL, 'Animals', 'animals', 'Friendly animals from farm, jungle and home', 'DRAWING',
  'Use round, friendly shapes and big eyes. Never scary or aggressive poses.', 'bi-emoji-smile', 1, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM art_category WHERE public_id = '10000000-0000-0000-0000-000000000001');

INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, prompt_guidance, icon,
  display_order, active, created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000002', NULL, 'Birds', 'birds', 'Common and colourful birds', 'DRAWING',
  'Simple body ovals, triangle beaks, clear wing shapes.', 'bi-feather', 2, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM art_category WHERE public_id = '10000000-0000-0000-0000-000000000002');

INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, prompt_guidance, icon,
  display_order, active, created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000003', NULL, 'Fruits', 'fruits', 'Fruits with cute faces optional', 'DRAWING',
  'Basic geometric shapes; optional smiling faces for ages 3-5.', 'bi-apple', 3, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM art_category WHERE public_id = '10000000-0000-0000-0000-000000000003');

INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, prompt_guidance, icon,
  display_order, active, created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000004', NULL, 'Vegetables', 'vegetables', 'Everyday vegetables', 'DRAWING', NULL, 'bi-flower1', 4, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM art_category WHERE public_id = '10000000-0000-0000-0000-000000000004');

INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, prompt_guidance, icon,
  display_order, active, created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000005', NULL, 'Vehicles', 'vehicles', 'Cars, trucks, trains, boats, planes', 'DRAWING',
  'Use rectangles and circles; side view; wheels last.', 'bi-truck', 5, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM art_category WHERE public_id = '10000000-0000-0000-0000-000000000005');

INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, prompt_guidance, icon,
  display_order, active, created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000006', NULL, 'Cartoon Characters', 'cartoon-characters', 'ORIGINAL characters only (no franchises)', 'DRAWING',
  'Invent original characters. Never reference existing franchises or trademarks.', 'bi-stars', 6, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM art_category WHERE public_id = '10000000-0000-0000-0000-000000000006');

INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, prompt_guidance, icon,
  display_order, active, created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000007', NULL, 'Festivals', 'festivals', 'Seasonal and festival artwork', 'DRAWING',
  'Inclusive, culturally respectful depictions; no religious figures.', 'bi-balloon', 7, TRUE, '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM art_category WHERE public_id = '10000000-0000-0000-0000-000000000007');

-- Subcategories
INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, display_order, active,
  created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000011', c.id, 'Jungle Animals', 'jungle-animals', 'Elephants, lions, monkeys', 'DRAWING', 1, TRUE,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM art_category c
WHERE c.slug = 'animals'
  AND NOT EXISTS (SELECT 1 FROM art_category WHERE public_id = '10000000-0000-0000-0000-000000000011');

INSERT INTO art_category (public_id, parent_id, name, slug, description, content_type, display_order, active,
  created_at, updated_at, created_by, updated_by, version)
SELECT '10000000-0000-0000-0000-000000000012', c.id, 'Farm Animals', 'farm-animals', 'Cows, pigs, hens', 'DRAWING', 2, TRUE,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM art_category c
WHERE c.slug = 'animals'
  AND NOT EXISTS (SELECT 1 FROM art_category WHERE public_id = '10000000-0000-0000-0000-000000000012');

-- Topics
INSERT INTO art_topic (public_id, category_id, title, normalized_key, difficulty, age_group, status, source,
  production_count, created_at, updated_at, created_by, updated_by, version)
SELECT '20000000-0000-0000-0000-000000000001', c.id, 'Cute Elephant', 'cute elephant', 'EASY', 'AGE_3_5', 'READY', 'MANUAL', 0,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM art_category c
WHERE c.slug = 'jungle-animals'
  AND NOT EXISTS (SELECT 1 FROM art_topic WHERE public_id = '20000000-0000-0000-0000-000000000001');

INSERT INTO art_topic (public_id, category_id, title, normalized_key, difficulty, age_group, status, source,
  production_count, created_at, updated_at, created_by, updated_by, version)
SELECT '20000000-0000-0000-0000-000000000002', c.id, 'Happy Cow', 'happy cow', 'EASY', 'AGE_3_5', 'READY', 'MANUAL', 0,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM art_category c
WHERE c.slug = 'farm-animals'
  AND NOT EXISTS (SELECT 1 FROM art_topic WHERE public_id = '20000000-0000-0000-0000-000000000002');

INSERT INTO art_topic (public_id, category_id, title, normalized_key, difficulty, age_group, status, source,
  production_count, created_at, updated_at, created_by, updated_by, version)
SELECT '20000000-0000-0000-0000-000000000003', c.id, 'Red Apple', 'red apple', 'EASY', 'AGE_3_5', 'READY', 'MANUAL', 0,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM art_category c
WHERE c.slug = 'fruits'
  AND NOT EXISTS (SELECT 1 FROM art_topic WHERE public_id = '20000000-0000-0000-0000-000000000003');

INSERT INTO art_topic (public_id, category_id, title, normalized_key, difficulty, age_group, status, source,
  production_count, created_at, updated_at, created_by, updated_by, version)
SELECT '20000000-0000-0000-0000-000000000004', c.id, 'Fire Truck', 'fire truck', 'MEDIUM', 'AGE_6_8', 'READY', 'MANUAL', 0,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM art_category c
WHERE c.slug = 'vehicles'
  AND NOT EXISTS (SELECT 1 FROM art_topic WHERE public_id = '20000000-0000-0000-0000-000000000004');

INSERT INTO art_topic (public_id, category_id, title, normalized_key, difficulty, age_group, status, source,
  production_count, created_at, updated_at, created_by, updated_by, version)
SELECT '20000000-0000-0000-0000-000000000005', c.id, 'Parrot on a Branch', 'parrot on branch', 'MEDIUM', 'AGE_6_8', 'READY', 'MANUAL', 0,
  '2026-01-01 00:00:00','2026-01-01 00:00:00','system','system',0
FROM art_category c
WHERE c.slug = 'birds'
  AND NOT EXISTS (SELECT 1 FROM art_topic WHERE public_id = '20000000-0000-0000-0000-000000000005');

INSERT INTO topic_keyword (topic_id, keyword)
SELECT t.id, 'elephant' FROM art_topic t WHERE t.normalized_key = 'cute elephant'
  AND NOT EXISTS (SELECT 1 FROM topic_keyword tk WHERE tk.topic_id = t.id AND tk.keyword = 'elephant');

INSERT INTO topic_keyword (topic_id, keyword)
SELECT t.id, 'easy drawing' FROM art_topic t WHERE t.normalized_key = 'cute elephant'
  AND NOT EXISTS (SELECT 1 FROM topic_keyword tk WHERE tk.topic_id = t.id AND tk.keyword = 'easy drawing');

INSERT INTO topic_keyword (topic_id, keyword)
SELECT t.id, 'drawing for kids' FROM art_topic t WHERE t.normalized_key = 'cute elephant'
  AND NOT EXISTS (SELECT 1 FROM topic_keyword tk WHERE tk.topic_id = t.id AND tk.keyword = 'drawing for kids');