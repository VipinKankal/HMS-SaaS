# 📘 DOCUMENT #2 — PHASE 01: FRONTEND FOUNDATION & PROJECT ARCHITECTURE

**Project:** HMS SaaS Frontend / Windows Desktop
**Document purpose:** Implementation-ready foundation plan; original roadmap stages 01–04
**Status:** Proposed engineering specification — implementation not verified
**Backend status:** Existing and complete; integration only
**Scope boundary:** Infrastructure and engineering; UI/UX design deferred

---

## Governing Principles

1. The Java Spring Boot REST backend and PostgreSQL database are **already implemented**; this project plans only frontend and Windows desktop engineering.
2. Existing `/api/v1` OpenAPI contracts, permissions, tenant rules and response schemas are authoritative. Never invent an endpoint or assume an offline-specific API exists.
3. PostgreSQL is the system of record. Electron SQLite is an encrypted, scoped cache and durable outbox for *approved* offline operations.
4. A single React UI and component architecture serves browser and Electron renderer; desktop-specific capabilities are isolated behind a typed-by-contract JavaScript adapter.
5. The frontend does not grant authorization, calculate authoritative financial values, or finalize clinical records independently of the backend.
6. No UI/UX design system, dashboards, visual mockups, or HMS module screens are in scope for these documents. DOCUMENT #6 is explicitly deferred.
7. All status labels in these documents are **planned**, not claims of implementation or successful tests.

## Known Backend Integration Baseline

- Backend: Java Spring Boot modular monolith; PostgreSQL; HTTPS REST at `/api/v1`; OpenAPI/Swagger contract.
- Authentication: `POST /api/v1/auth/login`, `/refresh`, `/logout`, `/change-password`; short-lived access tokens and revocable refresh tokens.
- Tenant context: company, organization, branch, user. The server validates every scope and operation.
- Success envelope: `success`, `data`, `message`, `timestamp`, `requestId`.
- Error envelope: `success:false`, `error:{code,message,details}`, `timestamp`, `requestId`.
- Request correlation: `X-Request-Id`. Pagination defaults to 20 and is capped at 100 unless the live contract says otherwise.
- Clinical and financial transactions require server authority; idempotency is relevant for sensitive mutations.

**Contract verification gate:** Before coding, obtain the actual OpenAPI export and compare all names, schemas, headers, security schemes, status codes, pagination semantics, tenant selection, and optimistic-concurrency capabilities. The above is the documented baseline, not a substitute for the exported contract.

---

## 01. Phase Objective

Create a reproducible Windows development environment and a maintainable npm Workspaces architecture in which both browser and desktop launch the same React application. No clinical module UI is built in this phase.


## 02. Prerequisites & Version Policy

Approve Node.js LTS, npm, Git, PowerShell, VS Code, Windows Build Tools, Python and native dependency toolchains as needed. Commit `.nvmrc` or equivalent version policy, `engines` and lockfile. CI must use the approved version. Record exact versions after selection rather than guessing them.


## 03. Environment Verification

Run `node --version`, `npm --version`, `git --version`, and native build prerequisite checks on a clean Windows machine. Verify access to approved package registry and backend staging API. No credentials in source control.


## 04. Repository Bootstrap

Create private root `package.json` with `workspaces: ["apps/*", "packages/*"]`, `package-lock.json`, `.editorconfig`, `.gitignore`, `README.md`, `.env.example`, `docs/`, `scripts/`, `.github/workflows/`. Run installs from repository root and use `npm ci` in CI.


## 05. Workspace Names & Commands

Proposed workspace names: `@hms/web`, `@hms/desktop`, `@hms/app`, `@hms/ui`, `@hms/api`, `@hms/auth`, `@hms/config`, `@hms/validation`, `@hms/shared`, `@hms/desktop-bridge`. Define scripts for `dev:web`, `dev:desktop`, `build:web`, `build:desktop`, `lint`, `format:check`, `test`, `test:e2e`. The commands must be implemented and verified against package manifests.


## 06. Initial Directory Tree

```text
apps/web/src/main.jsx
apps/web/index.html
apps/web/vite.config.js
apps/desktop/src/main/index.js
apps/desktop/src/preload/index.js
apps/desktop/src/renderer/main.jsx
apps/desktop/forge.config.js
packages/app/src/App.jsx
packages/app/src/providers/
packages/app/src/router/
packages/ui/src/
packages/api/src/
packages/auth/src/
packages/config/src/
packages/validation/src/
packages/shared/src/
packages/desktop-bridge/src/
```
Keep Electron main/preload distinct from renderer, and ensure Vite build outputs and Forge resource paths agree.


## 07. Shared React Bootstrap

Build `@hms/app` with an application root, providers, initialization gate and placeholder shell only. Web and desktop renderer import the same root. Use React Router with platform-appropriate history behavior chosen after packaged-file/protocol testing; do not assume browser history works with `file://` packaging.


## 08. Vite Configuration

Configure browser entry, shared package resolution, environment variable validation, source maps appropriate to environment, output hashing and production CSP deployment plan. Only `VITE_` variables intended for public exposure may be read by browser bundles. Keep production API URL configurable without embedding secrets.


## 09. Electron Bootstrap

Create main-process entry, preload entry and renderer build. Set `contextIsolation:true`, `nodeIntegration:false`, `sandbox:true`; register restricted window navigation policy. In development load only approved localhost dev server; production load bundled assets via an approved scheme. Test packaged path resolution.


## 10. Desktop Bridge Contract

Create an adapter with `isDesktop()`, `getAppVersion()` and `getRuntimeInfo()` as safe initial capabilities. Browser adapter returns neutral supported values; Electron preload exposes only allowlisted functions. Native SQLite, updater and sync APIs are not implemented in this phase.


## 11. Shared Package Boundaries

`shared` contains pure helpers; `config` validates environment; `app` composes providers/routes; `api` and `auth` expose stubs/contracts until Phase 02; `ui` is an infrastructure-level placeholder without visual design decisions. Add import-boundary lint rules or architecture tests.


## 12. Environment Matrix

| Setting | Dev | Test | Staging | Production |
|---|---|---|---|---|
| API base URL | local/test backend | controlled fixture | staging API | production API |
| Debug logs | restricted | enabled as needed | redacted | redacted |
| Source maps | developer | test | private access | controlled upload |
| Electron devtools | enabled | conditional | disabled | disabled |
Validate missing or malformed settings at startup with a safe error message.


## 13. ESLint & Prettier

Enforce React hooks rules, no unused variables, no accidental secrets, consistent formatting, import boundaries and no Electron imports from shared/browser packages. Configure pre-commit checks only as convenience; CI remains the mandatory gate.


## 14. Source Control & ADRs

Use protected main branch, pull requests, review requirements and conventional release tags. Create ADRs for monorepo layout, renderer sharing, desktop security defaults, browser session mechanism and runtime configuration. Store decisions in `docs/architecture-decisions/`.


## 15. Foundational Tests

Vitest smoke tests for pure shared helpers and configuration parsing; React Testing Library mounts the shared root; Playwright verifies web shell; desktop smoke test verifies main/preload/renderer and blocked Node access. Test clean `npm ci`, development start and production build on Windows.


## 16. Build & Packaging Smoke Gate

Generate a browser build and a development Windows desktop package. Verify no Node APIs leak to the renderer, app assets load without the Vite dev server, and source maps/credentials are not inadvertently bundled. Production installer/signing is Phase 04.


## 17. Risk Register

Potential risks: Electron/SQLite ABI mismatch (future), workspace package export failures, Vite dev/prod divergence, unsafe renderer configuration, Windows native build tools, file-protocol routing. Assign owner, mitigation and reproducible test for each.


## 18. Phase 01 Deliverables

Repository, lockfile, README, workspace scripts, shared React root, working web entry, Electron main/preload/renderer, minimal bridge, config validation, lint/format, smoke tests, ADRs and reproducible Windows setup instructions.


## 19. Phase 01 Definition of Done

- [ ] Clean Windows setup reproducible
- [ ] `npm ci` succeeds
- [ ] Both runtimes launch shared React root
- [ ] Browser production bundle loads
- [ ] Electron packaged smoke build loads
- [ ] Main/preload/renderer separation verified
- [ ] Node integration disabled and isolation enabled
- [ ] ESLint and Prettier pass
- [ ] Basic tests pass
- [ ] No secrets or patient data in repository
- [ ] Phase evidence recorded

---

## Final Acceptance Statement

This document is accepted only after its decisions have been reviewed against the existing backend contract, the specified checks have been executed, and evidence is recorded. Creating folders or passing a local build alone does not constitute completion.
