# Receptionist Backend Parity Report

Changed: `AppointmentResponse`, `AppointmentMapper`, and `AppointmentService`.

`GET /api/v1/appointments` and `GET /api/v1/appointments/{id}` now return authorized display fields derived server-side: patient name/MRN, doctor display name, department, appointment type, booking fee snapshot, plus existing OPD visit number and status. The list uses one batched join for the page. Payment status is deliberately `null` because no authoritative appointment-to-billing read relationship was found.

Tenant/branch filtering remains in the existing appointment query and detail scope checks. No schema migration or RBAC expansion was made.

Backend compilation/tests: **NOT VERIFIED**. Maven could not acquire the pre-existing shared parent-artifact lock at `C:\Users\vipin\.m2\repository\.locks` before resolving the project.
