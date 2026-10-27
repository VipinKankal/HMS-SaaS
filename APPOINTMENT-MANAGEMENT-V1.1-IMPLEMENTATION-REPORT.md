# Receptionist Appointment Management V1.1 — Implementation Report

## Status

**PARTIAL.** The repository already implements the core appointment lifecycle: authorized patient/doctor booking, branch-scoped availability, fee resolution and snapshotting, follow-up eligibility, conflict-safe booking, reschedule, cancellation, no-show, and an OPD queue. This change closes the appointment check-in gap: checking in an appointment now creates/reuses the canonical OPD visit (the token/queue record) and requires `APPOINTMENT_CHECK_IN`.

## Delivered in this change

- Appointment check-in is transactional and branch/tenant scoped.
- Check-in creates the existing OPD visit/token record; it does not create a second token implementation.
- Retrying a check-in returns the existing OPD visit, preventing duplicate tokens/queue entries.
- Appointment check-in resolves the appointment doctor profile to its canonical OPD user identity.
- The receptionist UI invalidates both appointment and live-queue queries after check-in.

## Feature audit

| # | Feature | Status |
|---|---|---|
| 1–6 | Patient search, booking, branch doctor selection, availability, fee snapshot, follow-up | Implemented in existing contracts |
| 7, 11–12 | Token after check-in, check-in, live queue | Implemented and focused-tested |
| 8–10 | Records, reschedule, cancel | Partial UI; core APIs exist |
| 13–14, 18–19 | Slots, walk-in through OPD, conflicts, follow-up | Implemented/partial UI |
| 15–17 | Waiting estimate, printing/reprint, no-show | Partial; no appointment token print surface found |
| 20–24 | Notifications, leave handling, timeline, reports, emergency routing | Partial or missing product contracts/UI |

## Files changed

- `backend/src/main/java/com/hms/modules/appointment/service/AppointmentService.java`
- `backend/src/main/java/com/hms/modules/opd/service/OpdVisitService.java`
- `backend/src/main/java/com/hms/modules/opd/repository/OpdVisitRepository.java`
- Focused appointment/OPD tests and `frontend/src/roles/receptionist/appointments/AppointmentsPage.jsx`

## Database

No migration. `opd_visits.appointment_id` already provides the persisted appointment-to-token/queue association.

## RBAC and safety

The check-in endpoint now explicitly requires `APPOINTMENT_CHECK_IN`; the existing appointment scope checks and OPD branch/tenant checks remain in effect. It does not require payment collection and it does not change pricing, historical fee snapshots, or clinical priority.

## Remaining blockers

- Cancellation/reschedule reasons are UI-only request text; the existing API has no dedicated persisted cancellation-reason/history contract.
- Appointment detail drawer, token print/reprint audit, estimated wait-time, delay/leave alternatives, appointment report UI/export, timeline API, and emergency-routing workflow need separately scoped backend contracts.
- Authenticated browser verification needs a safely seeded local environment.
