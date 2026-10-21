# Receptionist RBAC and security matrix

Status: PARTIAL — frontend guard and visibility are implemented; backend authorization remains authoritative.

| Capability | Receptionist UI | Backend boundary |
|---|---|---|
| Dashboard, patients, registration | Available | `RECEP_DASHBOARD_VIEW`, `RECEP_PATIENT_*` and tenant/branch checks |
| Appointment and schedule viewing | Available | Appointment/doctor service checks |
| Queue viewing | Available | Queue service authorization; no clinical start action |
| Admission request tracking | Available | `RECEP_ADMISSION_VIEW/CREATE` |
| Approve or finalize admission | Not exposed | Requires privileged admission authorization; finalize is idempotent |
| Privileged bed assignment/transfer approval | Not exposed | `IPD_BED_TRANSFER` required |
| Medical/billing clearance or discharge confirmation | Not exposed | Dedicated discharge/financial permissions required |
| Bed cleaning completion | Not exposed | Authorized bed/housekeeping workflow only |
| Billing view | Available | Billing scope and permission checks |
| Payment/refund approval | Not exposed | Payment creation and refund approval remain server-controlled |
| Tasks | Available | `RECEP_TASK_VIEW` |
| Shift handover | Read/API-ready | `RECEP_HANDOVER_VIEW` |

The `/receptionist/*` tree is guarded by the verified session role `RECEPTIONIST`. It redirects unauthenticated sessions to login and non-receptionist sessions to access denied. It does not broaden HOSPITAL_ADMIN access.
