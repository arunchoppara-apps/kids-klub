# Troubleshooting Runbook

| Symptom | Diagnosis | Resolution |
|---|---|---|
| App won't start: `Validate failed: Migrations have failed validation` | An applied migration was edited | Revert the edit; add a new migration. Never `flyway repair` in prod without review |
| Worker won't start: schema guard | Web not yet migrated | Deploy and start web first |
| `Schema-validation: wrong column type` | Entity mapping vs DDL mismatch | Fix the mapping (see database-design §6) or add a migration |
| Jobs stuck in READY | No worker running, `ResourceGuard` refusing (disk), permits exhausted | `systemctl status kidsklub-worker`; check the `jobQueue`/`diskSpace` health; clean scratch |
| Jobs stuck in RUNNING | Worker crashed | Wait for lease expiry (≤ 2× lease), or use the "Recover now" admin action |
| Many retries on SCRIPT_GENERATION | OpenAI 429 / invalid output | Check `ai_usage_log` status and `error_message`; lower LIGHT permits; fix the prompt version |
| Step fails "spend cap reached" | Daily cap | Raise the cap in Settings (audited) or wait for the next day |
| Rendering slow / worker OOM | Heap too small; too many HEAVY permits | `-Xmx3g`, HEAVY permits = 1, FFmpeg threads = vCPU−1 |
| `Broken pipe` during clip render | FFmpeg exited | See the step's `failure_reason` stderr tail; usually a bad argument or a missing encoder |
| Video has no audio | Mix step skipped, or a mapping error | QC `AUDIO_PRESENCE` should catch it; regenerate from AUDIO_MIXING |
| QC BLANK_FRAMES fails | Renderer produced empty frames (plan off-canvas) | Inspect artwork preview coverage; regenerate artwork |
| Upload fails `quotaExceeded` | Daily quota | Waits automatically until midnight PT; request quota |
| Channel shows REAUTH_REQUIRED | Refresh token revoked or expired (Testing mode 7 days) | Reconnect the channel; publish the OAuth app to production |
| Uploaded video private, can't publish | API project not audited | Submit the audit; publish manually in YouTube Studio |
| 502 from Apache | App down or starting | `systemctl status kidsklub-web`; `journalctl -u kidsklub-web -n 200` |
| Login loop behind proxy | Missing `X-Forwarded-Proto` or cookie secure mismatch | Check the Apache `RequestHeader` and `server.forward-headers-strategy` |
| Spaces `SignatureDoesNotMatch` | Wrong key or clock skew | Check `chronyc tracking` and the keys |
| Disk full on worker | Scratch not cleaned (failed jobs retained) | Lower `failed-scratch-days`; run the cleanup action; enlarge the volume |

## Diagnostic commands
```bash
systemctl status kidsklub-web kidsklub-worker
journalctl -u kidsklub-worker -n 300 --no-pager
curl -s http://127.0.0.1:8081/actuator/health | jq
df -h /var/lib/kidsklub ; du -sh /var/lib/kidsklub/scratch/*
mysql -e "SELECT status, COUNT(*) FROM kidsklub.video_job_step GROUP BY status;"
mysql -e "SELECT id, step_type, lease_owner, lease_expires_at FROM kidsklub.video_job_step WHERE status='RUNNING';"
```
