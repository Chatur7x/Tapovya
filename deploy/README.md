# Tapovya deployment handoff — own Linux server

The application has **not** been deployed to a public server. The destination server and domain are not ready, and this development machine has no Docker daemon. AI, retailer lookup, and billing stay disabled as requested.

## What is packaged

- `backend/Dockerfile`: FastAPI, Alembic migrations, non-root runtime.
- `docker-compose.yml`: PostgreSQL and API, persistent database/media volumes, localhost-only ports, health checks, restart policy.
- `.env.example`: backend settings; default AI provider is the offline mock and product lookup is disabled.

## Server prerequisites

A Linux server with Docker Engine and Compose, a domain pointing to the server, a TLS reverse proxy, firewall rules that expose only HTTPS and SSH, and a tested backup destination. Keep port 8000 and 5432 inaccessible from the public internet; Compose binds both to `127.0.0.1`.

## Start after the server is ready

From the repository root on the server:

```bash
# Generate an alphanumeric/hex password. Keep the resulting .env private.
printf 'TAPOVYA_DB_PASSWORD=%s\n' "$(openssl rand -hex 32)" > .env
chmod 600 .env
docker compose config --quiet
docker compose up -d --build
docker compose ps
curl --fail http://127.0.0.1:8000/healthz
```

The `TAPOVYA_DB_PASSWORD` value is used by both PostgreSQL and the API connection string. Do not change it after the database volume is initialized without rotating the database user password too. Run a TLS reverse proxy from the chosen domain to `127.0.0.1:8000`; point the Android app to `https://<your-domain>`. The app intentionally rejects plain HTTP to remote hosts.

## Before real users

1. Confirm the API container is healthy, migrations reached the latest revision, and the non-root process can write to the media volume.
2. Exercise register, login, logout, meal/workout upload, pull, account export, and account deletion through HTTPS.
3. Back up both the PostgreSQL volume and `tapovya_media`; restore them on a separate staging host to prove recovery.
4. Add monitoring, alerting, log rotation, dependency updates, and an operational process for email/account recovery.
5. Resolve the must-fix findings in `docs/17-deep-audit-2026-11-08.md` before public signup.

Example database backup (also back up the media volume):

```bash
docker compose exec -T db pg_dump -U tapovya -Fc tapovya > tapovya-$(date +%F).dump
```

Never commit `.env`, backups, API keys, or production user data. No payment or AI credentials are needed for the disabled integrations.
