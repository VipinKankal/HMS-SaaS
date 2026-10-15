# 📘 DOCUMENT #3 — PHASE 02: FRONTEND CORE & EXISTING BACKEND API INTEGRATION

**Project:** HMS SaaS Frontend / Windows Desktop
**Document purpose:** Integration plan for existing Spring Boot API; original roadmap stages 05–09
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

Connect the shared React application to the *already completed* backend. Build API, session, tenant, permissions, routing, validation and error infrastructure without implementing HMS module screens.


## 02. Backend Contract Discovery

Export actual OpenAPI JSON/YAML and record API version, auth scheme, login/refresh/logout payloads, all scope headers, permission/feature responses, paging, filtering, error codes, upload/download patterns, concurrency and idempotency. Maintain a contract discrepancy register. No endpoint may be considered available merely because it appears in this plan.


## 03. API Client Structure

```text
packages/api/src/
  client/createClient.js
  client/requestInterceptors.js
  client/responseInterceptors.js
  contracts/envelopes.js
  errors/normalizeApiError.js
  services/authService.js
  services/tenantService.js      # only if actual backend supports
  query/queryKeys.js
  query/queryClient.js
```
Services use a single configured Axios client; components never import Axios directly.


## 04. Envelope Handling

Success example: `{ "success": true, "data": {}, "message": "Operation successful", "timestamp": "...", "requestId": "..." }`. Error example: `{ "success": false, "error": {"code":"PATIENT_NOT_FOUND","message":"Patient not found","details":[]}, "timestamp":"...", "requestId":"..." }`. Normalize non-envelope responses only if explicitly documented (e.g., 204, binary download). Preserve server error code and request ID.


## 05. Request Policy

Use HTTPS in staging/production, bounded timeouts, AbortSignal cancellation, request correlation and safe content types. Configure CSRF protection when cookie authentication is used. Prevent accidental duplicate mutations. Uploads/downloads must follow actual backend media and authorization contracts.


## 06. Authentication Integration

Known endpoints: `POST /api/v1/auth/login`, `/refresh`, `/logout`, `/change-password`. Verify exact request/response shapes. State machine: initializing -> unauthenticated -> authenticating -> authenticated -> refreshing -> authenticated/expired. Handle password change session policy according to backend. Keep patient portal auth separate.


## 07. Token/Cookie Storage Decision

Document actual backend browser deployment. Prefer HttpOnly/Secure/SameSite cookies if supported, including CSRF model; otherwise approve a minimal-exposure bearer strategy. Desktop uses OS-protected credential storage and avoids persisting access tokens unnecessarily. No refresh token in browser localStorage by default; no plaintext credentials in SQLite.


## 08. Refresh Concurrency & Logout

Use single-flight refresh so simultaneous 401s do not issue a refresh storm. Retry only eligible original requests after successful refresh. On refresh failure: clear credentials, cancel queries, remove sensitive cache, navigate to login. Logout must clear tenant context and desktop authorization state, and attempt backend session revocation.


## 09. Permissions & Feature Entitlements

Build `hasPermission`, `hasAnyPermission`, `hasAllPermissions` and `isFeatureEnabled` against *actual backend identifiers*. Use checks for routes, navigation and action visibility. Backend 403 remains final authority; UI hiding is not security. Permissions and feature flags must refresh after branch/role/subscription changes.


## 10. Tenant & Branch Context

Track companyId, organizationId, branchId, userId and backend-granted scopes. Switching context must verify selection against accessible scopes, cancel in-flight requests, invalidate scoped cache and reload permissions/features. Never use client-supplied IDs to bypass server tenant authorization.


## 11. TanStack Query Design

Query keys must include identity and scope where needed: `['patients', userId, organizationId, branchId, filters]`. Configure conservative stale time for sensitive data; avoid persisting PHI in browser storage. Mutations invalidate related keys only after success. Define cancellation, pagination and optimistic-update policies per domain; avoid optimistic financial/clinical finalization.


## 12. React Router & Guards

Route groups: public auth, authenticated shell, tenant-required, branch-required, permission-required, feature-required, forbidden, not-found and error routes. Guards must wait for session restoration and avoid flashing unauthorized records. Routing architecture only; page UI remains deferred.


## 13. State Boundaries

Context/hooks manage auth presentation, active organization/branch, application preferences and platform capabilities. TanStack Query manages backend records. Desktop SQLite and outbox state is accessed through an adapter; do not duplicate it in global React Context.


## 14. Zod Boundary Validation

Validate environment config, forms and critical response envelopes. Reconcile all field constraints with actual OpenAPI; never invent patient or clinical schemas. Zod does not replace backend validation. Display backend validation details safely and without exposing sensitive internals.


## 15. Error Taxonomy

Map 400/422 to input/business validation, 401 to session lifecycle, 403 to denied, 404 to missing, 409 to conflict, 429 to rate-limited, 5xx to server failure, timeout/offline to network state. Distinguish retryable transport errors from permanent business rejections. Preserve `requestId` for support.


## 16. Observability & Privacy

Record sanitized error category, operation, request ID, release and environment. Do not log tokens, passwords, patient clinical payloads, billing secrets or encryption keys. Source map uploads must be private. Use production-safe messages and controlled diagnostics.


## 17. Integration Test Matrix

| Scenario | Required check |
|---|---|
| Valid login | Session established per backend contract |
| Invalid login | Safe error; no credential leak |
| Expired token | Controlled refresh or logout |
| Simultaneous 401s | One refresh attempt |
| Permission revoked | Action blocked by backend; UI updates |
| Branch switch | Old cache and requests cannot leak |
| Malformed response | Contract error handled safely |
| Rate limit | No uncontrolled retry |
| Request ID | Preserved through error handling |
| Feature disabled | UI hidden and backend denial respected |


## 18. Backend Dependency Register

Record missing or unclear endpoints/contracts without altering backend in this phase: accessible scopes, permission catalog, feature entitlements, session revocation, ETag/version support, idempotency behavior, offline device policy. Resolve with existing backend team or explicitly defer dependent functionality.


## 19. Phase 02 Definition of Done

- [ ] OpenAPI contract reviewed
- [ ] Axios centralized
- [ ] Response/error normalization tested
- [ ] Session lifecycle verified against real backend
- [ ] Browser and desktop credential strategy reviewed
- [ ] Permission and feature helpers tested
- [ ] Tenant/branch cache isolation tested
- [ ] Router guards tested
- [ ] Zod schemas reconciled to API
- [ ] Sensitive logging redacted
- [ ] No speculative API usage in production code
- [ ] Acceptance evidence recorded

---

## Final Acceptance Statement

This document is accepted only after its decisions have been reviewed against the existing backend contract, the specified checks have been executed, and evidence is recorded. Creating folders or passing a local build alone does not constitute completion.
