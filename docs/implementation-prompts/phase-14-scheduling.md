# Phase 14: Publishing Calendar and Scheduling

> Revised by the architecture review (2026-12-07):
> - aligned with LLD §3.18 and the V7 tables (`publishing_rule`, `publishing_rule_category`, `publishing_schedule`);
> - one scheduling strategy (ADR-024);
> - schedulers run on the web role.

## 1. Phase objective
Plan and automate publishing:
- recurring publishing rules per channel;
- concrete schedule slots;
- timezone-aware scheduling using YouTube `publishAt`, with an upload in advance at `upload_at`;
- rescheduling and unscheduling;
- conflict prevention and quota-aware planning.

## 2. Scope
**In:** `PublishingRuleService`, `SlotGenerator`, `ScheduleService`, `AutoFillService` (suggestions only),
`PublishingScheduler` (web role, ShedLock), reschedule and unschedule via `videos.update`, the calendar UI and the
quota forecast.

**Out:** analytics.

## 3. Prerequisites
Phase 13. Scheduling requires `youtube.api-audited=true` for real channels, because `publishAt` needs a video that
can become public. Before the audit, the calendar can still plan **manual** releases (ADR-024).

## 4. Dependencies
Phase 13.

## 5. Detailed implementation tasks
1. `PublishingRuleService`: CRUD for `publishing_rule` (channel, name, format, `days_of_week` such as `MON,WED,FRI`,
   `local_time` in the channel time zone, `auto_fill`, active) plus the category rotation in
   `publishing_rule_category` (position order).
2. `SlotGenerator`: expands the active rules into UTC instants for the next N days (default 28) with
   `ZonedDateTime` in the channel `time_zone`. DST-safe: a nonexistent local time shifts forward, and an ambiguous
   one uses the earlier offset (document and test this).
3. `ScheduleService`:
   - `schedule(projectId, channelId, slotAt, ruleId?)`:
     - preconditions: the project is APPROVED, with frozen metadata and a publishable QC; the channel is CONNECTED;
       `slotAt ≥ now + upload_lead_time + 15 min`; `youtube.api-audited=true` (otherwise the schedule is created in
       **manual mode**, which raises a reminder alert at `upload_at` instead of a job);
     - `upload_at = slotAt − channel.upload_lead_time_minutes`;
     - the guards `active_project_guard = projectId` and `active_slot_guard = "{channelId}:{epochSecond(slotAt)}"`
       (a unique violation becomes `ConflictException`);
     - the project becomes SCHEDULED; audited;
   - `reschedule(scheduleId, newSlotAt)`:
     - status PENDING: update the slot, `upload_at` and the slot guard;
     - status SCHEDULED_ON_YOUTUBE: `videos.update(part=status, publishAt=newSlotAt)` (50 units, `force-ssl` scope),
       then update the row;
   - `unschedule(scheduleId)`:
     - status PENDING: CANCELLED, guards cleared, project back to APPROVED;
     - status SCHEDULED_ON_YOUTUBE: `videos.update` to `privacyStatus=private` with no `publishAt`, then CANCELLED and
       the project back to APPROVED (the video stays private on YouTube; the UI notes this).
4. `PublishingScheduler` (web role, ShedLock, every 60 s):
   - selects `status=PENDING AND upload_at <= now`, and **re-validates** the preconditions for each (QC publishable,
     metadata frozen, channel CONNECTED, quota forecast OK);
   - calls `PublishingService.publishScheduled(scheduleId)`, which creates a PUBLISH job with `publishAt = slot_at`,
     and sets status UPLOADING plus `job_id`;
   - if the upload finishes after `slot_at`, upload **private without `publishAt`**, raise an alert, and set the
     status to MISSED (a late video is never auto-published, consistent with sequence diagram #12);
   - schedules still PENDING after `slot_at` (for example while the channel needs re-auth) become MISSED with an
     alert.
5. Status sync: after `slot_at`, a light check (`videos.list status`, 1 unit) sets PUBLISHED when the video is
   public. The project becomes PUBLISHED.
6. `AutoFillService` (S, `auto_fill` rules only): proposes backlog projects for empty slots, rotating categories per
   `publishing_rule_category`, with no same-category repeat within N slots and no duplicate topic within 30 days.
   **The proposals require user confirmation**; nothing is scheduled automatically.
7. Quota forecast: per Pacific day, planned uploads × the configured cost compared with the budget. Warn above 80 %
   and block slots that would exceed it.
8. Calendar UI (`CalendarController`):
   - a server-rendered month and week grid, plus a JSON endpoint;
   - vanilla JS drag-to-reschedule (S) with CSRF and server validation, reverting on error;
   - a side panel listing the approved backlog;
   - the times are shown in the channel time zone, with the UTC tooltip;
   - no third-party calendar library is needed (ADR-017; this avoids licence and complexity concerns).

## 6. Classes/packages
`calendar.{domain.PublishingRule, domain.PublishingRuleCategory, domain.PublishingSchedule, service.PublishingRuleService, service.SlotGenerator, service.ScheduleService, service.AutoFillService, service.QuotaForecastService, job.PublishingScheduler, web.CalendarController}`. Calls into `publishing.api.PublishingApi`.

## 7. Database changes
None (V7 includes everything, plus the `MISSED` status added by the review).

## 8. Integration changes
YouTube `videos.update` (reschedule and unschedule) and `videos.list` (status sync).

## 9. UI changes
Calendar page, rules management on the channel detail page, backlog panel, quota forecast bar.

## 10. Unit testing requirements
- `SlotGenerator` DST cases (America/New_York spring-forward and fall-back; Asia/Kolkata, which has no DST).
- Guard key format.
- Lead-time validation.
- Auto-fill rotation and non-repetition.
- Quota forecast.
- Manual mode when unaudited.

## 11. Integration testing requirements
- Two threads scheduling the same slot: exactly one succeeds (unique guard on both H2 and MySQL).
- Scheduler with a fixed `Clock`: due, late-upload and missed cases.
- QC revoked between scheduling and dispatch: dispatch is refused.
- WireMock `publishAt` upload, plus `videos.update` reschedule and unschedule.

## 12. Documentation updates
`phase-status.md`; `youtube-integration.md §8.6`; `ui-ux-design.md` (calendar).

## 13. Acceptance criteria
- **Milestone M4 (complete):** a scheduled video uploads at `upload_at` and goes public at `slot_at` on the test
  channel. If unaudited, the manual-mode reminder fires instead.
- Reschedule and unschedule work.
- No double booking.
- Late videos are never auto-published.

## 14. Completion checklist
- [ ] Rules + categories
- [ ] Slot generator
- [ ] Schedule service + guards
- [ ] Scheduler (web role)
- [ ] Status sync
- [ ] Auto-fill (suggest only)
- [ ] Quota forecast
- [ ] Calendar UI
- [ ] Tests
- [ ] Docs

## 15. Known limitations
The upload consumes quota at `upload_at`, not at `slot_at`. The calendar shows one channel at a time in the first
version.

---

## Cursor prompt
```text
Implement PHASE 14 (Publishing calendar and scheduling) of Kids Klub Studio.
Read: docs/architecture-review.md, docs/04-integrations/youtube-integration.md (§4, §8.2, §8.6),
docs/02-architecture/architecture-decisions.md (ADR-016, 023, 024), docs/02-architecture/low-level-design.md §3.18,
docs/05-design/sequence-diagrams.md (#12), docs/03-database/schema-ddl.md (V7, guard semantics),
docs/02-architecture/diagrams/state-machines.md (schedule), and docs/implementation-prompts/phase-14-scheduling.md.
Inspect existing code first. Implement sections 5–14 with the single publishAt strategy. Store UTC; display the channel
time zone. Re-validate QC/metadata/channel/quota at dispatch. Auto-fill only proposes; nothing is scheduled silently.
Finish: ./mvnw verify results, update phase-status.md and docs.
```
