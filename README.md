hi<<<<<<< Updated upstream
hihi# HMS SaaS
=======
hi# HMS SaaS
>>>>>>> Stashed changes

HMS SaaS is a multi-tenant hospital-management platform with a Spring Boot backend, a React frontend, PostgreSQL persistence, and Flyway-managed database migrations.

## Repository layout

- `backend/` — Spring Boot API, security, tenant isolation, tests, and Flyway migrations.
- `frontend/` — React/Vite application with role-based workflows and frontend tests.
- `docs/` — Architecture, audit, workflow, and implementation documentation.
- `compose.dev.yml` — Local PostgreSQL development service.
- `docker-compose.yml` — Local PostgreSQL service for the current development configuration.

## Prerequisites

- Java 21
- Maven 3.9+
- Node.js 20.19+ and npm 10+
- Docker Desktop or another Docker Compose implementation

## Local development

1. Copy the appropriate example environment file and fill in local-only values. Never commit `.env` files or credentials.
2. Start PostgreSQL:

   ```powershell
   docker compose -f compose.dev.yml up -d
   ```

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
