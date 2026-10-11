# HMS SaaS — API Documentation

- **Audit date:** 2026-10-11
- **Base path:** `/api/v1` (implementation); spec root bhi `/api/v1`.
- **Verification basis:** Source code (controllers), tests, `docs/04-API-Specification/API-Specification.md`, `docs/Master-Reference-Masters-Slice-Worklog.md`.

> Yeh document **implemented** endpoints ko deta hai jo `master` slice mein code mein exist karte hain, aur (source-verified) `Tier C` documentation ke liye complete unimplemented list. Koi endpoint apne dimension se invent nahi kiya gaya.
>
> **Implemented = 8 endpoints. Not implemented (documented only) = ~294 endpoints** (Doc 04).

---

## A. Implemented endpoints (production code)

### A.1 Common request/response contracts

**Success envelope** (`ApiResponse`, `ApiResponse.java`):
```json
{
  "success": true,
  "data": { ... },
  "message": "Gender master retrieved",
  "timestamp": "2026-10-11T...Z",
  "requestId": "9d2cc7b8-...-uuid4"
}
```

**Error envelope** (`ApiErrorResponse`, `ApiError`):
```json
{
  "success": false,
  "error": { "code": "GENDER_MASTER_NOT_FOUND", "message": "Gender master not found", "details": [] },
  "timestamp": "...",
  "requestId": "..."
}
```

**Pagination shape** (`PageResponse`):
```json
{ "content": [ ... ], "page": 0, "size": 20, "totalElements": 5, "totalPages": 1 }
```

**HTTP → error code mapping (implemented, tested):**

| HTTP | Code | Trigger |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Bean Validation failure (field: message) |
| 400 | `INVALID_REQUEST` | Malformed JSON; malformed path/query parameter type |
| 400 | `INVALID_REQUEST_ID` | `X-Request-Id` non-canonical UUID |
| 401 | `UNAUTHORIZED` | No/malformed/expired/bad-signature token |
| 403 | `FORBIDDEN` | Access denied (method security) |
| 404 | `RESOURCE_NOT_FOUND` | Unknown route |
| 404 | `GENDER_MASTER_NOT_FOUND` / `BLOOD_GROUP_MASTER_NOT_FOUND` | Domain record absent |
| 409 | `INVALID_STATE_TRANSITION` | Invalid subscription status transition |
| 500 | `INTERNAL_SERVER_ERROR` | Unexpected exception (generic message) |

**Common headers:** `X-Request-Id` (inbound validated/generated; echoed in response). **Authentication:** `Authorization: Bearer <JWT>` (RS256, 15-min access token).

**Public (no auth):** `GET /actuator/health`, `/v3/api-docs`, `/v3/api-docs.yaml`, `/v3/api-docs/**`, `/swagger-ui.html`, `/swagger-ui/**`.

**Validation rules (both masters):**
- `code`: required (`@NotBlank`), max 30 chars
- `name`: required (`@NotBlank`), max 100 chars
- `status`: optional, max 30 chars (free-form; no state machine — D-06 pending)
- `page`: default 0, negative clamped → 0
- `size`: default 20, `<=0` → 20, >100 clamped → 100

### A.2 Gender masters — `GenderMasterController`

Base path: `GET /api/v1/gender-masters`

| Method | Path | Purpose | Request body | Response 2xx |
| --- | --- | --- | --- | --- |
| GET | `/gender-masters` | Paged list; optional `status` filter | — | 200 `ApiResponse<PageResponse<GenderMasterResponse>>` |
| GET | `/gender-masters/{id}` | Read one by UUID | — | 200 `ApiResponse<GenderMasterResponse>` |
| POST | `/gender-masters` | Create | `GenderMasterRequest` | 201 `ApiResponse<GenderMasterResponse>` |
| PUT | `/gender-masters/{id}` | Update (full replace of code/name/status) | `GenderMasterRequest` | 200 `ApiResponse<GenderMasterResponse>` |

**`GenderMasterRequest` (JSON):** `{ "code": "M", "name": "Male", "status": "ACTIVE" }`

**`GenderMasterResponse`:** `{ "id": uuid, "code": "...", "name": "...", "status": "...", "createdAt": instant, "updatedAt": instant }`

**Query params (GET list):** `status` (optional string filter, exact match), `page` (default 0), `size` (default 20, max 100).

**Errors:** 404 `GENDER_MASTER_NOT_FOUND` for unknown id; 400 validation; 401 unauth.

**Persistence note:** `code`, `name`, `status`, `createdAt`, `updatedAt` DB columns nullable (D-02); API enforces `code`/`name`. `code` unique **not** enforced (D-05).

### A.3 Blood group masters — `BloodGroupMasterController`

Base path: `GET /api/v1/blood-group-masters`

| Method | Path | Purpose | Request body | Response 2xx |
| --- | --- | --- | --- | --- |
| GET | `/blood-group-masters` | Paged list; optional `status` filter | — | 200 `ApiResponse<PageResponse<BloodGroupMasterResponse>>` |
| GET | `/blood-group-masters/{id}` | Read one | — | 200 `ApiResponse<BloodGroupMasterResponse>` |
| POST | `/blood-group-masters` | Create | `BloodGroupMasterRequest` | 201 `ApiResponse<BloodGroupMasterResponse>` |
| PUT | `/blood-group-masters/{id}` | Update | `BloodGroupMasterRequest` | 200 `ApiResponse<BloodGroupMasterResponse>` |

**`BloodGroupMasterRequest`:** `{ "code": "A+", "name": "A Positive", "status": "ACTIVE" }`

**Errors:** 404 `BLOOD_GROUP_MASTER_NOT_FOUND`; 400 validation; 401 unauth.

---

## B. API behavioural notes (tested)

- Validation errors **do not echo submitted values** (privacy hardening).
- Malformed bearer token / expired token / wrong signature → 401.
- Unknown route → 404 `RESOURCE_NOT_FOUND`.
- Invalid `X-Request-Id` → 400 `INVALID_REQUEST_ID`; no client-value echo.
- Health endpoint always `UP` until DB configured; details hidden.
- springdoc UI `/swagger-ui.html` lists only implemented endpoints (OpenAPI).

---

## C. Documented-but-not-implemented (Tier C, from Doc 04)

~294 unique endpoints documented: **GET 137, POST 110, PUT 31, PATCH 9, DELETE 7** (Doc 04 parso count kiya gaya; SQL-table rows mein repeated mentions hon).

### C.1 Auth & Users
- `POST /api/v1/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/change-password` (P0-3 blocked)
- `GET /api/v1/me`, `/me/permissions`, `/me/features`, `/me/branches`
- `POST /api/v1/me/branches/{branchId}/select`
- User module: `GET/POST /users`, `GET/PUT/PATCH /users/{userId}`, `/users/{userId}/status`, `/users/{userId}/reset-password`, `/users/{userId}/roles` (+ DELETE roles/{roleId})

### C.2 Companies / Organizations / Branches / Departments
- Companies: 5 routes; Organizations: 5 routes; Branches: 5 routes; Departments: 5 routes (P0-1 blocked)

### C.3 Roles & Permissions
- `GET/POST /roles`, `GET/PUT/DELETE /roles/{roleId}`, `GET/PUT /roles/{roleId}/permissions`

### C.4 Patients
- `GET/POST /patients`, `GET/PUT/PATCH /patients/{patientId}`, `/contacts`, `/identifiers`, `/consents` (archive → PATCH)

### C.5 Doctors
- `GET/POST /doctors`, doctors/{doctorId} CRUD, `/fees`, `/leaves`, `/schedules`, `/blocked-slots`

### C.6 Appointments
- `GET/POST /appointments`, availability, {appointmentId} GET/PUT, `/confirm`, `/check-in`, `/complete`, `/cancel`, `/no-show`

### C.7 OPD
- `GET/POST /opd/visits`, {visitId} GET, `/check-in`, `/clinical-notes`, `/consultation`, `/diagnoses`, `/prescriptions`, `/vitals`, `/complete`; queue: `GET /opd/queue`, `/queue/{visitId}/call`, `/queue/{visitId}/start`

### C.8 Clinical & Prescriptions & Discharge
- `consultations` (3), `clinical-notes` (3), `prescriptions` (5), `discharges` (1) endpoints

### C.9 IPD
- `GET/POST /admissions`, bed: `/admissions/{admissionId}/bed-assignment|bed-release|bed-transfer`, `/discharge` GET/POST, doctors add/delete
- `wards` (3), `rooms` (3), `beds` (3 incl `/available`) endpoints

### C.10 Laboratory
- 24 endpoints: `lab/orders` CRUD + `/cancel`, `/samples`, `/order-items/{itemId}/results`, `/results/{resultId}/verify|amend|finalize`, `/samples/{sampleId}/receive|collect|reject`, `/lab/orders/{orderId}/report`, `/lab/reports/{reportId}/amend|finalize`, `lab/reports/{reportId}/generate`

### C.11 Radiology & DICOM
- `radiology/modalities` POST, `/procedures`, `/procedure-categories`, `/orders` + `/schedule`, `/studies` GET + `{studyId}` + `/start|complete|report`, `/reports/{reportId}/amend|finalize`
- `dicom/studies` (GET/studies/{studyId}, /series, /instances, /viewer)

### C.12 Patient Billing (hospital)
- `patient-bills` (3), `patient-charges` (3), `patient-payments` (3), `patient-refunds` (5), `patient-receipts` (3 incl `/pdf`)

### C.13 SaaS Billing
- `subscriptions` (7): create, {id}/activate|pause|resume|cancel
- `saas/invoices` (4 + report), `saas/refunds` (3), `saas/coupons/{couponId}/usages`, `saas/reports/*` (6)

### C.14 Plans & Features
- `plans` (3), `plans/{planId}/features` (GET/PUT), `features` (4)

### C.15 Notifications & Templates & Audit
- `notifications` (2 + read-all, read), `notification-templates` (3), `audit-logs` (2)

### C.16 Patient Portal
- 17 endpoints: `portal/auth/login|refresh|logout`, `portal/me` GET/PUT, `portal/appointments`, `/visits`, `/prescriptions`, `/lab-reports`, `/radiology-reports`, `/dicom-studies` + viewer, `/documents`, `/notifications`, `/bills`, `/receipts`, `/payments`

### C.17 Documents & Webhooks & Reports
- `documents` (POST + version endpoints, 5), `webhooks/pacs`, `webhooks/payments/patient`, `webhooks/payments/saas`, `reports/*` (13 + `/reports/exports` 2 + `/download`)

---

## D. Open API contract gaps (verified)

1. **Gender/blood master endpoints Doc 04 mein defined nahi** — paths code ne `*-masters` convention follow karke bnaye (OPEN DECISION).
2. Master endpoints par **role/permission ceiling undefined** — abhi koi authenticated role bhi writes kar sakta hai (P0-4).
3. **Pagination contract** implementation-level hai: default 20, max 100 (Doc 04 specifies max 100; code clamp karta hai).
4. **Status values** for masters ek specified vocabulary nahi (D-06).
5. OpenAPI annotations/example polish pending on master controllers (swagger schema abhi auto-generated).

---

*Koi end-to-end upstream/downstream API is environment mein verify nahi (no app run). Ye documentation code + tests + Doc 04 se hai.*