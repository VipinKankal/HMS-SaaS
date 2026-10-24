# Receptionist Portal Phase 01 — Code Audit

Date: 2026-10-24

## Existing frontend

The active route is `/receptionist` behind `ReceptionistRoute`, using `ReceptionistLayout` and `ReceptionistScreenRouter`. The screen catalogue in `frontend/src/roles/receptionist/screens.js` contains 50 workflow entries. Live pages include dashboard, worklist, patient directory/registration/profile, appointments, doctor schedule, queue, IPD views, billing, tasks, handover and profile/security. Unsupported screens render an explicit unavailable state and do not use fixtures.

Relevant paths: `frontend/src/app/router.jsx`, `frontend/src/roles/receptionist/{layouts/ReceptionistLayout.jsx,ReceptionistScreenRouter.jsx,screens.js}`, `frontend/src/api/receptionist.api.js`, `frontend/src/api/appointment.api.js`, and the role page directories.

## Existing backend

The backend already exposes receptionist controllers for patient lookup/directory/profile, daily worklist, tasks, handover, admission requests, doctor advice, discharge clearances, bed transfers and attendant passes. Appointment APIs are under `AppointmentController`; IPD inventory/admission/discharge APIs are under the existing IPD controllers. Services enforce Spring Security permissions, organization context, branch scope and audit events.

## Audit matrix

| Area | Existing | Reusable | Missing/limited | Action |
|---|---|---|---|---|
| Registration/search | Live | Patient APIs and registration service | Document continuation is partial | Preserve live flow |
| Patient 360 | Live profile/history | Receptionist profile controller/service | Deep-link selection recovery | Document limitation |
| Appointments | List/create/update/check-in/cancel | Appointment service/API | Slot endpoint not verified in current controller | Do not fabricate slots |
| Queue/tokens | Queue and check-in | OPD/queue services | Dedicated print/reprint contract | Keep unavailable actions guarded |
| IPD | Admission request, advice, discharge/transfer reads | Existing IPD/receptionist services | Bed assignment and privileged finalization boundaries | Preserve authorization |
| Billing | Existing billing/payment screens | Existing bill/payment APIs | Receipt PDF and some receptionist permissions | Keep restricted |
| Tasks/handover | Live APIs | Receptionist task/handover services | Some staff-selector/detail actions | Reuse available contracts |
| Security | JWT, RBAC, tenant/branch checks | Existing route guard and Axios client | Live authenticated E2E fixture | Report blocked |

No database reset, migration rewrite, Staff Management change, pricing change, or authentication architecture change was performed for this audit.
