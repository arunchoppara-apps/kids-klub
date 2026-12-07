# Indexing Strategy

## Principles
1. Every FK column is indexed. MySQL creates an index automatically if none exists. H2 also indexes FKs. Composite
   indexes that start with the FK column satisfy this.
2. Composite indexes follow **equality columns first, then range/sort columns**.
3. Unique constraints double as indexes (business keys, guards).
4. Avoid indexing low-cardinality booleans alone.
5. Review with `EXPLAIN` on MySQL during Phase 2 (repository tests with Testcontainers), and again in Phase 17 with
   real data volumes.

## Hot queries and supporting indexes

| Query (module) | SQL shape | Index |
|---|---|---|
| Claim candidates (job) | `WHERE status='READY' AND resource_class=? AND (not_before IS NULL OR not_before<=?) ORDER BY priority, id LIMIT n` | `idx_job_step_claim (status, resource_class, priority, not_before)` |
| Stale lease recovery (job) | `WHERE status='RUNNING' AND lease_expires_at < ?` | `idx_job_step_lease (status, lease_expires_at)` |
| Job list (job) | `WHERE status IN (...) ORDER BY priority, created_at` | `idx_video_job_status` |
| Jobs of project | `WHERE project_id=? ORDER BY created_at DESC` | `idx_video_job_project` |
| Topic list filter (catalog) | `WHERE category_id=? AND status=?` paginated | `idx_art_topic_category_status` |
| Topic duplicate check | `WHERE category_id=? AND normalized_key=?` | `uk_art_topic_category_key` |
| Topic search | `WHERE title LIKE 'ele%'` | `idx_art_topic_title` (prefix only; full-text search is a Phase 17 option) |
| Approval queue (quality) | `video_project WHERE status='PENDING_APPROVAL' ORDER BY updated_at` | `idx_video_project_status` |
| Active script/artwork | `WHERE project_id=? AND active=TRUE` | `idx_content_script_active`, `idx_artwork_active` |
| Due schedules (calendar) | `WHERE status='PENDING' AND upload_at <= ?` | `idx_ps_due` |
| Calendar view | `WHERE channel_id=? AND slot_at BETWEEN ? AND ?` | `idx_ps_channel_slot` |
| AI cost by month (dashboard) | `WHERE created_at BETWEEN ? AND ?` SUM(cost) | `idx_ai_usage_created` |
| AI cache lookup | `WHERE idempotency_key=? AND status='SUCCESS'` | `idx_ai_usage_idem` |
| Audit by entity | `WHERE entity_type=? AND entity_public_id=?` | `idx_audit_entity` |
| Analytics roll-up | `WHERE snapshot_date BETWEEN ? AND ?` | `idx_vas_date`, `uk_vas` |
| Orphan cleanup | `stored_object WHERE status='PENDING_DELETE' AND retain_until < ?` | `idx_stored_object_status` |

## Expected volumes (year 1)

| Table | Rows/yr | Comment |
|---|---|---|
| art_topic | ~2,000 | small |
| video_project | ~2,500 | small |
| video_job_step | ~40,000 | moderate; purge policy |
| drawing_path | ~150,000 | 60 strokes × 2,500 |
| ai_usage_log | ~30,000 | `response_body` cleared after 90 days |
| audit_log | ~100,000 | archive after 2 years |
| video_analytics_snapshot | ~500,000 | 1,500 videos × 365 days; consider monthly roll-up tables in Phase 17 |

All volumes are trivially handled by MySQL on a 4 GB VPS with proper indexes.
