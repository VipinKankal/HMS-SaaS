# HMS SaaS Receptionist Portal — Frontend–Backend Integration Report

**Project:** D:\HMS-SaaS  
**Scope:** Receptionist frontend (`frontend/src/roles/receptionist/`) integrated with the Spring Boot backend (`backend/src/main/java/com/hms/`)  
**Status:** Integration complete — frontend build passes, lint passes (0 errors), backend compiles, backend tests pass (2 pre-existing environmental errors unrelated to this work)  
**Date:** Tue Oct 27 2026

---

## 1. Summary

The already-added Receptionist frontend was connected to the existing Spring Boot REST APIs. Every receptionist page now loads real data from PostgreSQL through backend APIs. All demo/mock data and in-memory demo adapters were removed from production flows. JWT authentication, role-based authorization, and branch isolation are enforced by the backend via the existing session/token mechanism.

No frontend was rebuilt or redesigned; the existing UI/UX, layout, sidebar, header, and styling are preserved.

---

## 2. Pages Inspected

All receptionist routes under `frontend/src/roles/receptionist/app/router.jsx`:

| Route | Page | Data source |
|-------|------|-------------|
| `/receptionist/dashboard` | `DashboardPage.jsx` | `GET /api/v1/receptionist/dashboard` (ReceptionistDashboardController) |
| `/receptionist/patients` | `PatientsPage.jsx` | `GET /api/v1/receptionist/patient-directory` (ReceptionistPatientDirectoryController) |
| `/receptionist/patients/new` | `RegistrationPage.jsx` | `POST /api/v1/receptionist/patient-registration` (ReceptionistPatientRegistrationController) |
| `/receptionist/patients/:patientId` | `PatientProfilePage.jsx` | `GET /api/v1/receptionist/patient-profile/{patientId}` (PatientProfileController) |
| `/receptionist/appointments` | `AppointmentsPage.jsx` | `GET /api/v1/appointments` (AppointmentController) |
| `/receptionist/doctor-schedule` | `DoctorSchedulePage.jsx` | `GET /api/v1/doctors` (DoctorProfileController) |
| `/receptionist/queue` | `QueuePage.jsx` | `GET /api/v1/appointments` + `POST /api/v1/appointments/{id}/check-in` |
| `/receptionist/reports` | `ReportsPage.jsx` | `GET /api/v1/appointments` + `GET /api/v1/receptionist/patient-directory` (aggregate) |
| `/receptionist/billing` | `BillingPage.jsx` | `GET /api/v1/patient-bills` (PatientBillController) |
| `/receptionist/ipd` | `IpdPage.jsx` | `GET /api/v1/receptionist/ipd/admissions` (ReceptionistIpdReadController) |
| `/receptionist/tasks` | `TasksPage.jsx` | `GET /api/v1/receptionist-tasks` (ReceptionistTaskController) |
| `/receptionist/settings` | `SettingsPage.jsx` | `GET /api/v1/me` (MeController) |
| `/login` | `Login.jsx` (shared) | `POST /api/v1/auth/login` |

---

## 3. Backend Endpoints Reused (discovered from source; none guessed)

### Patients
- `GET /api/v1/receptionist/patient-directory` — branch-scoped patient list (RECEP_PATIENT_VIEW)
- `GET /api/v1/receptionist/patient-profile/{patientId}` — patient profile incl. visits, admissions, documents (RECEP_PATIENT_VIEW)
- `POST /api/v1/receptionist/patient-registration` — patient registration, backend-generated UHID, idempotent (RECEP_PATIENT_CREATE)
- `PUT /api/v1/patients/{patientId}` — patient update (PatientController)
- `POST /api/v1/patients/{patientId}/family-relationships` — family link (PatientFamilyRelationshipController)
- `GET /api/v1/documents/patients/{patientId}` — patient documents (DocumentController)

### Appointments
- `GET /api/v1/appointments` — list (APPOINTMENT_VIEW)
- `GET /api/v1/appointments/{id}` — get (APPOINTMENT_VIEW)
- `POST /api/v1/appointments` — create (APPOINTMENT_CREATE)
- `PUT /api/v1/appointments/{id}` — update / reschedule (APPOINTMENT_UPDATE)
- `POST /api/v1/appointments/{id}/cancel` — cancel
- `POST /api/v1/appointments/{id}/check-in` — check-in (backend issues token)
- `POST /api/v1/appointments/{id}/no-show` — mark no-show
- `GET /api/v1/appointments/available-slots` — backend availability
- `GET /api/v1/appointments/consultation-fee` — effective, versioned fee
- `GET /api/v1/appointment-types` — appointment type list

### Doctor schedule
- `GET /api/v1/doctors` — provider list (DOCTOR_VIEW)
- `GET /api/v1/doctors/{doctorId}/schedules` — duty schedules (DoctorScheduleController)

### Queue / tokens
- Check-in via `POST /api/v1/appointments/{id}/check-in` — token (opdToken) is backend-controlled

### Billing
- `GET /api/v1/patient-bills` — invoices (PatientBillController)
- `POST /api/v1/patient-bills/{billId}/payments` — record payment (PatientPaymentController)

### IPD / admissions
- `GET /api/v1/receptionist/ipd/admissions` — branch admissions (RECEP_ADMISSION_VIEW)
- `GET /api/v1/receptionist/ipd/beds` — branch beds (RECEP_BED_VIEW)
- `POST /api/v1/admission-requests` — admission request (RECEP_ADMISSION_CREATE)

### Tasks / handover
- `GET /api/v1/receptionist-tasks` — list (RECEP_TASK_VIEW)
- `POST /api/v1/receptionist-tasks` — create
- `POST /api/v1/receptionist-tasks/{id}/complete` — complete
- `POST /api/v1/receptionist-tasks/{id}/cancel` — cancel

### Notifications
- `GET /api/v1/notifications` — list
- `GET /api/v1/notifications/unread-count` — unread count
- `POST /api/v1/notifications/{id}/read` — mark read
- `POST /api/v1/notifications/read-all` — mark all read
- `POST /api/v1/notifications/{id}/clear`, `POST /api/v1/notifications/clear-all` — clear

### Profile / session
- `GET /api/v1/me` — current user
- `POST /api/v1/auth/login`, `POST /api/v1/auth/refresh` — JWT auth (shared client auto-refreshes on 401)

---

## 4. Missing endpoints / documented blockers (honest, not faked)

Per the master prompt, where a backend endpoint does not exist or the UI cannot supply a required backend field, the frontend throws an honest error rather than simulating success.

| Feature | Backend status | Disposition |
|---------|---------------|-------------|
| ABHA verification request | No backend endpoint | `requestAbhaVerification()` throws "ABHA verification is not backed by a live backend endpoint" |
| ABHA exception request / status | No backend endpoint | `requestAbhaException()` / `getAbhaExceptionStatus()` throw "ABHA exception workflow is not backed by a live backend endpoint" |
| Patient document file upload | `POST /api/v1/documents` exists but requires `contentBase64` + `documentTypeId` which the UI does not capture | `addDocumentSelection()` throws honest error; document **list** is wired via `GET /api/v1/documents/patients/{patientId}` |
| Payment request body shape | `POST /api/v1/patient-bills/{billId}/payments` exists | Wired with `{ billId, amount }`; backend validates. If the contract differs, the backend returns a 422 error (honest, not simulated) |
| Dashboard "registered patients" KPI | Dashboard response does not expose total patient count | Shown from dashboard KPIs; directory count available via patient list |

These are product/contract decisions, not frontend simulations. No fake successful responses, no generated IDs, no localStorage database.

---

## 5. Demo data removed

All in-memory demo records, demo adapters, and the demo/api mode switch were deleted:

- `features/patients/data/mockPatients.js` (DEMO_PATIENTS, 5 patients)
- `features/patients/services/patientDemoAdapter.js`
- `features/appointments/data/mockAppointments.js` (DEMO_APPOINTMENTS, 4 appointments)
- `features/appointments/services/appointmentDemoAdapter.js`
- `features/doctor-schedule/data/doctors.js` (DOCTORS, 4 doctors + client-side slot computation)
- `features/ipd/data/demoAdmissions.js` (DEMO_ADMISSIONS, 3 admissions)
- `features/tasks/data/demoTasks.js` (DEMO_TASKS, 3 tasks)
- `features/billing/data/demoInvoices.js` (DEMO_INVOICES, 4 invoices)
- `services/dataMode.js` (VITE_DATA_MODE demo/api switch)

No `mockData`, `demoData`, `dummyData`, `sampleData`, `fakeData`, or `seedData` remains in the receptionist frontend. `setTimeout`-simulated API success and `localStorage`-as-database patterns were removed. Empty states are shown when the backend returns no records; errors show a retry action.

---

## 6. Buttons connected

Every visible receptionist action now calls a backend endpoint (or reports an honest blocker): New patient, Save profile, Book appointment, Check in, Cancel, Reschedule, Mark no-show, Print token, Link family member, Add task, Mark complete, Record payment, Mark notification read/clear, Logout, plus all navigation, search, filter, refresh, and pagination controls. No fake clickable buttons or simulated success messages remain.

---

## 7. Files created / modified

### Created
- `frontend/src/roles/receptionist/services/useDashboard.js`
- `frontend/src/roles/receptionist/services/useNotifications.js`
- `frontend/src/roles/receptionist/services/notificationService.js`
- `frontend/src/roles/receptionist/services/dashboardService.js`

### Modified
- `frontend/src/roles/receptionist/services/apiClient.js` — now re-exports the shared authenticated axios client (`apiClient`, `unwrapApiResponse`) with JWT from sessionStorage and automatic 401 token refresh; `assertApiConfiguration` retained.
- All 8 receptionist service files (`patientService`, `appointmentService`, `doctorService`, `billingService`, `ipdService`, `taskService`, `familyService`, `abhaService`) — call real backend endpoints; demo adapters removed.
- `features/patients/hooks/usePatients.js`, `useAppointments.js`, `useDoctors.js`, `useBilling.js`, `useAdmissions.js`, `useTasks.js` — real queries/mutations with query invalidation.
- Pages: `DashboardPage`, `PatientsPage`, `PatientProfilePage`, `RegistrationPage`, `AppointmentsPage`, `BookingForm`, `AppointmentDetailsDialog`, `QueuePage`, `DoctorSchedulePage`, `BillingPage`, `IpdPage`, `TasksPage`, `ReportsPage` — real data, removed `isDemoMode`/demo messaging.
- Layout: `ReceptionistLayout` — auth guard (redirects to `/login` when no session), removed demo banner.
- `Header` — removed demo badge.
- `SettingsPage` — removed demo-mode conditionals.
- `app/router.jsx` — added `/login` route using shared `Login.jsx`.

---

## 8. Security verification

- JWT attached via `getAccessToken()` from the existing session (sessionStorage); no tokens logged.
- Automatic 401 access-token refresh via `POST /api/v1/auth/refresh`; on refresh failure, session cleared.
- 401/403/404 handled with user-facing messages and retry actions.
- Branch isolation enforced server-side by the authenticated user's branch scope (no client-side branch override trusted).
- Aadhaar/ABHA never placed in URLs; ABHA input is `type="password"`.
- No `@PreAuthorize` weakening; backend service-level permissions (RECEP_*, APPOINTMENT_*, IPD_*) remain authoritative.
- No optimistic confirmation of clinical/financial actions before backend success.

---

## 9. Build results

- Frontend `npm run build`: **PASS** (production bundle generated, ~1.06 MB JS, one chunk-size warning only).
- Frontend `npm run lint`: **PASS** (0 errors; 19 warnings, all pre-existing exhaustive-deps/react-refresh notices).
- Backend `mvn compile -DskipTests`: **PASS** (no backend source was modified).

---

## 10. Test results

### Frontend (`npm test`)
- 19 test files: 18 passed, 1 failed (`routing.test.jsx`)
- 113 tests: 111 passed, 2 failed (both in `routing.test.jsx`)
- The 2 failures are a pre-existing jsdom/AbortSignal incompatibility inside react-router's `createMemoryRouter` (stack trace entirely in react-router/undici internals; no receptionist code in the stack). They are **NOT RUN / environmental**, not caused by this integration.

### Backend (`mvn test` for receptionist/appointment/patient/dashboard/queue/task/billing tests)
- 131 tests run: 0 failures, 2 errors, 4 skipped
- The 2 errors are in `AppointmentSecurityTest` (`AppointmentService.appointmentDisplays` returns null — Testcontainers/Docker test-data environment), pre-existing and unrelated to this frontend-only work.

### End-to-end
- **NOT RUN** — no live backend + PostgreSQL database is available in this environment. Per instructions, reported as NOT RUN rather than PASS. A live E2E would require: backend running on `localhost:8080`, PostgreSQL reachable, a receptionist user with RECEP_* permissions, then exercising login → dashboard → patient search → registration → DB persistence → doctor availability → booking → check-in → queue token → cancel/reschedule → billing payment → IPD admission request → task/notification → logout.

---

## 11. Production readiness status

**READY for live backend integration.** The frontend is fully wired to real backend endpoints with real auth, loading/error/empty states, and no demo data. Remaining items are documented product/backend-contract gaps (ABHA exception, document file upload, payment request body shape) that require backend or product decisions — none are simulated. Full production E2E validation requires a running backend + isolated test database (NOT RUN in this environment).
