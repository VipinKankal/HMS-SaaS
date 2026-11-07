# AGENTS.md - HMS SaaS Project
## Permanent Codex Instructions for Senior Full-Stack, QA Automation, and Security Testing Experts

---

## 1. Repository Overview

**Project**: HMS SaaS - Hospital Management System SaaS  
**Stack**: React JSX + Vite, Spring Boot 4.1.2 + Java 25 LTS, PostgreSQL, JWT, Multi-Tenant Architecture  
**Root**: `D:\HMS-SaaS\`

### Key Directories
- `frontend/` - React Vite application (ports: 3039 dev, 4333 test)
- `backend/` - Spring Boot Maven module (compiles to jar)
- `.github/workflows/backend-ci.yml` - CI pipeline
- `INTEGRATION-TODO.md` - 49-item feature tracker
- `AGENTS.md` - **This file** (permanent Codex instructions)

---

## 2. Test Frameworks & Execution Commands

### Frontend
| Command | Purpose |
|---------|---------|
| `npm test` or `node D:\HMS-SaaS\frontend\node_modules\.bin\vitest run` | Run unit tests with Vitest |
| `npm run lint` or `node D:\HMS-SaaS\frontend\node_modules\.bin\eslint .` | Run ESLint flat config |
| `npm run build` or `node D:\HMS-SaaS\frontend\node_modules\.bin\vite build` | Production build |
| `npm run test:e2e` or `node D:\HMS-SaaS\frontend\node_modules\.bin\playwright test` | Run Playwright E2E tests |
| `npm run format` or `node D:\HMS-SaaS\frontend\node_modules\.bin\prettier . --write` | Format with Prettier |

### Backend
| Command | Purpose |
|---------|---------|
| `mvn compile` | Compile 1,191 Java sources |
| `mvn test` | Run JUnit test suite |
| `mvn clean verify -Pci` | CI profile: compile + test + ArchUnit + OpenAPI validation |
| `mvn flyway:migrate` | Run database migrations |

### Verification State
- `.m2-verification/` - Maven repository mirror with locked artifact versions
- `.verification-current/backend/` - Points to `backend/target/` for current verification

---

## 3. Test Execution Workflow (Mandatory After Every Task)

### Step 1: Frontend Lint
```bash
cd D:\HMS-SaaS\frontend && node_modules\.bin\eslint .
```
- Fix all errors before proceeding
- 0 warnings/errors required for "passed" status
- Before the first frontend command, use `npm ci` to restore the committed lockfile when `node_modules` is absent or incomplete. Do not substitute an ad-hoc `npm install` for a lockfile mismatch; report the dependency/configuration mismatch as blocked.

### Step 2: Frontend Unit Tests
```bash
cd D:\HMS-SaaS\frontend && node_modules\.bin\vitest run --reporter=verbose
```
- All existing tests must pass
- **Do not** replace real API verification with mocked responses (Acceptance Gate #45)
- **Do not** claim 100% completion unless every acceptance criterion is verified

### Step 3: Frontend Build
```bash
cd D:\HMS-SaaS\frontend && node_modules\.bin\vite build
```
- Production build must complete without errors

### Step 4: Backend Compilation
```bash
cd D:\HMS-SaaS\backend && mvn compile
```
- 1,191 sources must compile successfully
- Target: `backend/target/`

### Step 5: Backend Unit Tests
```bash
cd D:\HMS-SaaS\backend && mvn test
```
- All JUnit tests must pass
- CI profile: `mvn clean verify -Pci`

### Step 6: E2E Tests (if backend services are running)
```bash
cd D:\HMS-SaaS\frontend && node_modules\.bin\playwright test --reporter=list
```
- Requires running backend API (`http://localhost:8080`) and frontend (`http://127.0.0.1:4333`)
- Tests that authenticate via JWT, verify RBAC, tenant isolation, branch isolation
- Never bypass security, disable tests, or change approved workflows merely to make tests pass
- Only count E2E coverage toward Gates 45–48 when it exercises the deployed API with JWTs issued by the backend and persisted PostgreSQL state. Tests that seed `localStorage`, `sessionStorage`, or mock transport are UI smoke tests; retain and report them separately, but do not use them as evidence of authorization, tenant, branch, or persistence behavior.

### Step 6a: Required security coverage when affected
- Authentication: expired, missing, and valid JWT behavior.
- Authorization: role allow/deny cases for every changed protected route or endpoint.
- Isolation: a second organization and an unassigned branch must be denied or absent from results.
- Validation and persistence: invalid requests must be rejected server-side; successful mutations must survive a reload and be checked against the database/API.
- Flyway: schema changes require `mvn -Pci flyway:validate` or the CI verification profile against PostgreSQL. Never run `flyway:clean`.

### Step 7: Automatic Bug Fix & Rerun
- If any test fails due to code changes introduced by the task:
  1. Fix the confirmed bug
  2. Rerun all relevant tests (Steps 1-6)
  3. If tests still fail, mark BLOCKED and explain why

---

## 4. Coding Standards & Required Patterns

### Frontend (React + Vite + JSX)
- **File extensions**: `.jsx` for components, `.test.js`/`*.test.*` for tests
- **Import sorting**: Follow `eslint.config.mjs` groups order:
  1. `react` / `react-dom`
  2. `mui` material components
  3. `lucide-react` / `iconify`
  4. `src/services/`, `src/components/`, `src/layouts/`, `src/pages/`, `src/routes/`
  5. `src/test/` utilities
  6. CSS/sass files
- **React hooks**: `useState`, `useEffect`, `useRef`, `useMemo`, `useCallback` in alphabetical order
- **ESLint**: Must pass with 0 errors (`npm run lint`)
- **Prettier**: Must format with `npm run format`
- **No inline `&&` / `||`** in JSX without proper grouping
- **JWT auth**: All API calls go through `apiFetch` from `src/services/apiClient.js` - never direct `fetch` or `axios` without going through the service layer

### Backend (Spring Boot + Java 25 LTS)
- **Package structure**: `com.hms.roles.<role>.` under `src/main/java/`
- **Maven**: Follow `pom.xml` conventions
- **Flyway**: All DB schema changes go through migration scripts in `resources/db/migration/`
- **JPA**: Entity classes must have `@Entity`, `@Table`, proper `@Id` strategy
- **Security**: `@PreAuthorize`, `@Secured`, or `SecurityFilterChain` with JWT validation
- **No `@EnableMethodSecurity` without `-parameters` flag** - compile with `spring.jte.parameters-enabled=true` or add `@EnableMethodSecurity(parameterNameDisclosure=ParameterNameDisclosure.ENABLED)`
- **Database**: PostgreSQL - all migrations tracked by Flyway
- **Tests**: JUnit 5 + Testcontainers for integration tests
- **ArchUnit**: Architecture constraints enforced in CI profile (`-Pci`)

### Security Requirements (Mandatory)
- **JWT authentication** on all protected routes
- **RBAC enforcement**: SUPER_ADMIN, HOSPITAL_OWNER, HOSPITAL_ADMIN, RECEPTIONIST roles
- **Tenant isolation**: Every API must validate `organizationId` or hospital context
- **Branch isolation**: Hospital owner sees only their branches; admin sees assigned branches
- **Input validation**: All form inputs validated on frontend AND backend
- **Never hardcode demo/mock data in routed pages** (Acceptance Gate #45)
- **Never bypass security** to make tests pass

### Data & API Patterns
- **Real API only**: Frontend pages must use real `GET/POST /api/v1/...` endpoints, never `_mock` or demo imports
- **apiFetch** wrapper: All frontend API calls go through `src/services/apiClient.js`
- **Response handling**: Always check `response.ok`, parse JSON with `.catch(() => ({}))`, show user-friendly errors
- **Loading/empty/error/retry/pagination**: Must be verified for all data fetches (Acceptance Gate #47)
- **Save/reload/database persistence**: Must be tested for all mutations (Acceptance Gate #48)
- **Negative API cases**: Test failed API responses, 401/403/404/500 handling

### Multi-Tenant Architecture
- Every routed page must respect tenant context
- `organizationId` propagated via JWT or sessionStorage
- **Never** share data across tenants without explicit authorization
- **Branch filtering**: Hospital owner sees only their branches; SUPER_ADMIN sees all

---

## 5. Verification Gates (from INTEGRATION-TODO.md)

### Gate Status Tracking
| # | Criterion | Status |
|---|-----------|--------|
| 45 | No production route depends on synthetic records, simulated login or local authorization | Must pass before completion |
| 46 | Every mutation validates server-side permissions, tenant and workflow state | Must pass before completion |
| 47 | Loading/empty/error/retry/pagination and failed-save behavior verified | Must pass before completion |
| 48 | Save/reload/database persistence and negative API cases tested | Must pass before completion |
| 49 | Full build/test/lint passes with documented remaining environment blockers | Must pass before completion |

### Hospital Owner Section (INTEGRATION-TODO.md lines 16-26)
- [x] Authenticated layout/login, branch request submission, subscriptions
- [x] Branch list/details and organization read/name-email update
- [x] Notifications page and bell real list/read/clear APIs
- [ ] Notification pagination and authoritative unread counts
- [ ] Organization export and full editable profile fields
- [x] Personal profile/password/session management API wiring
- [x] Operations/doctor monitoring real metrics
- [x] Staff overview real directory
- [ ] Onboarding recommendation decision, admin invitation and lifecycle actions
- [ ] Hospital Admin replacement and emergency recovery
- [ ] Pricing modules: remove remaining demo publishing and cancellation

### Super Admin Section (INTEGRATION-TODO.md lines 28-35)
- [x] Basic dashboard, subscriptions/catalog APIs and onboarding request API wiring
- [ ] Onboarding detail: eliminate remaining demo handlers and hardcoded plans
- [ ] Approved records: use authoritative subscription/invitation status, not ID inference
- [ ] Hospital registration/setup/provisioning and record pages
- [ ] Notifications/security/profile/system health and all routed screens verified
- [ ] Delete unused demo stores and legacy code after caller migration

### Acceptance Gates (INTEGRATION-TODO.md lines 44-49)
- [ ] No production route depends on synthetic records, simulated login or local authorization.
- [ ] Every mutation validates server-side permissions, tenant and workflow state.
- [ ] Loading/empty/error/retry/pagination and failed-save behavior verified.
- [ ] Save/reload/database persistence and negative API cases tested.
- [ ] Full build/test/lint passes with documented remaining environment blockers.

---

## 6. Roles & Permissions Matrix

| Role | Routes | API Access |
|------|--------|-----------|
| SUPER_ADMIN | `/super-admin/*` | All organizations, all hospitals, all branches |
| HOSPITAL_OWNER | `/hospital-owner/*` | Only their organization's hospitals/branches |
| HOSPITAL_ADMIN | `/hospital-admin/*` | Only assigned branches' hospitals |
| RECEPTIONIST | `/receptionist/*` | Appointment/patient ops within assigned branch |

**JWT**: `role`, `organizationId`, `hospitalId`, `branchId` claims in token  
**apiFetch**: Auto- injects `Authorization: Bearer <token>` from sessionStorage

---

## 7. Common Patterns & Anti-Patterns

### ✅ DO
- Use `apiFetch('/api/v1/...')` for all API calls
- Handle errors with `try/catch` and `response.ok` checks
- Use `useEffect` with proper dependency arrays
- Keep imports sorted per ESLint config
- Run `npm run lint` and `npm run format` before committing
- Write unit tests for new services/hooks
- Add E2E tests for critical user flows
- Verify JWT auth is intact before API calls
- Check database persistence after mutations

### ❌ DON'T
- Import `_mock` or demo data in routed pages (use real APIs only)
- Skip `response.ok` checks or swallow errors
- Leave missing dependency arrays in `useEffect`/`useCallback`
- Modify ESLint/Prettier config without reason
- Claim 100% completion without verifying all acceptance gates
- Replace real API verification with mocked responses
- Bypass security (JWT, RBAC, tenant isolation) to make tests pass
- Commit code that doesn't pass `npm run lint`
- Use `localhost:3039` or `127.0.0.1:4333` in production code

---

## 8. Task Completion Report Template

After every coding task, agents must produce an automatic final report:

```
- Task completed: <description>
- Files modified: <list all files changed>
- Tests executed: <which test suites were run>
- Passed / Failed / Skipped / Blocked: <counts per status>
- Bugs detected: <any new issues found>
- Bugs fixed: <any bugs resolved during task>
- Remaining issues: <known blockers not yet resolved>
- Frontend/API/Database integration status: <verified / partial / blocked>
- Security verification status: <JWT auth OK / RBAC verified / tenant isolation confirmed / blocked>
- Current Progress: Completed / Partial / Current / Pending
- Next ready-to-copy Codex prompt: <brief description of what the next agent should do>
```

---

## 9. Environment Blockers (Document in Report)

If any test cannot execute, mark it BLOCKED and explain:

- **Backend not running**: Start Tomcat on port 8080, then run `mvn spring-boot:run` or use Docker/Testcontainers
- **Frontend dev server not running**: `npm run dev -- --host 127.0.0.1 --port 4333 --strictPort --mode test`
- **Database not available**: PostgreSQL must be running for backend integration tests
- **JWT not configured**: Token must be in sessionStorage for protected routes
- **E2E server port conflict**: Use `PLAYWRIGHT_PORT` env var or free up port 4333
- **Frontend dependency mismatch**: `eslint.config.mjs` imports a package not declared in `package.json`/`package-lock.json`, or a locked install cannot complete. Report the exact missing package and preserve the lockfile until its owner resolves it.
- **Synthetic E2E only**: Existing browser tests seed client-side state or fake login. They may validate rendering but do not satisfy real API or security acceptance gates.

---

## 10. Recent Changes History (Auto-maintained)

| Date | Agent | Task | Files Modified | Tests Run | Status |
|------|-------|------|----------------|-----------|--------|
| 2026-11-06 | - | Initial AGENTS.md creation | AGENTS.md | N/A | Created |
| 2026-11-06 | Codex | Established permanent verification workflow and baseline | AGENTS.md | Frontend lint/setup; backend compile/test | Partial: frontend dependency install blocked; backend 1,053 tests with 3 failures, 32 errors, 146 skipped |
| 2026-11-06 | Codex | Aligned Java 25 LTS builds and stable workspace runtime | POMs, .vscode/settings.json, .gitignore, backend/README.md, AGENTS.md, upgrade reports | Java 21 baseline; Java 25 compile/verify; frontend lint/test/build; direct CVE scan | Java 25 compilation passed; identical baseline failures (3 failures, 32 errors, 146 skipped); frontend blockers remain |

*This section will be maintained by each agent after task completion.*

---
