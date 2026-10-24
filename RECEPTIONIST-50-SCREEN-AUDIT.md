# Receptionist ZIP: 50-screen audit

Date: 2026-10-24. Source of truth: `.tmp-receptionist-zip/hms-receptionist-demo/src/data/screens.js`, `src/App.jsx`, `src/components/Shared.jsx`; production comparison: `frontend/src/roles/receptionist/screens.js`, `ReceptionistScreenRouter.jsx`, feature pages and backend contracts. The ZIP is a visual prototype: all its data and mutations are local fixtures. Route count verified from the ZIP catalogue: 50.

`COMPLETE` means the screen's production workflow and authorized API are available; it does not claim pixel parity. The current shared shell is ZIP-inspired, but exact screen-by-screen screenshot parity has not yet been run.

| # | ZIP screen / route | ZIP component | Production page | Data / action and API support | RBAC / scope | Status and remaining verification |
|---:|---|---|---|---|---|---|
| 1 | Receptionist Login `/auth/login` | `AuthScreen(login)` | Authenticated role route | Existing auth flow; demo login intentionally excluded | Auth/JWT/role guard | BLOCKED BY BUSINESS RULE — login is shared authentication, not a Receptionist-only page |
| 2 | Assigned Branch & Access `/auth/branch-context` | `AuthScreen(branch)` | `ReceptionistLayout` branch context | Authenticated tenant context | Backend branch context | PARTIAL — actual context shown in shell; standalone details screen incomplete |
| 3 | Session & Security `/auth/session-security` | `AuthScreen(security)` | `ProfilePage` | Existing auth/session APIs only | Security permissions | BLOCKED BY BUSINESS RULE — no verified receptionist MFA/session mutation contract |
| 4 | Receptionist Dashboard `/dashboard/overview` | `Dashboard` | `DashboardPage` | `/receptionist/dashboard` | `RECEP_DASHBOARD_VIEW`, organization + branch | PARTIAL — live dashboard, not every ZIP widget/source KPI verified |
| 5 | Daily Receptionist Worklist `/dashboard/daily-worklist` | `Listing` | `WorklistPage` | `/receptionist/worklist` | `RECEP_WORKLIST_VIEW`, branch | PARTIAL — live list, ZIP-specific actions require parity review |
| 6 | Patient Directory `/patients/directory` | `Listing` | `PatientsPage` | `/receptionist/patient-directory` + branch dashboard metrics | `RECEP_PATIENT_VIEW`, patient tenant/branch | PARTIAL — compact KPI cards and live records table added; exact ZIP visual parity/E2E remains |
| 7 | Patient Profile `/patients/patient-profile` | `Details(profile)` | `PatientProfilePage` | `/receptionist/patient-profile/{patientId}` or exact UHID lookup when opened without selection state | `RECEP_PATIENT_VIEW`; tenant + branch | PARTIAL — refresh/direct entry supported through authorized lookup; no patient ID is exposed in the URL; profile/history/document data branch-scoped |
| 8 | Visits & Tokens `/patients/visits-tokens` | `Listing` | `QueuePage` | OPD/queue APIs | `RECEP_QUEUE_VIEW`; branch | PARTIAL — token history/doctor mapping and print parity incomplete |
| 9 | Patient Documents `/patients/patient-documents` | `Listing` | `PatientProfilePage` | Document list/upload APIs | `RECEP_DOCUMENT_VIEW`; patient scope | PARTIAL — profile list exists; verification and attachment workflow not fully wired |
| 10 | Patient IPD History `/patients/patient-ipd-history` | `Listing` | `IpdPage` | Admission APIs | Admission view + branch | PARTIAL — current IPD page is request tracking, not a patient-specific timeline |
| 11 | Existing Patient Lookup `/registration/lookup` | `Listing` | `PatientsPage` | `/receptionist/patient-lookup`, `/patients` | Patient view + identifier view; branch | PARTIAL — API exists; exact duplicate-check/confirmation parity not verified |
| 12 | New Patient Registration `/registration/new-patient` | `FormScreen(registration)` | `RegistrationPage` | `POST /receptionist/patient-registration` | `RECEP_PATIENT_CREATE`; branch | PARTIAL — real persistence exists; ZIP confirmation and document steps need verification |
| 13 | Identity & Documents `/registration/identity-documents` | `FormScreen` | `RegistrationPage` | Identifier/document endpoints | Identifier/document permissions | PARTIAL — registration form adapts existing workflow; ZIP upload interaction incomplete |
| 14 | Registration Confirmation `/registration/registration-success` | `GenericScreen(success)` | `RegistrationPage` | Registration response | Patient-create permission | PARTIAL — real UHID response; standalone confirmation parity incomplete |
| 15 | Appointments Overview `/appointments/appointment-list` | `Listing` | `AppointmentsPage` | `GET /appointments` | `APPOINTMENT_VIEW`; branch | PARTIAL — real list, row details/reschedule parity incomplete |
| 16 | Book Appointment `/appointments/book-appointment` | `FormScreen(booking)` | `AppointmentsPage` | create appointment + available-slots API | `APPOINTMENT_CREATE`; branch | PARTIAL — branch-local schedule, leave, blocks, holiday and bookings filter selectable slots; booking endpoint revalidates; authenticated E2E pending |
| 17 | Doctor Auto Schedule `/appointments/doctor-schedule` | `WorkflowGuide` | `SchedulePage` | doctor directory/schedule and available-slots | `APPOINTMENT_CREATE/VIEW`; branch | PARTIAL — API-backed date/slot selection is available in appointment booking; standalone ZIP screen parity incomplete |
| 18 | Appointment Details `/appointments/appointment-details` | `Details` | `AppointmentsPage` | `GET /appointments/{id}`, check-in | appointment view/check-in; branch | PARTIAL — list actions available; standalone refreshable details incomplete |
| 19 | Reschedule / Cancel `/appointments/reschedule-cancel` | `FormScreen(reschedule)` | `AppointmentsPage` | PUT appointment; cancel/status APIs | update/cancel permissions; branch | PARTIAL — backend supports operations; dedicated reason-aware UI not complete |
| 20 | Live OPD Queue `/queue/live-queue` | `Listing` | `QueuePage` | receptionist queue APIs | `RECEP_QUEUE_VIEW`; branch | PARTIAL — live list exists; polling/real-time parity to verify |
| 21 | Token Details & Reprint `/queue/token-details` | `Details(token)` | `QueuePage` | persisted OPD visit/token | queue view/print policy | PARTIAL — canonical persisted token available; print/reprint UX incomplete |
| 22 | Queue Coordination `/queue/queue-control` | `QueueActions` | `QueuePage` | queue state APIs | exact queue action permissions | BLOCKED BY BUSINESS RULE — no receptionist status override is assumed |
| 23 | Queue History `/queue/queue-history` | `WorkflowGuide` | `QueuePage` | queue history filters | `RECEP_QUEUE_VIEW`; branch | PARTIAL — history filters/columns not proven equivalent |
| 24 | IPD Overview `/ipd/ipd-overview` | `Listing` | `IpdPage` | `/admission-requests` | `RECEP_ADMISSION_VIEW`; branch | PARTIAL — real request list; overview widgets incomplete |
| 25 | New Admission Wizard `/ipd/new-admission` | `FormScreen(admissionForm)` | `AdmissionRequestPage` | patient search, active advice lookup, create + submit admission request | `RECEP_ADMISSION_CREATE`; doctor-authored advice + branch | PARTIAL — real workflow connected; authenticated submission not E2E verified |
| 26 | Admission Advice Verification `/ipd/advice-verification` | `WorkflowGuide` | `IpdPage` | `/doctor-advice/patient/{id}` | admission view; branch | PARTIAL — endpoint exists; patient/advice selection UI missing |
| 27 | Live Bed Board `/ipd/bed-board` | `BedBoard` | `BedBoardPage` | Read-only `/receptionist/ipd/beds` query | `RECEP_BED_VIEW`; organization + branch enforced | PARTIAL — safe API and live UI added; authenticated API/E2E pending |
| 28 | Bed Assignment `/ipd/bed-assignment` | `BedBoard` | Unsupported state | Bed assignment API exists | `IPD_BED_ASSIGN` is not a receptionist grant | BLOCKED BY BUSINESS RULE — clinical/admission process and privilege required |
| 29 | Patient Transfer / Bed Change `/ipd/transfer-bed-change` | `FormScreen(transfer)` | `BedTransferPage` | branch-scoped admission/bed selectors and transfer request list/create | `RECEP_BED_VIEW`; branch checks; approval remains privileged | PARTIAL — workflow connected and service hardened; cross-branch lookup denial unit-tested; authenticated E2E pending |
| 30 | Emergency Admission `/ipd/emergency-admission` | `FormScreen(emergency)` | `IpdPage` | admission request with valid doctor advice | receptionist admission create; branch | BLOCKED BY BUSINESS RULE — emergency intake cannot bypass doctor advice/approval |
| 31 | Discharge Queue `/ipd/discharge-queue` | `Discharge` | `IpdPage` | discharge clearance APIs | `RECEP_DISCHARGE_VIEW`; branch | PARTIAL — clearance status API exists; no discharge queue page parity |
| 32 | Discharge Processing `/ipd/discharge-details` | `Discharge` | `IpdPage` | discharge processing API | medical + billing clearance; authorized finalization | BLOCKED BY BUSINESS RULE — Receptionist cannot issue doctor/finance clearances |
| 33 | Discharge History `/ipd/discharge-history` | `WorkflowGuide` | `IpdPage` | branch-scoped discharge history | discharge view; branch | PARTIAL — not separately implemented |
| 34 | Billing Overview `/billing/billing-overview` | `Listing` | `BillingPage` | bill/payment/receipt APIs | bill/payment view; branch | PARTIAL — exact role permission compatibility remains to verify |
| 35 | Create Patient Invoice `/billing/new-invoice` | `FormScreen(invoiceForm)` | Unsupported state | bill creation API exists | `PATIENT_BILL_CREATE` absent from default Receptionist grants | BLOCKED BY BUSINESS RULE — no permission expansion without approval |
| 36 | Collect Payment `/billing/payment-collection` | `FormScreen(payment)` | `BillingPage` | payment method, payment, receipt APIs | exact `RECEP_PAYMENT_CREATE` contract needs backend compatibility | PARTIAL — UI exists; role authorization must pass test before claim |
| 37 | Receipts & History `/billing/receipts` | `Listing` | `BillingPage` | payment receipts | payment view; branch | PARTIAL — real receipt list; printable canonical receipt parity unverified |
| 38 | IPD Deposits `/billing/ipd-deposits` | `Listing` | `BillingPage` | deposit/payment APIs | finance permission; branch | PARTIAL — reused payment UI is not an IPD deposit ledger |
| 39 | Refund Requests `/billing/refund-tracking` | `FormScreen(refunds)` | Unsupported state | refund request/list APIs | request vs approval permission separation | PARTIAL — role permission names mismatch; approval must stay restricted |
| 40 | Task Board `/tasks/task-board` | `Listing` | `TasksPage` | receptionist task APIs | `RECEP_TASK_VIEW`; branch | PARTIAL — live task operations present; ZIP priority parity to verify |
| 41 | Task Details `/tasks/task-details` | `Details(taskDetail)` | `TasksPage` | task detail/status APIs | assigned task ownership + branch | PARTIAL — action details need verification |
| 42 | Shift Handover `/tasks/shift-handover` | `FormScreen(handover)` | `TasksPage` | `/shift-handovers` create | `RECEP_HANDOVER_VIEW`; branch | PARTIAL — endpoint exists; ZIP-specific staff/acknowledgement UI incomplete |
| 43 | Handover History `/tasks/handover-history` | `WorkflowGuide` | `TasksPage` | handover history/acknowledge APIs | branch + participants | PARTIAL — reused page; history/action parity incomplete |
| 44 | Daily Operations Reports `/reports/daily-reports` | `Reports` | Unsupported state | no verified Receptionist aggregation | report permission + branch | BLOCKED — no verified scoped API |
| 45 | OPD & IPD Reports `/reports/opd-ipd-reports` | `Reports` | Unsupported state | no verified Receptionist aggregation | report permission + branch | BLOCKED — no verified scoped API |
| 46 | Collections Report `/reports/collection-reports` | `Reports` | Unsupported state | no verified Receptionist aggregation | finance reporting permission + branch | BLOCKED BY BUSINESS RULE — avoid deriving totals from partial pages |
| 47 | My Profile `/profile/my-profile` | `Profile` | `ProfilePage` | authenticated account profile | self-only | PARTIAL — shared profile component; ZIP visual parity not checked |
| 48 | Duty Shift & Schedule `/profile/shift-schedule` | `Profile` | `ProfilePage` | shift/roster APIs | self/branch | PARTIAL — no verified schedule-change workflow |
| 49 | Account Security `/profile/account-security` | `AuthScreen(security)` | `ProfilePage` | existing auth security APIs | self-only security policy | PARTIAL — no Receptionist-specific password/MFA/session controls verified |
| 50 | Notification Preferences `/profile/preferences` | `Preferences` | Unsupported state | shared notification system; no preferences endpoint verified | authenticated recipient | BLOCKED — do not persist fake local preferences |

## Cross-screen findings

- Routes and shell exist, but the ZIP's generic page was prototype-only and depends on hardcoded fixtures; it is not safe to copy as production.
- Several production pages are adapters to older page layouts, so 50 routes do not yet mean ZIP visual parity.
- `GET /appointments/available-slots` was missing from the backend; Phase 2 adds it using current branch schedules, leave/blocks, holidays, and branch bookings.
- Generic `/beds` and `/admissions` list services cannot be treated as receptionist-safe; new Receptionist-only read endpoints use organization+branch filters.
- Patient profile, visit, admission-history and document queries now use the Receptionist's selected branch.
- Patient list, basic detail, exact UHID lookup and Aadhaar lookup apply branch restrictions for RECEPTIONIST; focused service tests cover list and basic detail isolation.
- No database migration is justified by the gaps verified so far.
