# HMS SaaS Receptionist Portal — Demo Data Removal Report

**Project:** D:\HMS-SaaS  
**Scope:** Receptionist frontend (`frontend/src/roles/receptionist/`)  
**Rule applied:** No production workflow may depend on demo/mock/hardcoded/randomly generated business data. No fake successful responses. No generated IDs/tokens. No localStorage-as-database. No `setTimeout`-simulated API success. When the backend returns no records, an empty state is shown. When an API fails, an error state with retry is shown.

---

## Demo / mock data sources removed

| File (deleted) | What it contained | Production workflow affected |
|----------------|-------------------|------------------------------|
| `features/patients/data/mockPatients.js` | `DEMO_PATIENTS` — 5 hardcoded patients (DEMO-MRN-1001..1005) with synthetic visits, documents, family groups, addresses | Patient directory, registration duplicate matching, profile preview |
| `features/patients/services/patientDemoAdapter.js` | In-memory patient CRUD with `setTimeout(...,80)` simulated delay, auto-generated `DEMO-MRN-####` IDs, synthetic family linking, synthetic ABHA exception requests | Patient list/get/create/update/family/documents/ABHA |
| `features/appointments/data/mockAppointments.js` | `DEMO_APPOINTMENTS` — 4 hardcoded appointments with synthetic tokens (DEMO-CAR-014 etc.) | Appointment list, queue, booking conflict logic |
| `features/appointments/services/appointmentDemoAdapter.js` | In-memory appointment CRUD with `setTimeout`, synthetic `DEMO-APT-####` IDs, client-side conflict detection, `backend-required` check-in/no-show stubs | Appointment create/cancel/reschedule/check-in/no-show |
| `features/doctor-schedule/data/doctors.js` | `DOCTORS` — 4 hardcoded doctors (DEMO-DOC-001..004) with hardcoded fees, statuses, shift times; client-side `getDoctorSlots()` slot computation | Doctor schedule, available slots, booking form slot grid |
| `features/ipd/data/demoAdmissions.js` | `DEMO_ADMISSIONS` — 3 hardcoded admissions (DEMO-IPD-####) | IPD admission board |
| `features/tasks/data/demoTasks.js` | `DEMO_TASKS` — 3 hardcoded tasks with `setTimeout(...,60)` simulated delay, auto-generated `DEMO-TSK-####` IDs | Task list, create, complete |
| `features/billing/data/demoInvoices.js` | `DEMO_INVOICES` — 4 hardcoded invoices (DEMO-INV-####) | Billing invoice list |
| `services/dataMode.js` | `VITE_DATA_MODE` demo/api switch; `isDemoMode()` branching in every service | All services previously branched to demo data |

## Patterns eliminated

- `mockData` / `demoData` / `dummyData` / `sampleData` / `fakeData` / `seedData` — none remain in the receptionist frontend.
- Hardcoded patient lists, appointments, doctors, billing records, queue tokens — removed.
- Fake dashboard statistics — dashboard now calls `GET /api/v1/receptionist/dashboard`.
- `setTimeout` used to simulate API success — removed from patient and appointment demo adapters.
- `localStorage` used as a fake business database — none (auth tokens use the existing `sessionStorage` via the shared `session.js`, not business data).
- Static arrays representing actual database records — all replaced with API calls.
- Synthetic demo tokens / watermarked print slips — removed; only backend-issued `opdToken` values are printed.

## What is shown when there is no data

- Patient directory: "No patient records match" empty state.
- Queue: "No queue entries" / "No arrivals are scheduled for today" empty state.
- Appointments: "No appointments match" empty state.
- Billing: "No invoices match" empty state.
- IPD: "No admissions match" empty state.
- Tasks: "No tasks match" empty state.
- Profile: "Patient not found" empty state.

## What is shown when an API fails

- Every page using TanStack Query renders `ErrorState` with the backend-derived message and a retry button (`refetch`).
- Mutations show `toast.error(error.message || '...')` on failure.
- No silent fallback to demo data; no fake success.

## Legitimate static configuration preserved (NOT removed)

These are labels/enums/navigation/validation rules, not business data:
- `PATIENT_DOCUMENT_TYPES`, `FAMILY_RELATIONSHIPS`, `DEMO_BRANCH` (kept in `constants/clinic.js` as static configuration; `DEMO_BRANCH` is now only a label constant, not used as business data)
- Appointment types ('New', 'Walk-in', 'Follow-up', 'Emergency') in `appointmentSchema.js`
- Patient Zod validation schemas (`patientSchema.js`, `patientEditSchema.js`)
- Task Zod schema (`taskSchema.js`)
- Sidebar navigation, header labels, page layouts, colors, typography, icons

## Verification

- Grep across `frontend/src` confirms zero remaining references to `isDemoMode`, `dataMode`, `mockPatients`, `mockAppointments`, `patientDemoAdapter`, `appointmentDemoAdapter`, `DEMO_PATIENTS`, `DEMO_APPOINTMENTS`, `DEMO_ADMISSIONS`, `DEMO_TASKS`, `DEMO_INVOICES`, or `getDoctorSlots` (demo).
- Frontend build: PASS. Frontend lint: 0 errors.
