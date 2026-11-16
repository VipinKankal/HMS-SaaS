# HMS SaaS Phase 00 Discovery Report

Status: `PARTIAL` — baseline inventory and safe verification are complete;
full module-by-module classification and architecture comparison remain pending.

Reviewed: 2026-11-11

## Scope and safety

This discovery pass was read-only for application behavior. No PostgreSQL data,
Flyway migration, backend API, frontend workflow or GitHub configuration was
modified. The repository already had extensive staged and unstaged changes;
those changes were preserved.

## Repository shape

| Area | Observed evidence |
| --- | ---: |
| Repository files excluding `node_modules`, `dist`, `target` and `.git` | 2,246 |
| Frontend files | 749 |
| Backend files | 1,483 |
| Documentation files under `docs/` | 4 |
| Frontend source candidates under `frontend/src` | 615 |
| Java source files under `backend/src/main/java` | 1,168 |
| Backend test files | 182 |
| Frontend test files (`*.test.*`, `*.spec.*`) | 39 |
| Flyway migration files | 109 |
| Controller/mapping-related Java files | 137 |
| Spring mapping annotation lines | 817 |
| Entity/model path candidates | 140 |
| Route-like frontend matches | 268 |

Route and entity values are static search counts, not unique route or entity
counts. They require semantic classification in the next discovery pass.

## Technology baseline

### Frontend

- React `19.1.1`, React Router `6.30.1`, Vite declared as `^6.1.0`.
- TanStack Query, Axios, React Hook Form, Zod and MUI are declared.
- Node engine requirement: `>=20.19.0`; npm engine requirement: `>=10`.
- Observed runtime: Node `v26.11.1`, npm `11.20.0`.
- `jsconfig.json` is present in the working tree; `tsconfig.json` has an
  existing staged/unstaged mixed state and was not restored or reset.

### Backend

- Spring Boot parent: `4.1.2`.
- Maven modular monolith with Web MVC, JPA, Security, OAuth2 resource server,
  Validation, Flyway, Actuator, PostgreSQL and Testcontainers dependencies.
- Maven compiler property: Java `21`.
- Observed runtime: Temurin OpenJDK `21.0.12.1`.
- Maven requires an explicit `JAVA_HOME`; the default environment has it unset.
  With the installed Java 21 path supplied, the safe compile succeeded.

### Database and migration safety

- PostgreSQL and Flyway are present in the backend configuration.
- 109 migration files were discovered.
- No migration command, reset, clean or database integration test was run in
  this discovery pass.

## Baseline verification evidence

| Check | Result | Evidence / limitation |
| --- | --- | --- |
| Frontend ESLint | `PASS WITH WARNINGS` | 0 errors, 31 warnings; remaining warnings are unused-code candidates |
| Frontend Node test runner | `PASS` | 141 tests passed, 0 failed |
| Vitest command | `PASS` | 7 test files, 12 tests passed |
| Frontend production build | `PASS` | Previously verified; current discovery did not alter application code |
| Backend safe compile | `PASS` | `mvn -B -DskipTests compile`; database tests excluded |
| Backend unit/integration tests | `NOT RUN` | Requires separate safe test decision and isolated database review |
| Browser E2E | `NOT RUN` | No authenticated real-API test environment started |

The first sandbox test attempt returned Windows `spawn EPERM`; the same
read-only frontend tests were rerun with the required elevated process-spawn
permission and produced the results above. This is an environment observation,
not an application assertion failure.

## Initial classification snapshot

| Classification | Initial finding |
| --- | --- |
| Implemented | Shared API/session and several Super Admin slices have focused regression evidence |
| Partially Implemented | Full role-wise screen/API matrix, platform contracts and production verification |
| Demo/Mock | Legacy role-local demo services and fixtures remain in the repository; active-route usage still requires caller-by-caller proof |
| Broken / blocked | Existing Hospital Admin invitation routes do not match discovered backend mappings; full historical test coverage has missing/deleted demo-service references |
| Unused Candidate | ESLint reports 31 unused-variable warnings; no deletion is approved from this report alone |
| Not Verified | Isolated Flyway/database run, backend security matrix, real-API E2E, performance and recovery readiness |

## Phase 00 exit decision

Phase 00 is `PARTIAL`, not complete. The baseline is reproducible for the
executed commands, but the following work remains before Phase 01 can be marked
ready:

1. Produce the complete route/page/API/controller inventory with unique entries.
2. Classify every active role module and identify demo providers by runtime caller.
3. Map backend entities, relationships and migrations semantically rather than by
   filename search.
4. Record the complete existing-change boundary and avoid attributing prior edits
   to the discovery pass.
5. Resolve the Java/Maven environment setup convention without changing project
   dependencies.

## Next action

Continue Phase 00 with the unique route-to-controller inventory and the
frontend-to-backend contract index. No implementation change should begin until
that inventory identifies a confirmed defect or missing contract.

