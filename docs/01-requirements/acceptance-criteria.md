# Release Acceptance Criteria (MVP 1.0)

Phase-level acceptance criteria live in each [implementation prompt](../implementation-prompts/). These are the
**release-level** criteria for MVP 1.0.

## A. End-to-end production
- [ ] AC-01: Given topic "Cute elephant" (Animals, EASY, 3–5), a SHORT project reaches `PENDING_APPROVAL` without
  manual intervention, using **mock providers** locally and **real providers** on the dev environment.
- [ ] AC-02: The same works for a STANDARD project of 3–8 minutes.
- [ ] AC-03: The output MP4 is H.264 High, yuv420p, AAC 48 kHz, at the correct resolution and frame rate, with the
  `moov` atom at the start (FFprobe-verified).
- [ ] AC-04: The drawing is visibly progressive (strokes appear in plan order), followed by colouring and a final
  showcase.
- [ ] AC-05: Narration is audible, music is ducked under it, and integrated loudness is within ±1.5 LU of target.
- [ ] AC-06: Intro, outro and watermark from the selected template are present.
- [ ] AC-07: The thumbnail is 1280×720 JPEG under 2 MB.

## B. Reliability
- [ ] AC-08: Killing the worker mid-render and restarting resumes from the interrupted step. Completed steps are not
  re-run, and AI calls already paid for are not repeated.
- [ ] AC-09: A transient provider error (simulated HTTP 429/503) is retried with backoff and succeeds.
- [ ] AC-10: Two worker instances never execute the same step at once (integration test).
- [ ] AC-11: Duplicate active jobs for the same project are rejected.

## C. Quality and approval
- [ ] AC-12: A video with an injected 5 s black segment fails the `BLANK_FRAMES` mandatory check and cannot be
  approved or published.
- [ ] AC-13: Approval records reviewer, timestamp, checklist, and comment, and is audited.

## D. Publishing
- [ ] AC-14: An approved video scheduled for a slot is uploaded as private with `publishAt`, `selfDeclaredMadeForKids=true`,
  title, description, tags and thumbnail. The YouTube video ID is stored and history is recorded. (Verified against a
  real test channel; note unaudited-project restrictions, see [youtube-integration.md](../04-integrations/youtube-integration.md).)
- [ ] AC-15: An expired access token is refreshed transparently. A revoked refresh token marks the channel
  `REAUTH_REQUIRED` and alerts the admin.
- [ ] AC-16: The same video cannot be scheduled twice, and two videos cannot occupy one slot.

## E. Security
- [ ] AC-17: All admin pages require authentication, and role restrictions are enforced (MockMvc tests per role).
- [ ] AC-17a: Login returns the same error message for unknown user, bad password and locked account; after the configured failure threshold, `locked_until` is set and audited; ADMIN can unlock.
- [ ] AC-17b: (Go-live) Every ADMIN has MFA enrolled; prod rejects ADMIN sessions without a verified TOTP step (FR-SEC-08).
- [ ] AC-18: No secrets appear in logs, HTML or error pages (log scanning test with canary secrets).
- [ ] AC-19: OAuth tokens in the DB are ciphertext.
- [ ] AC-20: The production security checklist is completed.

## F. Operations
- [ ] AC-21: Fresh Ubuntu 24.04 VPS deployment following [production-deployment.md](../07-deployment/production-deployment.md) succeeds.
- [ ] AC-22: A daily backup runs, and a restore drill is documented with timings.
- [ ] AC-23: Health endpoint, disk alerts and service auto-restart are configured.
