# Receptionist Workflow Gap Analysis

| Workflow | Status | Priority | Evidence / action |
|---|---|---:|---|
| Registration and duplicate verification | COMPLETE | P1 | Existing registration and canonical patient search are live; human duplicate verification is retained. |
| Patient Profile 360 | PARTIALLY IMPLEMENTED | P1 | Profile, visits, admissions and documents are connected; direct-refresh selection remains limited. |
| Appointment booking | PARTIALLY IMPLEMENTED | P1 | Existing appointment create/update/check-in/cancel APIs are used; no verified availability grid contract. |
| Cancellation/reschedule | PARTIALLY IMPLEMENTED | P1 | Existing state transitions are reused; complete refund workflow is permission-dependent. |
| Doctor schedule | PARTIALLY IMPLEMENTED | P1 | Schedule view is live; receptionist remains read-only. |
| Live queue | PARTIALLY IMPLEMENTED | P1 | Queue/check-in are live; token print/reprint is not verified. |
| IPD admission | PARTIALLY IMPLEMENTED | P0 | Admission advice and request lifecycle exist; atomic bed assignment UI is guarded. |
| IPD discharge | PARTIALLY IMPLEMENTED | P0 | Clearance and discharge contracts exist; receptionist cannot override medical/billing approvals. |
| Billing/payments | PARTIALLY IMPLEMENTED | P0 | Payment collection is wired with idempotency; receipt PDF and some permission mappings are incomplete. |
| Daily worklist | COMPLETE | P1 | Live worklist endpoint/page exists. |
| Tasks/handover | PARTIALLY IMPLEMENTED | P1 | Task and handover APIs are connected; some detail/receiver actions remain limited. |
| Profile/security | PARTIALLY IMPLEMENTED | P1 | Profile and session shell exists; live password/MFA verification is incomplete. |
| Reports/preferences | MISSING | P2 | No verified receptionist-scoped APIs; screens remain explicitly unavailable. |

No P0 security gap was bypassed with a frontend workaround.
