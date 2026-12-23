# Localhost security setup

This setup is for local development only. Never reuse these values in production.

## Backend

From `D:\HMS-SaaS\backend`:

```powershell
$env:JAVA_HOME='C:\Users\vipin\.jdks\loom-ea-25-loom+1-11'
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
$env:SPRING_PROFILES_ACTIVE='dev'
$env:JAVA_TOOL_OPTIONS='-Duser.timezone=Asia/Kolkata'
mvn spring-boot:run
```

The dev profile uses local PostgreSQL, limits CORS to configured localhost origins, and keeps
mail disabled by default. Put local database/bootstrap values in `backend/.env`; it is ignored
by Git. Use `backend/.env.example` as the template.

## Frontend

From `D:\HMS-SaaS\frontend`:

```powershell
npm run dev -- --host localhost --port 5173
```

Tenant URLs use `http://<hospital-slug>.localhost:5173`, including activation links at
`/accept-invitation?token=...`. The Vite proxy preserves the Host header so the backend can
apply tenant routing and cookie scope correctly.

## Smoke check

1. Open `http://localhost:5173/super-admin/login` for platform access.
2. Open `http://<hospital-slug>.localhost:5173/login` for every hospital role.
3. Confirm `/api/v1/auth/refresh` returns `200` after a page refresh.
4. Confirm logout returns `200` and expires the refresh/CSRF cookies.

Do not paste cookie values, bearer tokens, passwords, or `.env` contents into tickets or chat.
