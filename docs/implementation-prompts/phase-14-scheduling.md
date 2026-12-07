# Phase 14: Publishing Calendar and Scheduling

## 1. Phase objective
Plan and automate publishing: a content calendar with schedule slots per channel, timezone-aware scheduling, and two
strategies (app-triggered publish at the slot time, or an upload in advance as private with `publishAt`). Add
rescheduling, cancellation, conflict prevention and quota-aware planning.

## 2. Scope
**In:**
- `calendar` module (`publishing_schedule` CRUD, guards, recurring slot rules, calendar UI with a month and week
  view, drag-to-reschedule);
- `ScheduledPublishDispatcher` (ShedLock);
- the `publishAt` strategy;
- quota forecasting;
- notifications.

**Out:** analytics.

## 3. Prerequisites
Phase 13.

## 4. Dependencies
Phase 13.

## 5. Detailed implementation tasks
1. `ScheduleService`:
   - `schedule(projectId, channelId, slotTime (Instant from the channel timezone), strategy)`;
   - preconditions: the project is APPROVED with a publishable QC; the channel is CONNECTED; no other active schedule
     for the project (`active_project_guard`); the slot is free on the channel (`active_slot_guard =
     channelId:epochSecond`); the time is ≥ now + the minimum lead (config, 15 min);
   - project status SCHEDULED; audit;
   - `reschedule` (changes the slot and checks guards), `cancel` (project back to APPROVED; guards cleared).
2. Strategies:
   - `APP_TRIGGERED` (default): the dispatcher triggers `PublishService.publishNow` at slot time;
   - `YOUTUBE_PUBLISH_AT`: upload immediately (or at T-24 h) as private with `status.publishAt` (RFC 3339 UTC), then
     verify and mark SCHEDULED_ON_YOUTUBE; a reschedule calls `videos.update` (50 units), a cancel sets the video
     private with no `publishAt`;
   - selected per channel default and overridable per schedule; document the trade-offs in the UI help.
3. `ScheduledPublishDispatcher` (worker role, ShedLock, every 60 s): finds due schedules (`slot_time ≤ now`, status
   PENDING); re-validates the preconditions (QC still publishable, channel OK, quota); creates the PUBLISH job;
   schedule status DISPATCHED (to PUBLISHED or FAILED by events). Missed slots (node down) within a configured grace
   period (2 h) are dispatched late with a warning; beyond it, MISSED with an alert, never auto-published silently.
4. Recurring slot rules (`schedule_slot_rule`: channel, days of week, local time, format; e.g. Mon/Wed/Fri 16:00
   IST): "Auto-fill next N weeks" suggests assignments from the approved backlog (round-robin categories to avoid
   repetition; no two of the same topic within N days), requiring user confirmation; never automatic without
   confirmation.
5. Quota forecasting: per day, the planned publishes × cost vs the limit; warns when a day exceeds 80 % and blocks
   slots that would exceed it.
6. Calendar UI (FullCalendar via WebJar, or a lightweight custom grid; choose one, considering licences, and document
   it): month and week views in the channel timezone (switchable); event colours by status; drag-and-drop calls the
   reschedule endpoint (CSRF) with server validation, reverting on error; a side panel with the approved backlog
   (drag onto the calendar to schedule).
7. Notifications: a schedule fails or is missed; a schedule is published (in-app).
8. Timezone handling: all storage in UTC; the display uses the channel `timezone` (IANA); DST tests with
   America/New_York.

## 6. Classes/packages
`calendar.{api.CalendarApi, domain.PublishingSchedule, domain.ScheduleSlotRule, service.ScheduleService, service.SlotSuggestionService, service.QuotaForecastService, job.ScheduledPublishDispatcher, web.CalendarController, web.CalendarRestController (JSON for calendar events)}`

## 7. Database changes
`schedule_slot_rule` (if not in V7): add via a new migration (id, channel_id FK, days_mask, local_time, format,
active, timestamps).

## 8. Integration changes
YouTube `videos.update` (reschedule or cancel for the `publishAt` strategy).

## 9. UI changes
Calendar page, backlog panel, slot rules on the channel detail page, quota forecast bar.

## 10. Unit testing requirements
Guard semantics (double booking is prevented); lead time; DST conversion; suggestion fairness and non-repetition;
quota forecast.

## 11. Integration testing requirements
- Concurrent scheduling of the same slot from two threads: exactly one succeeds (unique guard).
- Dispatcher with a fixed `Clock`: due, grace and missed cases.
- QC revoked between scheduling and dispatch: dispatch is refused.
- WireMock `publishAt` upload and update.

## 12. Documentation updates
`phase-status.md`; `youtube-integration.md` (scheduling strategies); `ui-ux-design.md` (calendar).

## 13. Acceptance criteria
- A video scheduled for a slot publishes automatically at the slot time (dry-run and test channel).
- Rescheduling and cancelling work.
- No double booking.
- Missed slots are never silently published late beyond the grace period.

## 14. Completion checklist
- [ ] Schedule service + guards
- [ ] Strategies
- [ ] Dispatcher
- [ ] Slot rules + suggestions
- [ ] Quota forecast
- [ ] Calendar UI
- [ ] Notifications
- [ ] Timezone tests
- [ ] Docs

## 15. Known limitations
The `publishAt` strategy consumes upload quota early. The calendar is single-channel-at-a-time in the first version.

---

## Cursor prompt
```text
Implement PHASE 14 (Publishing calendar and scheduling) of Kids Klub Studio.
Read: docs/04-integrations/youtube-integration.md (§7 scheduling, quota), docs/02-architecture/low-level-design.md §3.18,
docs/05-design/sequence-diagrams.md (#13), docs/03-database/schema-ddl.md (V7, guard semantics),
docs/02-architecture/diagrams/state-machines.md (schedule), and docs/implementation-prompts/phase-14-scheduling.md.
Inspect existing code first. Implement sections 5–14. Store UTC; display channel timezone. Re-validate QC/channel/quota
at dispatch. Suggestions require confirmation; nothing is auto-scheduled silently.
Finish: ./mvnw verify results, update phase-status.md and docs.
```
