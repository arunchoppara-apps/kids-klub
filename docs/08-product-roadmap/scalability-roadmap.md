# Scalability Roadmap

| Stage | Volume | Architecture | Trigger to move on |
|---|---|---|---|
| S0 (MVP) | ≤ 10 renders/day | 1 web + 1 worker, MySQL on web droplet, DB queue | Queue wait > 1 h regularly |
| S1 | ≤ 50 renders/day | 1 web + 2–3 workers; Managed MySQL; clip intermediates at fast preset | DB CPU > 60 %, or polling contention |
| S2 | ≤ 300 renders/day (batch) | Ephemeral workers via the DO API (scale to zero); Redis Streams or RabbitMQ behind `JobQueue`; separate AI-gateway worker pool (LIGHT) from render pool (HEAVY) | Multi-tenant demand |
| S3 | SaaS | Extract render service and AI gateway; tenant isolation; Kubernetes (DOKS) or Nomad; object-storage CDN; read replicas for analytics | — |

**Constraints that hold at every stage:**
- YouTube quota (about 6 uploads per day per project at the default allocation) limits publishing long before compute
  does.
- The DB-polling queue is fine up to about 10 workers.
- Adding a **second web node** requires shared HTTP sessions (Spring Session JDBC, or sticky sessions at the load
  balancer) and a shared rate-limit store, because both are in memory in MVP (ADR-019).
- Scheduler jobs are already multi-node safe (ShedLock).

## Optimisation backlog
1. Cache intro and outro renders per template version (MVP does this).
2. Concat with stream copy where there is no transition, which avoids re-encoding.
3. Intermediate clips at `-preset veryfast -crf 18`, with only the final at `medium`.
4. Reuse frame layers across scenes (committed-strokes bitmap).
5. Parallel scene clip rendering on high-core workers (HEAVY permits > 1 with fewer FFmpeg threads each).
6. Hardware encoding (NVENC, Quick Sync) on GPU droplets, if available and cost-effective.
7. Batch AI calls (OpenAI Batch API) for non-urgent script generation, at lower cost.
8. Prompt caching: keep static system prompts first, which benefits automatic prompt caching.
