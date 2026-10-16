# 11 - PATIENT API List

**Role code:** `PATIENT` — **NOT a staff role.** Patients authenticate via a separate realm: the **patient portal** (`/api/v1/portal/**`) using an **opaque session token**, not JWT, and not via any role/permission. Status: **IMPLEMENTED (as portal identity), NOT as RBAC role**.

## Authentication

- `POST /api/v1/portal/auth/login` — public; issues opaque session bound to one patient (`PatientPortalAuthService`).
- `POST /api/v1/portal/auth/logout` — ends session.
- All other portal endpoints require the session; the session determines *which patient* is served.
- Portal paths are `permitAll` at the Spring Security filter chain; enforcement is in-controller.

## Endpoints (self-service, own data only)

| Method | Path | Returns |
|--------|------|---------|
| GET | /api/v1/portal/me | own profile |
| GET | /api/v1/portal/appointments | own appointments |
| GET | /api/v1/portal/visits | own OPD visits |
| GET | /api/v1/portal/prescriptions | own prescriptions |
| GET | /api/v1/portal/lab-orders | own lab orders |
| GET | /api/v1/portal/lab-reports | own lab reports |
| GET | /api/v1/portal/radiology-reports | own radiology reports |
| GET | /api/v1/portal/bills | own bills |
| GET | /api/v1/portal/payments | own payments |
| GET | /api/v1/portal/receipts | own receipts |
| GET | /api/v1/portal/discharges | own discharge summaries |
| GET | /api/v1/portal/documents | own documents |
| GET | /api/v1/portal/dicom | own imaging (links/viewer) |
| GET | /api/v1/portal/notifications | own notifications |

## Status per endpoint

- **ALLOW:** all portal endpoints above (subject to session validity and service-level ownership filtering).
- **DENY:** every `/api/v1/**` staff endpoint (no JWT/role). A patient session cannot call staff APIs.
- **PROPOSED:** self-service booking/cancel, appointment reschedule, payment initiation — **not present** (see 13).

## Gaps

1. **No `PATIENT` role exists** in RBAC; isolation depends entirely on the portal binding session→patient.
2. Portal is `permitAll`; a bug in `PatientPortalAuthService` or a missing ownership filter at the service layer could expose other patients' data. **Object-level authorization must be verified per endpoint.**
3. Portal has **read-only** exposure; there is no patient-facing create/update (e.g., request appointment, update contact) endpoint.
4. No rate-limit/MFA specifics documented for the portal login beyond the global config.
5. `GET /portal/dicom` and report endpoints may proxy PHI — confirm the session→patient→study linkage.
