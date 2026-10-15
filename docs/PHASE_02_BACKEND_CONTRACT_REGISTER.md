# Phase 02 — Backend Contract Register

**Document:** Phase 02 (DOCUMENT #3) mandatory backend contract discovery
**Backend inspected:** `D:\HMS-SaaS\backend` (Java Spring Boot modular monolith), read-only
**Frontend:** `D:\HMS-SaaS\frontend`
**Verification method:** Direct source inspection (controllers, DTOs, filters, security
configuration, exception handler) plus the generated inventory `backend/docs/api-inventory.json`.
**Live OpenAPI export:** not fetched at runtime (backend was not started). Where a live `GET
/v3/api-docs` export was unavailable, the contract below is taken from the authoritative Spring
source of truth and cross-checked against `api-inventory.json`. No endpoint, header, field or schema
below is invented.

Status legend per item: **VERIFIED (source)** = confirmed by reading backend source · **DOC-ONLY**
= present in prose documentation but not independently confirmed in code · **UNRESOLVED** = contract
not determinable from source.

---

## 1. API Base Path and Versioning

| Item | Value | Status |
| --- | --- | --- |
| Base path | `/api/v1` | VERIFIED (source) |
| OpenAPI docs path | `/api-docs` (Swagger UI), `/v3/api-docs` (JSON) | VERIFIED (source `application.yml`) |
| OpenAPI version | OpenAPI 3.0 | VERIFIED (source) |
| Authenticated surface | `.anyRequest().authenticated()` except the public allowlist below | VERIFIED (source `SecurityFoundationConfig`) |

**Public endpoints** (`SecurityFoundationConfig`): `POST /api/v1/auth/login`,
`POST /api/v1/auth/refresh`, `POST /api/v1/auth/forgot-password`,
`POST /api/v1/auth/reset-password`, `/api/v1/portal/**`, `/api/v1/webhooks/**`,
`/actuator/health`, Swagger paths.

## 2. Authentication Scheme

| Item | Value | Status |
| --- | --- | --- |
| Staff authentication | OAuth2 Resource Server, **Bearer JWT** (`Authorization: Bearer <accessToken>`) | VERIFIED (source `SecurityFoundationConfig`, `OpenApiConfiguration`) |
| Portal authentication | Separate **opaque portal token** (`portalSession`), not a staff JWT; portal paths excluded from staff bearer filter | VERIFIED (source) |
| Webhooks | HMAC-SHA256 via `X-Webhook-Signature` + `X-Webhook-Timestamp` (≤300s) | VERIFIED (source) |
| Session type | `SessionCreationPolicy.STATELESS` — no server HTTP session | VERIFIED (source) |
| CSRF | **Disabled** (`csrf.disable()`) — APIs use explicit bearer headers, not cookies | VERIFIED (source) |
| Cookies | **Not used for staff auth.** CORS `allowCredentials=false`, no cookie issuance | VERIFIED (source `SecurityFoundationConfig` corsConfigurationSource) |
| Access token TTL | `HMS_ACCESS_TOKEN_TTL_MINUTES` default **15 minutes** | VERIFIED (source `application.yml`) |
| Refresh token lifetime | `HMS_REFRESH_TOKEN_LIFETIME_DAYS` default **30 days** | VERIFIED (source `application.yml`) |
| Refresh token rotation | **Yes** — `refresh` rotates and returns a new `refreshToken` | VERIFIED (source `AuthService.refresh`) |
| Logout | Revokes **all** refresh tokens for the user and revokes access tokens | VERIFIED (source `AuthService.logout`) |
| Change password | Revokes all refresh tokens for the user | VERIFIED (source `AuthService.changePassword`) |

> **Decision impact:** the browser authentication model is **bearer tokens**, not HttpOnly cookies.
> ADR 0004 is resolved by ADR 0006 accordingly. Do not implement a cookie/CSRF strategy.

### 2.1 Concrete auth contract (verified from DTOs)

| Endpoint | Method | Auth | Request body | Response `data` |
| --- | --- | --- | --- | --- |
| `/api/v1/auth/login` | POST | Public | `{ email, password, organizationId?, mfaCode? }` | `AuthResponse` |
| `/api/v1/auth/refresh` | POST | Public | `{ refreshToken }` | `AuthResponse` (rotated refresh token) |
| `/api/v1/auth/logout` | POST | Bearer | `{ refreshToken }` | `null` |
| `/api/v1/auth/change-password` | POST | Bearer | `{ currentPassword, newPassword }` | `null` |
| `/api/v1/auth/forgot-password` | POST | Public | `{ email, organizationId? }` | `null` |
| `/api/v1/auth/reset-password` | POST | Public | `{ token, newPassword }` (see DTO) | `null` |
| `/api/v1/auth/sessions` | GET | Bearer | — | `SessionResponse[]` |
| `/api/v1/auth/sessions/{sessionId}` | DELETE | Bearer | — | `null` |
| `/api/v1/auth/logout-all` | POST | Bearer | — | `null` |
| `/api/v1/auth/mfa/setup` | POST | Bearer | — | `{ secret, otpauthUri }` |
| `/api/v1/auth/mfa/enable` | POST | Bearer | `{ code }` | `null` |
| `/api/v1/auth/mfa/disable` | POST | Bearer | `{ code }` | `null` |
| `/api/v1/auth/mfa/recovery-codes` | POST | Bearer | — | `{ codes: string[] }` |

`AuthResponse` (verified `auth/dto/response/AuthResponse.java`):

```json
{
  "accessToken": "string",
  "refreshToken": "string",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": { "id": "uuid", "email": "string", "firstName": "string", "lastName": "string", "organizationId": "uuid" },
  "organization": { "id": "uuid", "name": "string", "code": "string" },
  "branches": [ { "id": "uuid", "name": "string", "code": "string" } ],
  "roles": ["string"],
  "permissions": ["string"],
  "features": ["string"]
}
```

| Item | Value | Status |
| --- | --- | --- |
| `expiresIn` unit | **seconds** (`accessTokenLifetime().getSeconds()`) | VERIFIED (source) |
| `tokenType` | literal `"Bearer"` | VERIFIED (source) |
| Permissions/features delivery | Included on login **and** refresh; also `GET /me/permissions`, `GET /me/features` | VERIFIED (source) |

### 2.2 MFA behavior (verified `AuthService.login`)

- Privileged roles (`HMS_SECURITY_MFA_REQUIRED_ROLES`, default `SUPER_ADMIN,COMPANY_ADMIN,HOSPITAL_OWNER,HOSPITAL_ADMIN`):
  - If not enrolled → `401` code **`AUTH_MFA_ENROLLMENT_REQUIRED`**.
  - If enrolled but no `mfaCode` supplied → `401` code **`AUTH_MFA_REQUIRED`**.
- Opt-in MFA users: same `AUTH_MFA_REQUIRED` when code missing.
- MFA is disabled globally by default (`HMS_SECURITY_MFA_ENABLED=false`).
- There is **no** separate "MFA challenge" endpoint: the code is posted with the login request as
  `mfaCode`. No separate MFA challenge response schema exists.

### 2.3 Login failure codes (verified)

| Code | HTTP | Meaning |
| --- | --- | --- |
| `AUTH_INVALID_CREDENTIALS` | 401 | Bad email/password (`InvalidCredentialsException`) |
| `AUTH_ACCOUNT_LOCKED` | 401 | Inactive or temporarily locked account |
| `AUTH_MFA_REQUIRED` | 401 | MFA code required |
| `AUTH_MFA_ENROLLMENT_REQUIRED` | 401 | Privileged role must enroll in MFA |
| `UNAUTHORIZED` | 401 | Missing/invalid/expired bearer token (entry point) |

## 3. Tenant / Scope Context

| Item | Value | Status |
| --- | --- | --- |
| Scope model | `TenantContext(companyId, organizationId, branchId, userId)` | VERIFIED (source) |
| Scope source | **Server-derived from the validated JWT** (`TenantContextFilter`), "Never populated from client input" | VERIFIED (source) |
| Client-supplied tenant headers | **None.** The frontend must not send tenant IDs to authorize requests | VERIFIED (source) |
| Accessible scopes | Returned on login/refresh as `organization` + `branches`, and `GET /me/branches` | VERIFIED (source) |
| Branch selection | `POST /me/branches/{branchId}/select` → `{ id, name, code, accessToken, tokenType, expiresIn }` — issues a **new branch-scoped access token**; **no new refresh token** | VERIFIED (source `MeController`, `BranchSelectionResponse`) |
| `GET /me` | `{ id, email, firstName, middleName, lastName, phone, employeeCode, status, organizationId, branchId, roles[], permissions[], features[] }` | VERIFIED (source) |

> **Note:** There is no company-switch endpoint in the verified staff surface. Company scope is
> fixed by the authenticated user's organization/JWT.

## 4. Success / Error Envelopes

Success (`common/response/ApiResponse.java`):

```json
{ "success": true, "data": {}, "message": "string", "timestamp": "Instant", "requestId": "string" }
```

Error (`common/response/ApiErrorResponse.java`, `ApiError.java`):

```json
{ "success": false, "error": { "code": "string", "message": "string", "details": ["string"] }, "timestamp": "Instant", "requestId": "string" }
```

| Item | Value | Status |
| --- | --- | --- |
| `data` on void operations | `null` (e.g. logout/change-password) | VERIFIED (source) |
| `details` type | `List<String>` (always present, possibly empty) — not an object array | VERIFIED (source `ApiError`) |
| `requestId` | Also mirrored in the `X-Request-Id` response header | VERIFIED (source `RequestIdFilter`) |
| Binary/204 responses | Document download endpoints return content; treat as non-envelope only for verified media endpoints | VERIFIED (source `DocumentController`) |
| Malformed body | `400 INVALID_REQUEST` ("Request body is missing or malformed") | VERIFIED (source) |

### 4.1 Error codes (verified from `GlobalExceptionHandler` + entry points)

| HTTP | Typical code(s) |
| --- | --- |
| 400 | `VALIDATION_ERROR`, `INVALID_REQUEST`, `INVALID_REQUEST_ID` |
| 401 | `UNAUTHORIZED`, `AUTH_INVALID_CREDENTIALS`, `AUTH_ACCOUNT_LOCKED`, `AUTH_MFA_REQUIRED`, `AUTH_MFA_ENROLLMENT_REQUIRED` |
| 403 | `FORBIDDEN` (plus domain `AuthorizationException` codes) |
| 404 | `RESOURCE_NOT_FOUND` (plus domain codes) |
| 409 | `RESOURCE_CONFLICT`, `CONCURRENT_MODIFICATION`, `INVALID_STATE_TRANSITION`, `IDEMPOTENCY_KEY_REUSED`, `CONFLICT` |
| 422 | `BUSINESS_RULE_VIOLATION` (domain code preserved) |
| 429 | `RATE_LIMIT_EXCEEDED` + `Retry-After` header |
| 500 | `INTERNAL_SERVER_ERROR` |
| 503 | `EXTERNAL_SERVICE_UNAVAILABLE` |

## 5. Request Correlation Header

| Item | Value | Status |
| --- | --- | --- |
| Request header | `X-Request-Id` | VERIFIED (source `RequestIdFilter.HEADER_NAME`) |
| Format | **Canonical UUID** `^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$`; invalid supplied value → `400 INVALID_REQUEST_ID` | VERIFIED (source) |
| Behavior | Server generates one if absent; echoes the effective value in the response header | VERIFIED (source) |
| Frontend rule | Generate a lowercase canonical UUID per request (never reuse; never send a non-UUID) | Derived |

## 6. Rate Limiting

| Item | Value | Status |
| --- | --- | --- |
| Default limit | `HMS_RATE_LIMIT_DEFAULT_LIMIT` = 100 per 60s per client IP per route | VERIFIED (source `application.yml`, `RateLimitInterceptor`) |
| Rejection | `429` code `RATE_LIMIT_EXCEEDED`, `Retry-After: <seconds>` header | VERIFIED (source) |
| Exposed CORS headers | `X-Request-Id`, `Retry-After` | VERIFIED (source) |
| Frontend rule | Never auto-retry 429; surface retry-after; no refresh on 429 | Derived |

## 7. CORS

| Item | Value | Status |
| --- | --- | --- |
| Allowed origins | `HMS_SECURITY_CORS_ALLOWED_ORIGINS` (exact HTTP(S) origins, no wildcards); default `http://localhost` | VERIFIED (source) |
| Allowed methods | GET, POST, PUT, PATCH, DELETE, OPTIONS | VERIFIED (source) |
| Allowed request headers | `Authorization`, `Content-Type`, `X-Request-Id`, `Idempotency-Key` | VERIFIED (source) |
| Exposed headers | `X-Request-Id`, `Retry-After` | VERIFIED (source) |
| Credentials | `allowCredentials=false` | VERIFIED (source) |

> Any custom header not in the allowed list (e.g. a `X-Branch-Id`) would break CORS preflight. The
> frontend sends only `Authorization`, `Content-Type`, `X-Request-Id`, and optionally
> `Idempotency-Key`.

## 8. Pagination and Filtering

| Item | Value | Status |
| --- | --- | --- |
| Query params | `page` (**0-based**, default `0`), `size` (default `20`, capped at `100`), plus per-resource filters | VERIFIED (source `PatientController`, `AppointmentController`, `PageRequests`) |
| Payload | `PageResponse { content[], page, size, totalElements, totalPages }` where `page` is 0-based (`Page.getNumber()`) | VERIFIED (source `PageResponse`) |
| Sort | No verified generic `sort` param on the inspected list endpoints | UNRESOLVED |

> **Discrepancy vs. DOCUMENT #3 baseline:** the document described paging default 20/max 100 (matches)
> but implied a 1-based page concept; the backend is **0-based**. The frontend schemas reflect
> **0-based**.

## 9. Idempotency

| Item | Value | Status |
| --- | --- | --- |
| Header | `Idempotency-Key`, pattern `[A-Za-z0-9._:-]{1,128}` | VERIFIED (source `IdempotencyService`) |
| Scope | org : branch : user : operation (server-derived) | VERIFIED (source) |
| Reuse with different body | `409 IDEMPOTENCY_KEY_REUSED` | VERIFIED (source) |
| Usage | Applied per sensitive mutation where the service calls `IdempotencyService.execute` | IMPLEMENTED (backend) / frontend does not auto-add |
| Frontend rule | Do not auto-generate idempotency keys in Phase 02 (no verified per-endpoint opt-in list); expose pass-through only | Derived |

## 10. Concurrency / Media — not exercised in Phase 02

| Item | Value | Status |
| --- | --- | --- |
| Optimistic concurrency | `409 CONCURRENT_MODIFICATION` exists; per-resource ETag/version support | UNRESOLVED |
| Document download | `GET /documents/{documentId}/content`, `/download`, `POST /issues` token flow | VERIFIED (source inventory) — not integrated in Phase 02 |
| Upload media | `POST /documents` (multipart) | VERIFIED (source inventory) — not integrated in Phase 02 |

## 11. Discrepancy Register

| # | Item | Documented baseline | Verified contract | Resolution |
| --- | --- | --- | --- | --- |
| D1 | Browser auth | cookie vs bearer "possible discrepancy" | **Bearer JWT**, CSRF disabled, `allowCredentials=false` | ADR 0006 → bearer, no cookies/CSRF |
| D2 | Page index | (implied 1-based) | **0-based**, default 0 | Schemas use 0-based |
| D3 | Error `details` | generic | `List<String>` | Schemas/tests use string[] |
| D4 | MFA | "MFA requirements" | In-login `mfaCode`, codes `AUTH_MFA_REQUIRED` / `AUTH_MFA_ENROLLMENT_REQUIRED`, **no challenge endpoint** | No invented MFA endpoint |
| D5 | Company switch | "company, organization, branch" switching | No company-switch endpoint; only branch selection | Only branch selection implemented |
| D6 | `expiresIn` | unspecified | seconds | Used as seconds |
| D7 | Validation HTTP | 400/422 | 400 for bean validation, 422 for `BusinessRuleException` | Taxonomy maps both |
| D8 | Envelope `timestamp` | ISO-8601 string | Custom `ObjectMapper` (`findAndRegisterModules`) does not disable `WRITE_DATES_AS_TIMESTAMPS`; `Instant` may serialize as an epoch **number**. Not runtime-verified. | Frontend accepts `string` **or** `number`, optional |

## 12. Contract Test Coverage in THIS Phase

Deterministic automated tests assert the frontend's handling of the verified envelope, error codes,
`X-Request-Id` UUID format, 429 `Retry-After`, single-flight refresh rotation, and 0-based
pagination. Live end-to-end verification against a running backend is tracked in
`docs/PHASE_02_BACKEND_DEPENDENCIES.md`.
