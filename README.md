 HMS SaaS

HMS SaaS is a multi-tenant hospital-management platform built with Spring Boot, PostgreSQL, Flyway, React, Vite, and MUI (Material UI).

## Repository layout

- `backend/` — Spring Boot API, security, tenant isolation, tests, and Flyway migrations.
- `frontend/` — React/Vite application with role-based workflows and frontend tests.
- `docs/` — Architecture, audit, workflow, and implementation documentation.
- `compose.yaml` — Frontend-container Compose configuration only; it does not provision PostgreSQL or the backend.
- `compose.debug.yaml` — Frontend development/debug container variant.

## Prerequisites

- Java 25 (LTS)
- Maven 3.9+
- Node.js >=22 and npm 10+
- Docker Desktop or another Docker Compose implementation

## Local development

1. Copy the appropriate example environment file and fill in local-only values. Never commit `.env` files or credentials.
2. Start a disposable PostgreSQL 14+ instance (the repository currently has no PostgreSQL Compose service). For example:

   ```powershell
   docker run --name hms-saas-postgres `
     -e POSTGRES_DB=hms_saas `
     -e POSTGRES_USER=hms_saas `
     -e POSTGRES_PASSWORD=<local-password> `
     -p 5432:5432 `
     -d postgres:14-alpine
   ```

   Set `HMS_DB_URL=jdbc:postgresql://localhost:5432/hms_saas`, `HMS_DB_USERNAME=hms_saas`, and `HMS_DB_PASSWORD` to the chosen local password in `backend/.env`. If PostgreSQL is managed locally instead of in Docker, use the equivalent verified local datasource settings.

3. Start the backend:

   ```powershell
   cd backend
   mvn spring-boot:run
   ```

4. Start the frontend in another terminal:

   ```powershell
   cd frontend
   npm ci
   npm run dev
   ```

The exact environment variables depend on the selected Spring profile. See `backend/.env.example`, `.env.dev.example`, and `frontend/.env.example`.

`compose.yaml` can build/run the frontend container (`http://localhost:3000`) but is not a full-stack or database Compose setup:

```powershell
docker compose up --build
```

## Verification

Backend:

```powershell
cd backend
mvn test
mvn package
```

Frontend:

```powershell
cd frontend
npm run lint
npm test
npm run build
```

Flyway migrations are stored under `backend/src/main/resources/db/migration` and must be append-only after release. Validate migration consistency against a PostgreSQL instance before applying changes.

## Security

This repository is for local development unless a separate deployment approval is given. Do not commit passwords, JWT keys, API tokens, private keys, database dumps, `.env` files, or sensitive logs. Use environment variables or an approved secret-management system for credentials.

## Status

The working tree may contain in-progress product and architecture changes. Review Git status and the complete diff before staging or publishing any files.
