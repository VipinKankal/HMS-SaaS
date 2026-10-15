# 📘 DOCUMENT #5 — PHASE 04: FRONTEND TESTING, CI/CD & PRODUCTION READINESS

**Project:** HMS SaaS Frontend / Windows Desktop
**Document purpose:** Web and Windows release verification; original roadmap stages 12–15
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

Prove the shared frontend and Windows desktop infrastructure are safe, performant, maintainable and distributable. This phase does not build dashboards, module screens or backend services.


## 02. Quality Gates

Required checks: dependency install, lint, format, unit tests, component tests, API integration tests, browser E2E, Electron E2E, tenant-security tests, offline fault tests, build artifacts, Windows installer smoke, monitoring validation and release approval.


## 03. Test Pyramid

Vitest for pure logic, schemas, permission and sync state transitions; React Testing Library for provider/router behavior; contract integration tests against controlled API; Playwright for browser workflows; Electron Playwright or equivalent for packaged desktop behavior. Prefer deterministic fixtures and sanitized test data.


## 04. Web E2E Scenarios

Start, login, invalid login, session restoration, refresh expiry, logout, protected route, permission denied, tenant/branch switch, server 500, timeout, 429, malformed API response, error boundary and safe fallback. Assert no sensitive cache leakage across identities.


## 05. Desktop E2E Scenarios

Launch packaged app, validate preload API, deny Node access, initialize encrypted DB, go offline, save approved draft, restart, reconnect, sync once, recover timeout, quarantine conflict, change user/branch, update, reinstall and inspect retained local data per policy.


## 06. Contract Testing

Compare frontend API services and schemas against the *actual* OpenAPI export. Run contract checks in CI. Ensure request IDs, pagination and error mapping behave correctly. Keep backend-owned behavior out of frontend mocks when integration evidence is required.


## 07. Security Verification

CSP and navigation checks; dependency scanning; renderer sandbox inspection; IPC fuzz/negative tests; token storage review; encrypted DB verification; cache/outbox tenant isolation; monitoring redaction; signed artifact validation. Record vulnerabilities, severity, mitigation and acceptance owner.


## 08. Performance Budgets

Establish measurable budgets for browser first render, route navigation, memory, large-table interaction, Electron cold start, SQLite query latency and sync CPU/battery/network use. Set thresholds after representative profiling; do not invent achieved metrics. Test on a documented baseline Windows device and supported browsers.


## 09. Observability

Configure Sentry or equivalent with environment, release, request correlation, scrubbed breadcrumbs and private source maps. Alert on startup crashes, auth loops, repeated sync failure, migration errors and update failure. Keep PHI and secrets out of external telemetry.


## 10. GitHub Actions Workflow

```text
Pull Request
  -> npm ci
  -> lint / prettier
  -> unit + component tests
  -> contract/integration tests
  -> web build
  -> desktop build on Windows
  -> browser + Electron smoke
  -> security scan
  -> publish test artifacts
Protected release tag
  -> repeat gates
  -> sign Windows artifacts
  -> installer / upgrade tests
  -> approved release publication
```
Protect signing credentials using restricted CI environments; do not expose them to untrusted PRs.


## 11. CI Reproducibility

Pin Node/npm, Electron and native SQLite versions, use committed lockfile, cache safely, isolate test secrets and record build provenance. Native Windows jobs are mandatory for final desktop packaging validation. Failed required checks block merge/release.


## 12. Web Deployment

Deploy static Vite assets to approved HTTPS hosting with SPA routing fallback, restrictive headers, CSP, immutable hashed asset caching and controlled configuration. Verify API CORS/CSRF alignment with the deployed backend. Test rollback to prior compatible frontend version.


## 13. Windows Packaging

Electron Forge maker choice, architecture target, native module rebuild, app metadata, icon/assets, user-data path, installation, uninstall, update, signed installer, and antivirus/SmartScreen reputation considerations must be documented and tested on clean Windows.


## 14. Code Signing & Supply Chain

Use protected signing certificate and release approvals, provenance checks, dependency/license review, artifact hashes, least-privilege publishing tokens and secure secret rotation. Unsigned developer builds must be clearly distinguished from production distributions.


## 15. Update & Migration Testing

Validate updates from the last supported desktop version, including offline conditions and unsynced outbox preservation. Test failed download, corrupt update, interrupted restart, migration error, backward incompatibility and safe recovery. Do not silently discard local operations.


## 16. Release Checklist

- [ ] All required CI jobs green
- [ ] OpenAPI contract compatibility confirmed
- [ ] No critical security blocker
- [ ] Web artifact deployed to staging and smoke-tested
- [ ] Windows installer installed on clean machine
- [ ] Code signatures verified
- [ ] Encrypted SQLite works after packaging
- [ ] Offline replay/conflict recovery passes
- [ ] Update path tested
- [ ] Telemetry redaction validated
- [ ] Rollback/recovery plan approved
- [ ] Release notes and artifact hashes recorded


## 17. Operational Runbooks

Document auth outage, API outage, offline backlog, stuck conflict, SQLite corruption, lost encryption key, expired signing certificate, failed updater, release rollback and incident response. Each runbook needs detection, safe first action, escalation owner and data-loss cautions.


## 18. Acceptance Evidence Register

Record test case ID, requirement, build SHA, platform/OS, browser/Electron version, test dataset classification, result, evidence link, date and reviewer. All deviations need explicit risk acceptance; do not mark unexecuted checks as passed.


## 19. Production Readiness Verdict

Ready only when web and Windows release artifacts have passed required security, integration, packaged runtime and recovery tests, and all blocking backend-contract dependencies are resolved or affected offline features are disabled. UI/UX design remains deferred.

---

## Final Acceptance Statement

This document is accepted only after its decisions have been reviewed against the existing backend contract, the specified checks have been executed, and evidence is recorded. Creating folders or passing a local build alone does not constitute completion.
