# HMS SaaS backend foundation

This backend contains the Spring Boot foundation and PostgreSQL/Flyway schema for the 103 canonical HMS business tables. V1–V7 create the foundation and tables; V8 applies the approved hospital legal-name nullability correction and removes the unresolved doctor-profile uniqueness constraint.

## Requirements

- Java 25 (LTS)
- Maven 3.9+ recommended (verified with 3.10.0)
- PostgreSQL 14+ for `dev`, `staging`, and `prod`
- Docker for optional PostgreSQL containers and Testcontainers integration tests

## Development datasource safety

When no profile is explicitly selected, `application.yml` selects the `dev` profile. The dev datasource requires all three environment variables below and has no URL, username, or password defaults:

| Variable | Requirement |
| --- | --- |
| `HMS_DB_URL` | Required PostgreSQL JDBC URL for a verified disposable database |
| `HMS_DB_USERNAME` | Required database username |
| `HMS_DB_PASSWORD` | Required database password |

If any variable is missing, datasource configuration cannot resolve and application startup should fail. Do not set these variables to a persistent database endpoint.

Flyway is enabled at application startup in every profile. Starting the application can apply migrations. Before running `mvn spring-boot:run` or any other application startup, verify that `HMS_DB_URL` points to a dedicated disposable PostgreSQL instance and is not a persistent local, staging, or production database.

The repository does not currently contain a PostgreSQL Compose service. `../compose.yaml` and `../compose.debug.yaml` are frontend-container configurations only and do not start PostgreSQL or the backend. For a disposable development database, run PostgreSQL 14+ directly (or manage a separate local PostgreSQL instance), for example:

```powershell
docker run --name hms-saas-postgres `
  -e POSTGRES_DB=hms_saas `
  -e POSTGRES_USER=hms_saas `
  -e POSTGRES_PASSWORD=<local-password> `
  -p 5432:5432 `
  -d postgres:14-alpine
```

Configure `HMS_DB_URL=jdbc:postgresql://localhost:5432/hms_saas`, `HMS_DB_USERNAME=hms_saas`, and `HMS_DB_PASSWORD` for that instance. Container settings are separate from the application's `HMS_DB_*` variables.

For integration validation, `DatabaseFoundationIntegrationTests` uses PostgreSQL Testcontainers and dynamically supplies the disposable container's datasource properties. To manually validate the dev profile, use a separately verified disposable PostgreSQL instance, set all three required `HMS_DB_*` variables to that instance, and only then start the application. Do not use a persistent database for this check.

## Staging and production configuration

The `staging` and `prod` profiles require externally supplied `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`. `DB_URL` must be a PostgreSQL JDBC URL, for example `jdbc:postgresql://db-host:5432/database-name`. Supply credentials through the deployment environment or secret manager; never commit credential values. The JWT private key location remains externally configured through `HMS_JWT_PRIVATE_KEY_LOCATION`.

## First platform login (SUPER_ADMIN)

The SaaS Company is deployment configuration, not a public registration. To create the first platform account, set the following environment variables **only for the first application startup**:

| Variable | Example purpose |
| --- | --- |
| `HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED` | `true` enables the one-time bootstrap runner |
| `HMS_BOOTSTRAP_COMPANY_NAME` | Fixed platform company name |
| `HMS_BOOTSTRAP_COMPANY_CODE` | Fixed platform company code |
| `HMS_BOOTSTRAP_COMPANY_EMAIL` | Platform company contact email |
| `HMS_BOOTSTRAP_SUPER_ADMIN_EMAIL` | Login email for the first SUPER_ADMIN |
| `HMS_BOOTSTRAP_SUPER_ADMIN_PASSWORD` | Temporary password; use a secret manager/environment, never source control |
| `HMS_BOOTSTRAP_SUPER_ADMIN_FIRST_NAME` | Optional; defaults to `Platform` |
| `HMS_BOOTSTRAP_SUPER_ADMIN_LAST_NAME` | Optional; defaults to `Administrator` |

The runner is idempotent: it reuses the configured Company and platform user if they already exist, and it never logs the password. The initial account is marked `must_change_password=true`. After the account has been created, set `HMS_BOOTSTRAP_SUPER_ADMIN_ENABLED=false` and remove the temporary password from the runtime environment. The user then signs in through the normal `/login` page and creates Hospitals (Organizations), not SaaS Companies.

## Flyway and schema generation

Flyway is enabled at application startup in all profiles. V1 is an infrastructure-only baseline; V2–V7 create the 103 business tables; V8 applies forward corrections without rewriting historical migration files. Hibernate schema generation is disabled (`ddl-auto: none`). Future schema changes must be versioned under `src/main/resources/db/migration`. The canonical document leaves nullability unspecified for many columns; those columns are nullable in the initial DDL until their field-level decision is approved. Only foreign keys explicitly listed in table definitions are created; relationship-map candidates still need review. See `../docs/Database-V8-Deployment-Preflight.md` before any persistent-environment migration.

## Run and test

Run the full Maven test suite:

```powershell
mvn clean test
```

The database integration test uses a disposable PostgreSQL 14 Testcontainers database and verifies all eight migrations, the exact 103-table/1,104-column catalog, explicit nullability markers and approved overrides, primary keys, explicit FK targets, approved uniqueness, and relevant defaults/checks/indexes. It does not connect to the Compose database or an existing MySQL database. When Docker is available, run just that test with:

```powershell
mvn -Dtest=DatabaseFoundationIntegrationTests test
```

Without Docker, the Testcontainers integration test is skipped; a skipped test is not evidence that PostgreSQL connectivity or Flyway execution passed. The regular tests use the `test` profile and do not require a database.

The Actuator health endpoint is `/actuator/health`; details remain hidden by default.
