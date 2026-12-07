# Phase 4: Dashboard, Category Management and Topic Management

## 1. Phase objective
Deliver the content-planning module (`catalog`): hierarchical categories, topics with duplicate prevention,
keywords, search, filtering and pagination, plus a live dashboard backed by real counts and the audit activity feed.

## 2. Scope
**In:**
- `catalog` module (services, APIs, controllers, views);
- the `TextNormalizer`, `SlugGenerator` and `SimilarityScorer` utilities;
- `FranchiseBlocklist`;
- CSV import (should);
- the dashboard with available metrics (topics, categories, recent activity; placeholders labelled "available from
  Phase X" for jobs, videos and costs);
- the feature flags page.

**Out:** AI topic suggestions (Phase 5B), projects (Phase 5+).

## 3. Prerequisites
Phase 3.

## 4. Dependencies
Phases 2 and 3.

## 5. Detailed implementation tasks
1. `shared.text`:
   - `TextNormalizer.topicKey(title)`: lowercase; strip prefixes like "how to draw", "draw a/an/the", "easy";
     remove punctuation; collapse spaces; naive singularisation of the last word (`elephants` → `elephant`); trim to
     200 characters.
   - `SlugGenerator`.
   - `SimilarityScorer`: Jaro-Winkler, implemented in place or with Apache Commons Text (record the choice).
2. `CategoryService`:
   - create and update with slug uniqueness;
   - parent selection with depth ≤ 3 and cycle prevention;
   - `prompt_guidance` and content type;
   - activate and deactivate;
   - delete only if the category has no children and no topics (otherwise suggest deactivation);
   - all actions audited.
3. `TopicService`:
   - create, update and archive;
   - status transitions (`TopicStatusPolicy`: IDEA ↔ READY → IN_PRODUCTION → PRODUCED → PUBLISHED; any → ARCHIVED
     except from IN_PRODUCTION);
   - keywords (normalised, max 15 per topic);
   - duplicate detection: exact match gives an error; similarity ≥ 0.85 within the category gives a warning with a
     "create anyway" confirmation flag;
   - `FranchiseBlocklist` check (configurable list in `application.yml`, `kidsklub.content.blocked-terms`, editable
     via settings).
4. Facades: `CategoryQueryApi`, `TopicQueryApi`, `TopicLifecycleApi` (`markInProduction`, `markProduced`,
   `markPublished`, `incrementProductionCount`), returning DTO records.
5. Controllers and views:
   - Categories: tree list (indented, with collapse), form (parent select excluding descendants), deactivate and
     delete confirm modals.
   - Topics: list with filters (category tree select, status, difficulty, age group), search (title prefix),
     pagination (20 per page, max 100), sort; detail page (keywords, production history placeholder); form with the
     duplicate warning flow.
   - CSV import (should): columns `title,category_slug,difficulty,age_group,keywords(;-separated)`, validated row by
     row, with a result report. Max 1,000 rows and 1 MB.
6. Dashboard: a `DashboardService` that aggregates through the APIs (cached 30 s). Cards show total topics (by
   status), categories, and recent activity (last 20 audit entries). Cards for later phases appear greyed out with a
   "Coming in Phase N" tooltip.
7. Settings → Feature flags page (toggle flags; audited).

## 6. Classes/packages
- `catalog.{api.*, service.CategoryService, service.TopicService, service.TopicDuplicateDetector, service.TopicStatusPolicy, service.FranchiseBlocklist, service.TopicCsvImporter, web.CategoryController, web.TopicController, web.*Form, web.*View}`
- `shared.text.*`
- `dashboard.service.DashboardService`

## 7. Database changes
None expected. If title search needs it, add an index migration.

## 8. Integration changes
None.

## 9. UI changes
Category and topic pages, dashboard cards with real counts, feature flags page.

## 10. Unit testing requirements
TextNormalizer cases ("How to Draw a Cute Elephant!" → "cute elephant"); hierarchy cycle and depth; status policy;
duplicate detector thresholds; blocklist matching (case-insensitive, word boundaries); CSV parser validation.

## 11. Integration testing requirements
MockMvc: create topic (happy path, duplicate exact, duplicate similar then confirm); role restrictions (VIEWER
read-only); pagination parameters; concurrency (two parallel creates of the same key give one success and one
mapped duplicate error).

## 12. Documentation updates
`phase-status.md`; `functional-requirements.md` (mark FR-CAT/TOP as implemented); `implementation-decisions.md`.

## 13. Acceptance criteria
- Seeded categories and topics are listable, filterable and paginated.
- Duplicate prevention works as specified.
- Deleting a category with topics is refused.
- The dashboard shows real topic and category counts and recent activity.

## 14. Completion checklist
- [ ] Text utilities
- [ ] Category CRUD + hierarchy
- [ ] Topic CRUD + duplicates + blocklist
- [ ] APIs
- [ ] UI
- [ ] CSV import (S)
- [ ] Dashboard
- [ ] Flags page
- [ ] Tests
- [ ] Docs

## 15. Known limitations
Search is prefix and LIKE only (no full-text). Production history shows no data until Phase 5+.

---

## Cursor prompt
```text
Implement PHASE 4 (Dashboard, category management, topic management) of Kids Klub Studio.

Read first: docs/01-requirements/functional-requirements.md (FR-DSH, FR-CAT, FR-TOP, FR-CFG-05),
docs/02-architecture/low-level-design.md §3.8 and §3.20, docs/02-architecture/module-dependencies.md,
docs/05-design/ui-ux-design.md, docs/05-design/sequence-diagrams.md (#1), docs/03-database/data-dictionary.md (catalog),
and docs/implementation-prompts/phase-04-dashboard-content.md. Inspect the existing code first and reuse the Phase 3
UI fragments (do not create parallel layouts).

Implement sections 5–14 of the phase file. Keep controllers thin; services transactional and audited; expose only
DTOs through catalog.api. Respect module boundaries (ArchUnit must stay green).

Finish: ./mvnw verify with results; manual check of the topic duplicate flow; update phase-status.md and docs;
list known limitations.
```
