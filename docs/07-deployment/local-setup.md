# Local Development Setup (Windows)

> Applies from Phase 1 onward. Commands are PowerShell.

## 1. Prerequisites

| Tool | Version | Install |
|---|---|---|
| JDK | 21 (Temurin) | `winget install EclipseAdoptium.Temurin.21.JDK` |
| Maven | Wrapper included (`mvnw.cmd`) | — |
| Git | latest | `winget install Git.Git` |
| FFmpeg | 6.x+ full build | `winget install Gyan.FFmpeg` |
| Docker Desktop | latest (for Testcontainers ITs) | `winget install Docker.DockerDesktop` |
| IDE | Cursor / IntelliJ | — |

Verify:
```powershell
java -version        # 21.x
ffmpeg -version      # 6.x or 7.x
docker version
```

## 2. Clone and run
```powershell
git clone <repo-url> kids-klub
cd kids-klub
# After Phase 3: install the Nimbus theme library (sibling repo; once per machine or when the theme version changes)
cd ..\admin-theme\nimbus-theme
..\mvnw.cmd install
cd ..\..\kids-klub
copy .env.example .env.local        # fill values (see environment-configuration.md); never commit
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

See [nimbus-theme-integration.md](../05-design/nimbus-theme-integration.md). Phase 1–2 builds do not require the theme JAR yet.
Open http://localhost:8080 and log in with the bootstrap admin (created on first start when no users exist):

- **Default (`local` profile, no `.env.local` overrides):** `bootstrap-admin` / `bootstrap-admin-pass-12` (see `application-local.yml`).
- **Custom:** set all of `KIDSKLUB_BOOTSTRAP_ADMIN_USERNAME`, `_EMAIL`, `_DISPLAY_NAME`, and `_PASSWORD` in `.env.local` (password ≥ 12 characters). Delete `./data/` to re-run bootstrap after changing these.

How env vars are loaded locally: the `local` profile imports `optional:file:.env.local[.properties]` via
`spring.config.import`. Alternatively, set them in the IDE run configuration.

## 3. Local profile behaviour
- H2 file database in `./data/` (delete the folder to reset). The H2 console is at `/h2-console` (ADMIN only, local
  only).
- Storage in `./storage/`, scratch in `./scratch/`.
- **Mock AI providers by default.** To use real OpenAI locally, set `OPENAI_API_KEY` and enable the provider in
  Settings, or set `KIDSKLUB_AI_DEFAULT_PROVIDER=openai`.
- Mock YouTube publisher.
- Roles `web,worker` in one process.
- Seed data: sample categories and topics (`R__local_seed_data.sql`).

## 4. Useful commands
```powershell
.\mvnw.cmd test                       # unit + slice tests
.\mvnw.cmd verify                     # + integration tests (Docker required for MySQL/MinIO ITs)
.\mvnw.cmd spotless:apply             # format
.\mvnw.cmd -Pe2e verify               # end-to-end pipeline with mocks
Remove-Item -Recurse -Force data, storage, scratch   # full local reset
```

## 5. Optional: local MySQL to mimic prod
```powershell
docker run -d --name kk-mysql -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=kidsklub -e MYSQL_USER=kidsklub -e MYSQL_PASSWORD=kidsklub -p 3306:3306 mysql:8.4
$env:SPRING_PROFILES_ACTIVE="local,mysql"   # 'mysql' profile overrides datasource only
```

## 6. Troubleshooting
See [troubleshooting.md](troubleshooting.md). Common local issues: FFmpeg not on PATH (set `KIDSKLUB_FFMPEG_PATH`),
port 8080 busy (`--server.port=8090`), and an H2 file lock (stop other running instances).
