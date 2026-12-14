# Production Deployment (DigitalOcean, Ubuntu 24.04 LTS)

Target topology: **VPS-1 web** (`kk-web-01`, Basic 2 vCPU / 4 GB) running Apache, the app with the web role, and
MySQL; **VPS-2 worker** (`kk-worker-01`, CPU-Optimised 4 vCPU / 8 GB) running the worker role and FFmpeg; Spaces
buckets; all in region **BLR1**, inside one VPC. See the [deployment architecture](../02-architecture/deployment-architecture.md).

> Rough monthly cost (verify current DO pricing): web droplet ~$24, CPU-optimised 4 vCPU worker ~$84 (a General
> Purpose or Basic 4 vCPU/8 GB at ~$48 is a cheaper alternative with slower renders), Spaces $5, backups add-on ~20 %
> of the droplet price, so roughly **$80–125/month**. Managed MySQL (optional) is about $15+.

## 1. Provision
1. Create a VPC `kk-vpc-blr1`.
2. Create the droplets (Ubuntu 24.04 LTS x64) in the VPC, with SSH keys only, monitoring enabled and backups enabled.
3. Add a Cloud Firewall: inbound 22 from the admin IP only; 80/443 to the web droplet only; all traffic allowed
   inside the VPC.
4. DNS: `A studio.<domain>` → web droplet public IP.

## 2. Server preparation (both droplets)
```bash
adduser --disabled-password --gecos "" deploy && usermod -aG sudo deploy
rsync --archive --chown=deploy:deploy ~/.ssh /home/deploy
# /etc/ssh/sshd_config: PermitRootLogin no, PasswordAuthentication no ; then:
systemctl restart ssh
apt update && apt -y upgrade
apt -y install unattended-upgrades fail2ban ufw chrony curl unzip jq
dpkg-reconfigure -plow unattended-upgrades
timedatectl set-timezone UTC
fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile && echo '/swapfile none swap sw 0 0' >> /etc/fstab
```

## 3. Java installation
```bash
apt -y install openjdk-21-jre-headless fontconfig     # or Temurin 21 via the Adoptium apt repo
java -version
```

## 4. MySQL installation (web droplet, unless using Managed MySQL)
```bash
apt -y install mysql-server            # Ubuntu 24.04 ships MySQL 8.0; for 8.4 LTS use the MySQL APT repo (dev.mysql.com)
mysql_secure_installation
cp kidsklub.cnf /etc/mysql/mysql.conf.d/kidsklub.cnf   # see database-design.md §5 (bind-address = VPC IP)
systemctl restart mysql
mysql -uroot -p <<'SQL'
CREATE DATABASE kidsklub CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'kidsklub'@'10.122.%' IDENTIFIED BY '<strong-generated-password>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES, DROP ON kidsklub.* TO 'kidsklub'@'10.122.%';
CREATE USER 'kkbackup'@'localhost' IDENTIFIED BY '<backup-password>';
GRANT SELECT, SHOW VIEW, TRIGGER, LOCK TABLES, EVENT, PROCESS ON *.* TO 'kkbackup'@'localhost';
FLUSH PRIVILEGES;
SQL
```
Note: the MySQL version in prod must match the Testcontainers image used in CI (8.4 recommended). If you stay on
Ubuntu's 8.0 package, change the CI image to `mysql:8.0` and record the decision.

## 5. FFmpeg installation (worker droplet)
```bash
apt -y install ffmpeg && ffmpeg -version | head -1
```

## 6. Application directory structure and permissions
```bash
useradd --system --home /opt/kidsklub --shell /usr/sbin/nologin kidsklub
mkdir -p /opt/kidsklub/app /etc/kidsklub /var/lib/kidsklub/{scratch,storage} /var/log/kidsklub
chown -R kidsklub:kidsklub /opt/kidsklub /var/lib/kidsklub /var/log/kidsklub
chown root:kidsklub /etc/kidsklub && chmod 750 /etc/kidsklub
```

## 7. Environment variables (`/etc/kidsklub/kidsklub.env`, mode 0640 root:kidsklub)
```bash
SPRING_PROFILES_ACTIVE=prod
KIDSKLUB_NODE_ROLES=web                    # worker droplet: worker
KIDSKLUB_FLYWAY_ENABLED=true               # worker droplet: false
KIDSKLUB_PUBLIC_BASE_URL=https://studio.example.com
SERVER_PORT=8081                           # worker: 8091 (actuator only)
DB_HOST=10.122.0.2
DB_NAME=kidsklub
DB_USERNAME=kidsklub
DB_PASSWORD=...
KIDSKLUB_ENCRYPTION_KEYS=k2026a:BASE64_32_BYTES
KIDSKLUB_ENCRYPTION_ACTIVE_KEY=k2026a
KIDSKLUB_BOOTSTRAP_ADMIN_USERNAME=admin
KIDSKLUB_BOOTSTRAP_ADMIN_PASSWORD=...      # remove after first login + password change
OPENAI_API_KEY=...
GOOGLE_OAUTH_CLIENT_ID=...
GOOGLE_OAUTH_CLIENT_SECRET=...
KIDSKLUB_STORAGE_PROVIDER=s3
KIDSKLUB_STORAGE_PREFIX=prod
SPACES_ACCESS_KEY_ID=...
SPACES_SECRET_ACCESS_KEY=...
KIDSKLUB_FFMPEG_PATH=/usr/bin/ffmpeg
KIDSKLUB_FFPROBE_PATH=/usr/bin/ffprobe
KIDSKLUB_WORKER_SCRATCH_DIR=/var/lib/kidsklub/scratch
```
The full list is in [environment-configuration.md](environment-configuration.md).

## 8. systemd services

`/etc/systemd/system/kidsklub-web.service`:
```ini
[Unit]
Description=Kids Klub Studio (web)
After=network-online.target mysql.service
Wants=network-online.target

[Service]
Type=simple
User=kidsklub
Group=kidsklub
EnvironmentFile=/etc/kidsklub/kidsklub.env
WorkingDirectory=/opt/kidsklub
ExecStart=/usr/bin/java -Xms512m -Xmx1g -XX:MaxMetaspaceSize=256m -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError \
  -Duser.timezone=UTC -Djava.awt.headless=true -Dfile.encoding=UTF-8 \
  -jar /opt/kidsklub/app/current.jar
SuccessExitStatus=143
Restart=on-failure
RestartSec=10
TimeoutStopSec=60
LimitNOFILE=65536
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=full
ProtectHome=true
ReadWritePaths=/var/lib/kidsklub /var/log/kidsklub

[Install]
WantedBy=multi-user.target
```
**Memory budget on the 4 GB web droplet (architecture review):**

| Component | Budget |
|---|---|
| JVM heap | 1 GB |
| JVM non-heap (metaspace, threads, code cache) | about 0.4 GB |
| MySQL (`innodb_buffer_pool_size=768M` plus per-connection buffers) | about 1.1 GB |
| Apache | about 0.2 GB |
| OS and page cache | about 0.5 GB |

That totals about 3.2 GB, roughly 80 %. The earlier `-Xmx1536m` with a 1 GB buffer pool exceeded the 85 % rule.
Either set `innodb_buffer_pool_size = 768M` on this droplet, or upgrade the droplet to 8 GB, or move to Managed MySQL.
Also add a 2 GB swap file as an OOM safety net (`vm.swappiness=10`).

`kidsklub-worker.service` is the same, except:
- `Description=Kids Klub Studio (worker)`;
- `-Xms1g -Xmx3g`;
- `After=network-online.target` (no mysql dependency);
- `Nice=5`;
- `TimeoutStopSec=300` (graceful: the worker stops claiming, waits for running steps up to the timeout, and leases
  recover otherwise).

```bash
systemctl daemon-reload && systemctl enable --now kidsklub-web     # worker: kidsklub-worker
journalctl -u kidsklub-web -f
```

## 9. Apache virtual host and reverse proxy (web droplet)
```bash
apt -y install apache2 && a2enmod proxy proxy_http headers ssl rewrite http2
```
`/etc/apache2/sites-available/studio.example.com.conf`:
```apache
<VirtualHost *:80>
    ServerName studio.example.com
    RewriteEngine On
    RewriteRule ^ https://%{SERVER_NAME}%{REQUEST_URI} [END,NE,R=permanent]
</VirtualHost>

<VirtualHost *:443>
    ServerName studio.example.com
    Protocols h2 http/1.1
    ProxyPreserveHost On
    ProxyRequests Off
    RequestHeader set X-Forwarded-Proto "https"
    RequestHeader set X-Forwarded-Port "443"
    ProxyPass        /actuator/ !
    ProxyPass        / http://127.0.0.1:8081/ timeout=120 retry=0
    ProxyPassReverse / http://127.0.0.1:8081/
    LimitRequestBody 209715200
    Header always set Strict-Transport-Security "max-age=31536000; includeSubDomains"
    Header always set X-Content-Type-Options "nosniff"
    Header always set Referrer-Policy "strict-origin-when-cross-origin"
    ErrorLog ${APACHE_LOG_DIR}/studio-error.log
    CustomLog ${APACHE_LOG_DIR}/studio-access.log combined
    # SSL directives added by certbot
</VirtualHost>
```
`ProxyPass /actuator/ !` blocks actuator from the internet. The health check runs locally or through a
token-protected path; see [monitoring.md](monitoring.md).

Spring settings: `server.address=127.0.0.1`, `server.forward-headers-strategy=framework`,
`server.servlet.session.cookie.secure=true`, `server.servlet.session.cookie.same-site=lax`.

```bash
a2ensite studio.example.com && a2dissite 000-default && apachectl configtest && systemctl reload apache2
```

### Multiple Spring Boot apps on one VPS
- Bind each app to `127.0.0.1:<unique port>`, using the port registry in [deployment-architecture.md §3](../02-architecture/deployment-architecture.md#3-process-and-port-allocation-multi-app-vps).
- Give each app its own system user, `/opt/<app>`, `/etc/<app>/<app>.env`, systemd unit, log dir and Apache vhost.
- Use distinct `spring.application.name` values, so logs and metrics are distinguishable.
- Budget RAM: the sum of `-Xmx` plus MySQL buffer pool plus the OS should stay at or below about 85 % of RAM.
- Check for conflicts with `ss -ltnp`.

## 10. SSL with Certbot
```bash
apt -y install certbot python3-certbot-apache
certbot --apache -d studio.example.com --redirect -m admin@example.com --agree-tos --no-eff-email
systemctl list-timers | grep certbot     # auto-renew timer
certbot renew --dry-run
```

## 11. Firewall (UFW, in addition to the DO Cloud Firewall)
```bash
# web
ufw default deny incoming && ufw default allow outgoing
ufw allow from <admin-ip> to any port 22 proto tcp
ufw allow 80/tcp && ufw allow 443/tcp
ufw allow from 10.122.0.0/20 to any port 3306 proto tcp   # MySQL from VPC only
ufw enable
# worker
ufw default deny incoming && ufw allow from <admin-ip> to any port 22 proto tcp && ufw enable
```

## 12. Deployment procedure (each release)
```bash
# on build machine
./mvnw -B -Pprod clean verify
scp target/kids-klub-1.2.0.jar deploy@kk-web-01:/tmp/ && scp target/kids-klub-1.2.0.jar deploy@kk-worker-01:/tmp/

# web first (runs Flyway)
ssh deploy@kk-web-01 'sudo /opt/kidsklub/bin/pre-deploy-backup.sh && \
  sudo install -o kidsklub -g kidsklub -m 0640 /tmp/kids-klub-1.2.0.jar /opt/kidsklub/app/ && \
  sudo ln -sfn /opt/kidsklub/app/kids-klub-1.2.0.jar /opt/kidsklub/app/current.jar && \
  sudo systemctl restart kidsklub-web && sleep 20 && curl -fsS http://127.0.0.1:8081/actuator/health'

# then worker
ssh deploy@kk-worker-01 'sudo install -o kidsklub -g kidsklub -m 0640 /tmp/kids-klub-1.2.0.jar /opt/kidsklub/app/ && \
  sudo ln -sfn /opt/kidsklub/app/kids-klub-1.2.0.jar /opt/kidsklub/app/current.jar && \
  sudo systemctl restart kidsklub-worker'
```
Rollback: point the symlink at the previous JAR and restart. If the release included migrations, restore the
pre-deploy backup first (see [migration-strategy.md §4](../03-database/migration-strategy.md#4-rollback)).

## 13. Production security checklist

**Infrastructure**
- [ ] SSH keys only; root login disabled; fail2ban active; SSH restricted to the admin IP
- [ ] DO Cloud Firewall + UFW; only 80/443 public on web; MySQL reachable only via the VPC
- [ ] Unattended security upgrades enabled; reboot policy defined
- [ ] Droplet backups enabled; DB backups to Spaces verified with a restore drill

**Application**
- [ ] `SPRING_PROFILES_ACTIVE=prod`; H2 console disabled; actuator not publicly exposed (only `/actuator/health` minimal, via localhost)
- [ ] Bootstrap admin password changed and the env var removed after first login
- [ ] All users have strong passwords; at least 1 additional ADMIN for recovery; unused accounts disabled
- [ ] HTTPS only; HSTS; secure, HttpOnly, SameSite=Lax cookies; CSRF enabled
- [ ] CSP header active; no inline scripts
- [ ] Error pages show no stack traces (`server.error.include-stacktrace=never`, `include-message=never`)
- [ ] Login brute-force controls active (ADR-030): per-IP cap, account lockout, generic login errors; verify with test
      attempts and audit `LOGIN_FAILURE` / `LOGIN_LOCKOUT`
- [ ] Every ADMIN has TOTP MFA enrolled; prod blocks ADMIN use without MFA (FR-SEC-08)
- [ ] Optional: `/login` restricted by source IP at Apache (`Require ip`) or `KIDSKLUB_SECURITY_LOGIN_ALLOWED_CIDRS`
- [ ] Rate limiting active on generation and OAuth endpoints (ADR-019)
- [ ] File upload limits configured (Spring multipart + Apache `LimitRequestBody`)

**Secrets**
- [ ] `/etc/kidsklub/kidsklub.env` is 0640 root:kidsklub; not in git; backed up separately in a password manager
- [ ] Encryption key generated with `openssl rand -base64 32`; stored offline as well (without it OAuth tokens are unrecoverable, but can be re-authorised)
- [ ] OpenAI project budget limit set; Spaces keys bucket-scoped
- [ ] Log scan: grep the logs for `sk-`, `ya29.`, `1//`, `Bearer` and verify none appear

**Content safety**
- [ ] `made_for_kids` defaults true on channel and templates
- [ ] `feature.auto-publish` off (unless explicitly decided and documented)
- [ ] Franchise blocklist reviewed
- [ ] AI disclosure line configured

**Operations**
- [ ] Health checks and uptime monitoring configured; disk alerts at 80 %
- [ ] Log rotation configured
- [ ] Incident contact and runbook ([troubleshooting.md](troubleshooting.md))
