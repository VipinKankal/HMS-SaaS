# Codex API Implementation Checklist

Owner: **Codex** (independent verification agent; may also implement its own tasks when assigned).

Master register: `API-IMPLEMENTATION-TODO.md`. OpenCode's work: `OPENCODE-API-TODO.md`.

Legend:
- Codex Impl: `[ ]` pending | `[x]` completed | `Not Assigned` (task owned by OpenCode; Codex does not implement)
- Verification: `Pending` | `Passed` | `Failed` | `Blocked`

Codex pending counts never include OpenCode-assigned tasks. **Codex must not mark OpenCode tasks complete on OpenCode's behalf**, and OpenCode must not write Codex verification results.

## Verification queue (OpenCode-owned tasks awaiting independent verification)

| Task ID | Requirement | Codex Impl | Verification | Notes / Files |
| --- | --- | --- | --- | --- |
| GLB-01..20 | Global contract & cross-cutting rules | Not Assigned | Pending | Verify envelope, requestId, tenant/branch isolation, pagination, idempotency, feature enforcement |
| AUTH-01..04 | Auth endpoints | Not Assigned | Pending | Token rotation, lockout, revocation, audit |
| ME-01..05 | Me endpoints | Not Assigned | Pending | Branch selection access check |
| COMP-01..05 | Company endpoints | Not Assigned | Pending | Status transition rules, SUPER_ADMIN/COMPANY_ADMIN scoping |
| ORG-01..05 | Organization endpoints | Not Assigned | Pending | Tenant control |
| BR-01..05 | Branch endpoints | Not Assigned | Pending | Tenant control |
| DEPT-01..05 | Department endpoints | Not Assigned | Pending | Branch scope |
| USR-01..06 | User endpoints | Not Assigned | Pending | Sensitive permissions |
| ROLE-01..09 | Roles, permissions, user-role | Not Assigned | Pending | ROLE_ASSIGN/ROLE_REMOVE high-risk |
| PAT-01..13 | Patient + contacts + identifiers + consents | Not Assigned | Pending | Organization-level patient, no hard delete |
| DOC-01..18 | Doctor + schedule + leave + blocked-slot + fees | Not Assigned | Pending | Effective-dated fees, leave/blocked validation |
| APPT-01..10 | Appointment + state + availability | Not Assigned | Pending | Concurrency, state transitions, availability inputs |
| OPD-01..10 | OPD visit + queue + vitals | Not Assigned | Pending | Branch-specific queue |
| CLIN-01..21 | Consultation/note/diagnosis/prescription | Not Assigned | Pending | Amendment audit, no silent overwrite |
| IPD-01..22 | Admissions/beds/wards/rooms/discharge | Not Assigned | Pending | Bed concurrency, discharge finalize transaction |
| LAB-01..24 | Lab endpoints at `/lab/*` | Not Assigned | Pending | Path aliases + sample/result lifecycle |
| RAD-01..20 | Radiology endpoints | Not Assigned | Pending | Order/study/report separation |
| DCM-01..05 | DICOM endpoints at `/dicom/*` | Not Assigned | Pending | Viewer authorization |
| PBIL-01..19 | Patient billing | Not Assigned | Pending | Server-calculated totals, refund limits, idempotency |
| SBIL-01..17 | Subscription/plan/feature | Not Assigned | Pending | State transitions, SAA only |
| SBIL-18..34 | SaaS invoice/payment/coupon/refund at `/saas/*` | Not Assigned | Pending | SUPER_ADMIN/COMPANY_ADMIN only |
| NOTIF-01..07 | Notifications + templates | Not Assigned | Pending | Non-blocking delivery |
| DOCM-01..05 | Documents | Not Assigned | Pending | Server-generated keys, access control |
| PORT-01..17 | Patient portal | Not Assigned | Pending | Ownership enforced on every endpoint |
| AUD-01..02 | Audit endpoints | Not Assigned | Pending | Highly restricted access, append-only |
| RPT-01..17 | Hospital + SaaS reports | Not Assigned | Pending | Never combine patient & SaaS revenue |
| EXP-01..03 | Exports | Not Assigned | Pending | Async 202, download authorization |
| HLTH-01..02 | Health endpoints | Not Assigned | Pending | Detailed health protected |
| WHK-01..03 | Webhooks | Not Assigned | Pending | Signature, idempotency, duplicate detection, audit |

## Codex execution log

[To be populated during Codex verification]

## Correction and verification records

[To be populated as needed]
