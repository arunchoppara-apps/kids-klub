# Backup and Recovery

## 1. What to back up

| Asset | Method | Frequency | Retention | Location |
|---|---|---|---|---|
| MySQL `kidsklub` | `mysqldump --single-transaction` + gzip + encryption (age) | Daily 02:00 UTC, plus before each migration release | 35 days daily, 12 monthly | Spaces `kidsklub-backups/mysql/` |
| Object storage (media) | Spaces is durable (replicated). Optionally, nightly `rclone sync` to a second region or provider for approved and published finals | Nightly (optional) | per policy | Second bucket in another region |
| `/etc/kidsklub/` (env, overrides) | Manual copy into the password manager on every change | On change | — | Password manager |
| Encryption keys | Offline copy | On rotation | Permanent | Password manager plus offline |
| Droplets | DigitalOcean weekly backups add-on | Weekly | 4 weeks | DO |

## 2. Backup script (`/opt/kidsklub/bin/backup-mysql.sh`)
```bash
#!/usr/bin/env bash
set -euo pipefail
TS=$(date -u +%Y%m%dT%H%M%SZ)
OUT=/var/backups/kidsklub/kidsklub-$TS.sql.gz.age
mkdir -p /var/backups/kidsklub
mysqldump --defaults-extra-file=/etc/kidsklub/backup.cnf --single-transaction --routines --triggers \
  --set-gtid-purged=OFF kidsklub | gzip -9 | age -r "$(cat /etc/kidsklub/backup.pub)" > "$OUT"
rclone copy "$OUT" spaces-backup:kidsklub-backups/mysql/ --s3-no-check-bucket
find /var/backups/kidsklub -type f -mtime +3 -delete
echo "backup ok $OUT"
```
- `backup.cnf` (0600) holds the `kkbackup` credentials.
- `backup.pub` is an `age` public key. The private key is kept **offline**, never on the server.

systemd timer: `kidsklub-backup.timer` (`OnCalendar=*-*-* 02:00:00 UTC`, `Persistent=true`), which runs
`kidsklub-backup.service`. A failure triggers `OnFailure=` and sends an email or webhook alert.

## 3. Restore procedure (database)
1. `systemctl stop kidsklub-worker` (worker droplet), then `systemctl stop kidsklub-web`.
2. Download the backup: `rclone copy spaces-backup:kidsklub-backups/mysql/kidsklub-<TS>.sql.gz.age .`
3. Decrypt: `age -d -i backup.key kidsklub-<TS>.sql.gz.age | gunzip > restore.sql` (on an admin machine or
   temporarily on the server).
4. `mysql -uroot -p -e "DROP DATABASE kidsklub; CREATE DATABASE kidsklub CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"`
5. `mysql -uroot -p kidsklub < restore.sql`
6. Deploy the JAR version matching the backup's Flyway version (`SELECT MAX(version) FROM flyway_schema_history`).
7. Start web, check health, then start the worker.
8. Reconcile: jobs RUNNING at backup time are recovered by lease expiry. Check `publishing_schedule` entries against
   YouTube Studio for uploads that happened after the backup point.

**RPO** ≤ 24 h (≤ 0 for planned releases thanks to the pre-deploy backup). **RTO** ≤ 4 h.

## 4. Restore drill
Quarterly: restore the latest backup onto a temporary droplet or a local Docker MySQL, run the app against it, and
record the duration and issues in this file's drill log.

| Date | Backup used | Duration | Result | Notes |
|---|---|---|---|---|
| — | — | — | — | first drill due after Phase 16 |

## 5. Disaster scenarios

| Scenario | Recovery |
|---|---|
| Worker droplet lost | Create a new droplet, install Java and FFmpeg, copy env, deploy JAR, start. Leases recover the jobs |
| Web droplet lost (with MySQL) | Create the droplet, restore MySQL from Spaces, deploy, and update DNS if the IP changed |
| Encryption key lost | OAuth tokens become unreadable; reconnect channels (no data loss otherwise) |
| Spaces bucket deletion | Restore from the second-region copy (if enabled); otherwise approved finals must be re-rendered from DB plans and assets that still exist |
| Compromised API key | Revoke in the provider console, rotate the env value, restart, then review `ai_usage_log` and the provider dashboard |
