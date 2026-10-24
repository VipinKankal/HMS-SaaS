# Receptionist API integration matrix

Date: 2026-10-24. These are repository contracts, not guesses. `Implemented` means source endpoint exists; `Verified` is reserved for a passing automated or authenticated request. Authenticated browser verification still requires an available Receptionist session and running application services.

| Screens / workflow | Method and endpoint | Source / permission and scope | Status |
|---|---|---|---|
| Authenticated shell / tenant context | `GET /api/v1/auth/tenant-context` | Existing JWT/session infrastructure | Implemented; no demo login copied |
| Dashboard | `GET /api/v1/receptionist/dashboard` | Receptionist dashboard service; role and branch context | Implemented; response widget parity partial |
| Daily worklist | `GET /api/v1/receptionist/worklist` | `RECEP_WORKLIST_VIEW`, branch | Implemented |
| Patient directory | `GET /api/v1/receptionist/patient-directory?q=&status=&page=&size=` | `RECEP_PATIENT_VIEW`; reuses tenant/branch-scoped patient search and bulk-loads primary mobile contacts for the returned page | Implemented; DTO mapping unit-tested; authenticated API/E2E pending |
| Patient basic list consumers | `GET /api/v1/patients?q=&page=&size=` | Existing PatientService; now constrains RECEPTIONIST to current branch | Implemented; branch behavior unit-tested; retained for existing consumers |
| Patient basic detail | `GET /api/v1/patients/{id}` | PatientService; organization and receptionist branch match | Implemented; cross-branch denial unit-tested |
| Patient profile | `GET /api/v1/receptionist/patient-profile/{patientId}` | `RECEP_PATIENT_VIEW`; organization + branch match | Implemented; profile, visits, admission history, and documents use current branch; integration test pending |
| Patient exact UHID lookup | `GET /api/v1/receptionist/patient-lookup?hospitalPatientId=` | `RECEP_PATIENT_VIEW` + `PATIENT_IDENTIFIER_VIEW`; now uses organization+branch exact query | Implemented; unit/integration test pending |
| Patient Aadhaar lookup | `POST /api/v1/receptionist/patient-lookup/aadhaar` | Identifier permission; result constrained to current branch | Implemented; tests pending |
| Patient registration | `POST /api/v1/receptionist/patient-registration` | `RECEP_PATIENT_CREATE`; server assigns current branch and UHID | Existing endpoint reused |
| Patient family links | existing patient family relationship endpoints | Must verify receptionist branch scope and relationship permissions | Partially implemented in UI; backend scope audit pending |
| Patient documents | existing `/api/v1/documents` routes | `RECEP_DOCUMENT_VIEW`; patient ownership and branch need verification | Partially implemented |
| Appointments list/details | `GET /api/v1/appointments`, `GET /api/v1/appointments/{id}` | `APPOINTMENT_VIEW`; org+branch query | Existing endpoint reused |
| Appointment booking | `POST /api/v1/appointments` | `APPOINTMENT_CREATE`; server checks doctor, patient, department, schedule, leave, holiday, conflict; transaction lock | Existing endpoint reused; concurrent tests exist |
| Appointment availability | `GET /api/v1/appointments/available-slots?doctorId=&departmentId=&date=&durationMinutes=` | New controller/service method; `APPOINTMENT_CREATE`; branch schedule, leave, blocks, holidays and appointment overlap | Implemented; holiday suppression unit-tested; authenticated API/E2E pending |
| Appointment reschedule | `PUT /api/v1/appointments/{id}` | `APPOINTMENT_UPDATE`; lock + availability validation | Existing endpoint reused; dedicated UI partial |
| Appointment check-in | `POST /api/v1/appointments/{id}/check-in` | Existing appointment check-in permissions and branch | Existing endpoint reused |
| Appointment cancel/status | `POST /api/v1/appointments/{id}/cancel`, `POST /api/v1/appointments/{id}/status` | cancel/update permissions | Existing endpoint; UI partial |
| Doctor list/schedules | `GET /api/v1/doctors`, `GET /api/v1/doctors/{id}/schedules` | Doctor access and tenant/branch context | Existing client; schedule presentation partial |
| Queue / OPD visits | receptionist queue and OPD visit endpoints (see `receptionist.api.js`, `queue.api.js`) | `RECEP_QUEUE_VIEW`; branch | Existing clients reused; token printing/history partial |
| Admission request list/detail | `GET /api/v1/admission-requests`, `GET /api/v1/admission-requests/{id}` | `RECEP_ADMISSION_VIEW`; service organization+branch | Existing endpoint reused |
| Doctor advice lookup | `GET /api/v1/doctor-advice/patient/{patientId}` | Doctor-authored advice, receptionist admission view; must select same branch patient | Existing endpoint reused; UI partial |
| Admission request create/submit | `POST /api/v1/admission-requests`, `POST /api/v1/admission-requests/{id}/submit` | `RECEP_ADMISSION_CREATE`; backend requires valid current doctor advice; does not finalize/assign bed | Existing endpoint; wizard connected, E2E pending |
| Receptionist admission request selectors | `GET /api/v1/receptionist/ipd/admissions?status=&page=&size=` | New `RECEP_ADMISSION_VIEW`; organization + branch constrained query | Implemented; regression test pending |
| Receptionist read-only bed board | `GET /api/v1/receptionist/ipd/beds?status=&page=&size=` | New `RECEP_BED_VIEW`; organization + branch constrained query | Implemented; regression test pending |
| Canonical admissions generic list | `GET /api/v1/admissions` | Current generic service query does not prove branch authorization | Not used for receptionist UI |
| Generic bed list | `GET /api/v1/beds`, `/api/v1/beds/available` | Current BedService reads unscoped repository results | Not used for receptionist UI; do not expose |
| Bed transfer requests | `GET/POST /api/v1/bed-transfer-requests` | `RECEP_BED_VIEW`; list is branch-filtered; create verifies current-branch admission/source/target beds and available target | Existing endpoint; UI connected; regression test pending |
| Bed transfer approve/reject | `POST /api/v1/bed-transfer-requests/{id}/approve|reject` | `IPD_BED_TRANSFER`; separate authorized approver | Must not be available in Receptionist UI |
| Discharge clearances | `GET /api/v1/discharge-clearances/admission/{admissionId}` | `RECEP_DISCHARGE_VIEW`; branch | Existing endpoint; UI partial |
| Tasks | `GET/POST /api/v1/receptionist-tasks`, `POST /api/v1/receptionist-tasks/{id}/complete` | `RECEP_TASK_VIEW`; assignment/branch checks | Existing endpoint reused |
| Shift handover | `GET/POST /api/v1/shift-handovers`, `POST /api/v1/shift-handovers/{id}/acknowledge` | `RECEP_HANDOVER_VIEW`; branch/participants | Existing endpoint reused; UI partial |
| Bills | existing `/api/v1/patient-bills` routes | default Receptionist has view permission alias but services need explicit alias tests | UI exists; not yet verified for role |
| Payments/receipts | existing patient payment and receipt routes | Receptionist payment create/view permissions must be explicitly recognized by service; do not grant finance approval | UI exists; backend role-contract test pending |
| Invoice creation | patient bill create routes | `PATIENT_BILL_CREATE` not granted by default receptionist | Blocked; no bypass |
| Refunds | patient refund request/list routes | request vs view/approval must remain distinct | Partial; no approval action |
| Reports | no verified receptionist-scoped aggregation API found | requires branch-scoped server aggregation | Not implemented |
| Notification Bell/Inbox | shared notification APIs and shared NotificationBell | authenticated user/tenant/branch scope | Existing shared implementation; retained |
| Profile / security / preferences | shared profile and auth services | self-only; no preferences persistence API verified | Partial; no mock settings persisted |

## API changes in Phase 2

- Added `GET /api/v1/appointments/available-slots` using existing booking rules and branch scope. The booking endpoint remains authoritative and revalidates under its transaction lock.
- Added `GET /api/v1/receptionist/ipd/admissions` and `/beds` for branch-filtered read-only selection; generic unscoped IPD list endpoints are not used in the Receptionist portal.
- Hardened bed transfer lookup/create/approval/rejection against cross-branch record IDs; only transfer request creation is offered to the Receptionist.
- Receptionist patient list/detail and exact lookup now add branch scope at the service/repository boundary; this is role-conditional so other existing roles retain their existing contracts.
- No Flyway migration was needed.
- Authenticated API integration tests are still required before these changes can be marked verified.
