# Monitoring

## 1. Health checks
- `/actuator/health` (liveness/readiness groups), bound to localhost on prod.
- Custom health indicators:
  - `db`: built-in;
  - `diskSpace`: built-in, threshold 10 GB on the worker;
  - `ffmpeg` (worker): binary runs;
  - `storage`: HEAD on a canary object;
  - `jobQueue`: oldest READY step age < 30 min, otherwise DEGRADED;
  - `youtubeChannels`: any channel in `REAUTH_REQUIRED` gives a WARN status.
- External uptime check (DigitalOcean Uptime or UptimeRobot) against `https://studio.<domain>/login` (200 expected).
- Optional `/healthz` path in Apache proxied to `/actuator/health/liveness` with an allowlisted IP.

## 2. Metrics (Micrometer)

| Metric | Type | Alert |
|---|---|---|
| `kidsklub.jobs.queue.depth{resourceClass}` | gauge | > 20 for 1 h |
| `kidsklub.jobs.step.duration{stepType,outcome}` | timer | p95 render > 2× baseline |
| `kidsklub.jobs.failures{stepType}` | counter | > 3 in 1 h |
| `kidsklub.ai.cost.usd{provider,purpose}` | counter | daily > 80 % of cap |
| `kidsklub.youtube.quota.used` | gauge | > 80 % of daily budget |
| `kidsklub.ffmpeg.duration{operation}` | timer | — |
| JVM heap, GC, threads | built-in | heap > 85 % sustained |
| HTTP server requests | built-in | 5xx rate > 2 % |

MVP: metrics are viewable at `/actuator/metrics` (ADMIN) and summarised on the dashboard "worker health" card.
Phase 17: Prometheus (`/actuator/prometheus`) plus Grafana, or DigitalOcean Monitoring with custom metrics.

## 3. Host monitoring (DigitalOcean Monitoring agent)
Enable at droplet creation (`do-agent`). Alerts:
- CPU > 90 % for 15 min on **web** (the worker is expected to be high during renders; alert only after 60 min).
- Memory > 90 % for 10 min.
- Disk > 80 % (both droplets).
- Droplet down.

## 4. Logs
- Prod: JSON logs via `logstash-logback-encoder` to `/var/log/kidsklub/kidsklub.json` (rolling: 100 MB × 14 files,
  total cap 2 GB) plus journald.
- Fields: `@timestamp`, `level`, `logger`, `message`, `traceId`, `user`, `jobId`, `stepId`, `projectId`, `node`.
- Useful commands:
  - `journalctl -u kidsklub-worker --since "1 hour ago"`
  - `jq 'select(.jobId=="...")' /var/log/kidsklub/kidsklub.json`
- logrotate for the Apache logs (default).
- Phase 17 option: ship logs to a managed service (Better Stack, Grafana Loki).

## 5. Application-level alerts (in-app + email)
`AlertService` (Phase 11+) raises in-app notifications and, optionally, email via SMTP (`spring.mail.*`) for:
- job FAILED;
- QC failed;
- channel REAUTH_REQUIRED;
- quota or spend cap reached;
- backup failure (via the systemd `OnFailure` script calling an internal endpoint or sendmail);
- publish failure.

## 6. Worker process management
- One worker process per droplet. Concurrency is controlled by permits, not by multiple JVMs.
- Graceful shutdown: on SIGTERM the dispatcher stops claiming, running steps get `TimeoutStopSec` to finish, and
  anything left over is recovered by lease expiry.
- Scaling out: add droplets with `KIDSKLUB_NODE_ROLES=worker`. `lease_owner` identifies the node in the job UI.
