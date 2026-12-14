# Requirement Analysis: Gaps, Assumptions, Risks

This is the Phase 0 analysis of the master prompt. Decisions taken here are recorded as ADRs in
[architecture-decisions.md](../02-architecture/architecture-decisions.md).

## 1. Ambiguities and missing decisions (with resolutions)

| # | Gap / ambiguity | Resolution (assumption) | Owner to confirm |
|---|---|---|---|
| G1 | The job state list mixes **production** stages with **editorial/publishing** lifecycle (APPROVED, PUBLISHING, PUBLISHED) | Split into `VideoProject.status` (editorial lifecycle) and `VideoJob`/`VideoJobStep` (production run). See ADR-007 | Product owner |
| G2 | How raster AI art becomes animatable strokes is unspecified | Hybrid: LLM-authored **structured vector drawing plan** is the source of truth; raster images optional for thumbnails. See ADR-005 | Architect |
| G3 | Where a "regenerate" restarts from | Regeneration creates a new job *version* starting at a chosen step, reusing upstream artefacts | Product owner |
| G4 | Who approves; whether self-approval allowed | REVIEWER/ADMIN approve; optional four-eyes flag | Product owner |
| G5 | Whether auto-publishing is ever allowed | Per-channel flag `autoPublishEnabled`, default false, still requires all mandatory QC passes | Product owner |
| G6 | Compilation sourcing | Only from APPROVED projects; reuse rendered scene clips; new QC + approval | Product owner |
| G7 | Language | English (en-US/en-GB voice selectable) for MVP; schema supports `language` | Product owner |
| G8 | Music source | Royalty-free library curated manually with licence proof (e.g., YouTube Audio Library, purchased packs). AI music is out of MVP | Product owner |
| G9 | Shorts maximum length | YouTube Shorts allow up to 3 min (since Oct 2024); target 20–60 s, hard max configurable 180 s | — |
| G10 | Branding assets (logo, intro jingle) | Template supports uploaded assets; placeholder assets generated in Phase 10 and clearly marked | Product owner |
| G11 | Budget limits | Daily and monthly AI spend caps configurable; default ₹/$ caps set by admin | Product owner |
| G12 | Number of admin users | Small (≤ 10); no SSO for MVP | — |
| G13 | Hosting region | Recommend DigitalOcean **BLR1** (Bangalore) for the operator in IST; Spaces in BLR1 | Product owner |
| G14 | Video categories for YouTube | Default `categoryId=27` (Education), configurable per template | — |
| G15 | Subtitles/captions | Not in MVP; easy add-on from script timing (Phase 17) | — |

## 2. Assumptions
1. One operator organisation, one YouTube channel at launch.
2. Production volume at launch is at most 5 Shorts/day and 3 standard videos/week, which is about 10 GPU-free CPU
   renders per day. That is comfortably handled by one 4 vCPU/8 GB worker.
3. OpenAI is the primary AI provider (LLM, images, TTS). Others can be added later behind the same ports.
4. A DigitalOcean account, a Google Cloud project and a verified YouTube channel (phone-verified, which custom
   thumbnails require) are available.
5. The operator accepts a **simple cartoon visual style** suited to step-by-step kids' tutorials. Photorealistic or
   painterly art is out of scope for animated drawing.

## 3. Technical risks

| ID | Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|---|
| R1 | **LLM-generated vector plans look crude or anatomically wrong** | High | High | **Phase 1B go/no-go spike** (harness + assets in `spike/artwork/`; live GO pending — [artwork-spike-report.md](../06-implementation/artwork-spike-report.md)) and ADR-026 (shape-first grammar, best-of-3 candidates, advisory vision critic, artwork gate default ON); constrained JSON primitive schema; canonical 1000×1000 canvas; style guide in prompt; validation (bounds, path count); render preview; artwork review gate; regeneration; curated **part library**; manual SVG upload fallback if NO-GO |
| R2 | Stroke order of plans feels unnatural | Medium | Medium | Stage ordering rules (big shapes → details → features); prompt few-shot examples; manual reorder UI (Phase 17) |
| R3 | **YouTube API project audit**: uploads from unaudited API projects created after 28 Jul 2020 are locked to private | High | High | Submit the audit after the Phase 13 dry-run (it needs a working demo); `youtube.api-audited` flag; **manual-upload export** for public releases until approved (ADR-024). Don't rely on switching locked videos to public in Studio |
| R4 | Google OAuth app in "Testing" status: refresh tokens expire after 7 days | High | Medium | Consent screen *In production* before Phase 12 (unverified is acceptable for the owner only, ADR-023); verification in parallel; detect `invalid_grant` → `REAUTH_REQUIRED` |
| R5 | YouTube upload quota (default 10,000 units/day; `videos.insert` is expensive, historically 1,600 units) | Medium | Medium | Quota ledger table; schedule uploads within budget; request quota increase |
| R6 | **YouTube monetisation "inauthentic/mass-produced content" policy** | High | High | Variety tracking, originality rules, human review, educational objectives, no template spam; cap daily output; distinct artwork per topic |
| R7 | COPPA / Made-for-Kids mis-designation | Low | Very high | Always set `selfDeclaredMadeForKids` explicitly from channel/template; QC mandatory check |
| R8 | Synthetic content disclosure rules change | Medium | Medium | `containsSyntheticMedia` configurable per template; AI-voice disclosure in description; review policy quarterly |
| R9 | Render CPU/RAM exhaustion | Medium | High | Separate worker VPS; per-step semaphores; frame streaming (no PNG floods); disk guard; FFmpeg `-threads` cap; timeouts |
| R10 | AI cost overruns from retries/loops | Medium | Medium | Idempotent result caching per step attempt; spend caps; max attempts; usage log |
| R11 | Narration/animation desync | Medium | Medium | Timeline computed from measured audio durations; animation stretches to narration; QC sequence check |
| R12 | H2 vs MySQL SQL dialect drift | Medium | Medium | Portable DDL subset; H2 `MODE=MySQL`; **Testcontainers MySQL** migration + repository tests in CI |
| R13 | Java2D font/rendering differences Windows vs Linux | Medium | Low | Bundle fonts in resources (OFL-licensed, e.g., Baloo 2, Nunito); headless mode; golden-image tests with tolerance |
| R14 | AWS SDK v2 default checksums incompatible with Spaces | Medium | Medium | Set `requestChecksumCalculation=WHEN_REQUIRED`, `responseChecksumValidation=WHEN_REQUIRED`; integration test against Spaces |
| R15 | Copyrighted characters requested | Medium | High | Franchise blocklist in topic validation and prompts; reviewer checklist item |
| R16 | Model deprecations | High | Low | Model names in config/DB per capability; contract tests; provider abstraction |
| R17 | Secrets leakage in logs | Low | High | Log masking converter; never log request headers; canary secret test |
| R18 | Single-developer bandwidth | High | Medium | Phased delivery; mock providers; strict scope; MVP cut line |
| R19 | *(review)* Duplicate step execution after lease expiry (GC pause, DB blip, clock skew) | Medium | High | Fenced completion on (`lease_owner`, `attempt`); DB-time leases; self-abort on heartbeat loss; idempotent outputs (ADR-021) |
| R20 | *(review)* Duplicate YouTube upload after a crash post-completion | Medium | High | Own resumable client; session URI persisted before the first byte; status query detects completion (ADR-022) |
| R21 | *(review)* Published metadata differs from what was approved | Medium | Medium | Frozen `publish_metadata` snapshot on approval (ADR-027) |
| R22 | *(review)* Web droplet memory pressure (JVM + MySQL + Apache on 4 GB) | Medium | Medium | `-Xmx1g`, buffer pool 768M, swap, or an 8 GB droplet or Managed MySQL |
| R23 | *(review)* Loss of the encryption key ring makes restored OAuth tokens useless | Low | Medium | Store the key ring offline, separately from DB backups; re-connecting the channel is the recovery path |
| R24 | *(review)* Phase prompts drift from the LLD/DDL during implementation | Medium | Medium | Rule: LLD/DDL names are authoritative; every phase reads `architecture-review.md`; docs are updated in the same PR |
| R25 | *(login hardening)* Credential stuffing / phishing with a **valid** password bypasses lockout | Medium | High | Dual lockout (per IP and per username), strong passwords, audit; **TOTP MFA for ADMIN** before go-live (FR-SEC-08, ADR-030); optional login IP allowlist (FR-SEC-09) |
| R26 | *(login hardening)* Distributed password spray (many IPs, one account) | Medium | Medium | Username-global failure threshold sets `locked_until`; per-IP cap limits volume (ADR-030) |

## 4. Open questions for the product owner
1. Confirm the public brand name (see branding doc) and whether the channel already exists.
2. Confirm monthly AI budget and the cost alert threshold.
3. Confirm British vs American spelling for UI and content ("colour" vs "color"). The default is British in the UI
   and configurable per channel for content.
4. Confirm whether compilation videos are needed in MVP.
5. Provide or approve licensed music sources.
