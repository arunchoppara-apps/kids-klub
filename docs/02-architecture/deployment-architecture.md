# Deployment Architecture

## 1. Environments

| Env | Profile | DB | Storage | AI providers | Roles | Host |
|---|---|---|---|---|---|---|
| LOCAL | `local` | H2 file (`./data`) | Local FS `./storage` | **mock** (switchable to real) | `web,worker` | Developer Windows PC |
| DEV | `dev` | H2 file (or MySQL optional) | Local FS or a Spaces `dev/` prefix | real (low caps) | `web,worker` | Dev VPS or local |
| PROD | `prod` | MySQL 8.4 | DO Spaces `prod/` | real | VPS-1 `web`, VPS-2 `worker` | DigitalOcean BLR1 |
| CI | `test` | H2 + Testcontainers MySQL | temp dir | mock + WireMock | — | GitHub Actions |

## 2. Production deployment diagram

```mermaid
flowchart TB
    subgraph Internet
        U[Admin browser]
        G[Google APIs]
        O[OpenAI API]
    end
    subgraph DO["DigitalOcean BLR1 — VPC 10.122.0.0/20"]
        subgraph V1["VPS-1: kk-web-01 (Basic 2 vCPU/4 GB, 80 GB)"]
            UFW1[[UFW: 22 from admin IP, 80, 443]]
            APA[Apache2 :443 / :80 → redirect]
            W1[kidsklub-web.service<br/>Java 21, -Xmx1536m<br/>127.0.0.1:8081]
            M[(MySQL 8.4<br/>bind 10.122.x.x:3306)]
            BK[backup.timer → mysqldump → Spaces]
        end
        subgraph V2["VPS-2: kk-worker-01 (CPU-Optimised 4 vCPU/8 GB, 160 GB)"]
            UFW2[[UFW: 22 from admin IP only; no inbound app ports]]
            W2[kidsklub-worker.service<br/>Java 21, -Xmx3g<br/>actuator 127.0.0.1:8091]
            FF[ffmpeg 6.x]
            SCR[(/var/lib/kidsklub/scratch)]
        end
        SP[(Spaces: kidsklub-media<br/>prod/… keys, private ACL)]
        SPB[(Spaces: kidsklub-backups<br/>lifecycle 35 days)]
    end
    U -->|HTTPS| APA --> W1
    W1 --> M
    W2 -->|VPC JDBC| M
    W1 & W2 --> SP
    BK --> SPB
    W1 --> G
    W2 --> O
    W2 --> G
```

Option: replace the self-hosted MySQL with **DigitalOcean Managed MySQL** (automatic backups, failover) once the
budget allows. This is recommended for production.

## 3. Process and port allocation (multi-app VPS)

Port registry convention for hosting several Spring Boot apps on one VPS:

| App | Service | Bind | Port | Apache vhost |
|---|---|---|---|---|
| kids-klub web | `kidsklub-web.service` | 127.0.0.1 | 8081 | studio.<domain> |
| kids-klub actuator (worker) | `kidsklub-worker.service` | 127.0.0.1 | 8091 | — |
| other app A | `appa.service` | 127.0.0.1 | 8082 | appa.<domain> |
| other app B | `appb.service` | 127.0.0.1 | 8083 | appb.<domain> |

Rules: every app binds to `127.0.0.1` (`server.address`), gets a unique port recorded in `/etc/kidsklub/PORTS.md`,
runs as its own Unix user, has its own `EnvironmentFile`, and has its own Apache vhost. Only Apache listens on 80/443.

## 4. Filesystem layout (both VPS)

```text
/opt/kidsklub/
├── app/kids-klub-<version>.jar
├── app/current.jar -> kids-klub-<version>.jar     # symlink for rollback
/etc/kidsklub/
├── kidsklub.env               # secrets (0640 root:kidsklub)
├── application-prod.yml       # optional overrides (non-secret)
/var/lib/kidsklub/
├── scratch/                   # worker temp (cleaned)
├── storage/                   # only if local storage used
/var/log/kidsklub/             # logback rolling files (JSON)
```

## 5. Scaling path

1. **Now:** 1 web + 1 worker.
2. **More renders:** add worker VPS-3 with the same JAR and env, `roles=worker`. The DB queue and leases handle
   coordination.
3. **More DB load:** Managed MySQL + read replica for analytics.
4. **Burst rendering:** ephemeral workers created by DO API or Terraform for batch jobs (Phase 17).
5. **Queue broker:** Redis Streams/RabbitMQ behind `JobQueue` when polling becomes inefficient (more than about 20
   workers).

## 6. Release process (summary)

Build locally or in CI (`mvn -Pprod verify`), `scp` the JAR to both VPS, swap the symlink, `systemctl restart`, then
check health. Flyway migrations run on the **web** node startup only (`spring.flyway.enabled=true` on web, `false` on
worker), so workers never race migrations. Workers fail fast if the schema version is behind (`FlywaySchemaGuard`).
Full guide: [production-deployment.md](../07-deployment/production-deployment.md).
