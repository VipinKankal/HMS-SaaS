# HMS SaaS Receptionist Portal — API Integration Matrix

**Project:** D:\HMS-SaaS  
**Source of truth:** Existing Spring Boot backend controllers (read directly from Java `@RequestMapping`/`@GetMapping`/`@PostMapping`/`@PutMapping` annotations). No endpoint names were guessed.  
**Status:** All wired endpoints verified against backend source.

---

## Integration status legend
- **Connected** — frontend service calls a backend endpoint that exists with matching HTTP method/path; response unwrapped from `ApiResponse<T>` envelope.
- **Demo removed** — previously used in-memory mock data; now calls the backend.
- **Honest blocker** — no matching backend endpoint (or UI cannot supply a required backend field); frontend throws an honest error instead of simulating success.

---

## Module 01 — Dashboard

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| Dashboard KPIs (today appointments, checked in, waiting, available beds, pending tasks, pending payments, active admissions, pending admission requests, pending discharge clearances) | `dashboardService.getDashboard()` | `GET /api/v1/receptionist/dashboard` (ReceptionistDashboardController, RECEP_DASHBOARD_VIEW) | Connected |
| Today's arrivals / tokens | same dashboard response (`todayArrivals`) | `GET /api/v1/receptionist/dashboard` | Connected |
| Doctor queues / delays | same dashboard response (`doctorQueues`) | `GET /api/v1/receptionist/dashboard` | Connected |

---

## Module 02 — Patient Management

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| Patient directory list (search/filter by name/MRN/mobile/status) | `patientService.getPatients()` | `GET /api/v1/receptionist/patient-directory?q=&status=&page=&size=` (ReceptionistPatientDirectoryController, RECEP_PATIENT_VIEW) | Connected (demo removed) |
| Exact UHID/MRN lookup | `patientService.getPatient()` | `GET /api/v1/receptionist/patient-profile/{patientId}` (PatientProfileController, RECEP_PATIENT_VIEW) | Connected (demo removed) |
| Patient profile (visits, admissions, documents, mobile, email, gender) | `patientService.getPatient()` | `GET /api/v1/receptionist/patient-profile/{patientId}` | Connected (demo removed) |
| Patient visit history | `patientService.getPatient()` → `visits[]` | `GET /api/v1/receptionist/patient-profile/{patientId}` | Connected |
| Duplicate detection | `findPatientMatches()` client-side on directory data | Backend `ReceptionistPatientRegistrationRequest` enforces `duplicateCheckPerformed` + `duplicateCandidates` | Connected |
| ABHA fallback lookup | Not wired | No `/api/v1/receptionist/patient-lookup/aadhaar` call is made by UI; Aadhaar never in URL | Honest design (no lookup call in current UI) |
| ABHA number captured at registration | `createPatient()` sends `abhaNumber` + `registrationPath: 'ABHA'` | `POST /api/v1/receptionist/patient-registration` (ReceptionistPatientRegistrationController, RECEP_PATIENT_CREATE) | Connected |
| ABHA verification (standalone) | `requestAbhaVerification()` | **No backend endpoint** | Honest blocker |
| ABHA exception request / status | `requestAbhaException()` / `getAbhaExceptionStatus()` | **No backend endpoint** | Honest blocker |
| Family linking | `linkFamilyMember()` | `POST /api/v1/patients/{patientId}/family-relationships` (PatientFamilyRelationshipController) | Connected (demo removed) |
| Patient documents (list) | `getPatientDocuments()` → attached to profile | `GET /api/v1/documents/patients/{patientId}` (DocumentController) | Connected |
| Patient document file upload | `addDocumentSelection()` | `POST /api/v1/documents` exists but requires `contentBase64` + `documentTypeId` the UI does not capture | Honest blocker |
| Patient update (name/dob) | `updatePatient()` | `PUT /api/v1/patients/{patientId}` (PatientController) | Connected |

---

## Module 03 — Patient Registration

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| Registration form (quick/complete) | `createPatient()` | `POST /api/v1/receptionist/patient-registration` (RECEP_PATIENT_CREATE, Idempotency-Key header supported by client) | Connected (demo removed) |
| Server-side validation | Zod schema client-side + backend `@Valid` | `ReceptionistPatientRegistrationRequest` (NotBlank, @PastOrPresent, @Min/@Max, @Pattern mobile, @Email, @AssertTrue ABHA/family rules) | Connected |
| Required-field validation | Zod `required()` | Backend `@NotBlank`/`@NotNull` | Connected |
| Duplicate patient checks | Client-side `findPatientMatches` + backend `duplicateCheckPerformed`/`duplicateCandidates` | `POST /api/v1/receptionist/patient-registration` | Connected |
| ABHA validation | Zod `/^\d{14}$/` when `abhaMode === 'number'` | Backend `@Pattern(regexp = "|[0-9]{14}")` + `@AssertTrue hasAbhaWhenRequired` | Connected |
| Backend-generated UHID | Response `uhid` (not generated in React) | `ReceptionistPatientRegistrationResponse.uhid` | Connected |
| Save patient to PostgreSQL | `POST /api/v1/receptionist/patient-registration` | Backend persists patient | Connected |
| Open newly registered patient profile | `navigate(/receptionist/patients/{patientId})` | `patientId` from backend response | Connected |

---

## Module 04 — Appointment Management

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| Appointment list | `appointmentService.getAppointments()` | `GET /api/v1/appointments` (APPOINTMENT_VIEW) | Connected (demo removed) |
| Get appointment | `appointmentService.getAppointment()` | `GET /api/v1/appointments/{id}` | Connected |
| Book appointment | `appointmentService.createAppointment()` | `POST /api/v1/appointments` (APPOINTMENT_CREATE) | Connected (demo removed) |
| Load available slots | `appointmentService.getAvailableSlots()` | `GET /api/v1/appointments/available-slots?doctorId=&departmentId=&date=&durationMinutes=` | Connected |
| Select doctor / date / type | Form + `GET /api/v1/doctors`, `GET /api/v1/appointment-types` | DoctorProfileController / AppointmentTypeController | Connected |
| Effective consultation fee | `appointmentService.getConsultationFee()` | `GET /api/v1/appointments/consultation-fee?doctorId=&appointmentTypeId=&patientId=&scheduledAt=` | Connected |
| Confirm booking | `createAppointment()` → backend returns `AppointmentResponse` | `POST /api/v1/appointments` | Connected |
| Revalidate availability during booking | `availableSlots` called before create | Backend availability endpoint | Connected |
| Prevent double booking | Backend `AppointmentService` conflict prevention | `POST /api/v1/appointments` | Connected (backend-controlled) |
| Reschedule | `appointmentService.rescheduleAppointment()` → PUT with full request | `PUT /api/v1/appointments/{id}` (APPOINTMENT_UPDATE) | Connected |
| Cancel | `appointmentService.cancelAppointment()` | `POST /api/v1/appointments/{id}/cancel` | Connected |
| Check in | `appointmentService.requestCheckIn()` | `POST /api/v1/appointments/{id}/check-in` | Connected |
| Mark no-show | `appointmentService.requestNoShow()` | `POST /api/v1/appointments/{id}/no-show` | Connected |
| Print / reprint token | `onPrintToken(appointment)` using `opdToken` | Token issued by backend check-in | Connected (demo removed) |
| Appointment details dialog | `getAppointment()` | `GET /api/v1/appointments/{id}` | Connected |

---

## Module 05 — Doctor Duty Schedule

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| Assigned doctors / providers | `doctorService.getDoctors()` | `GET /api/v1/doctors` (DOCTOR_VIEW) | Connected (demo removed) |
| Duty shifts | `doctorService.getDoctorSchedules(doctorId)` | `GET /api/v1/doctors/{doctorId}/schedules` | Connected |
| Available dates / working hours / breaks | From `DoctorScheduleResponse` (startTime, endTime, slotDurationMinutes, effectiveFrom/To, dayOfWeek) | `GET /api/v1/doctors/{doctorId}/schedules` | Connected |
| Unavailable slots / leaves / holidays | `DoctorLeaveController`, `DoctorBlockedSlotController` exist but not called by UI | `GET /api/v1/doctors/{doctorId}/leaves`, `/blocked-slots` | Not called (read-only view preserved) |
| Doctor delays | `doctorQueues`/`dutyStatus` from dashboard | `GET /api/v1/receptionist/dashboard` | Connected |
| Current availability | `GET /api/v1/appointments/available-slots` at booking | AppointmentController | Connected |
| Schedule editing | Restricted | Editing remains Hospital Admin; receptionist is read-only + book | Preserved |

---

## Module 06 — Live Queue & Tokens

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| Today's live queue | `useAppointments()` filtered to today | `GET /api/v1/appointments` | Connected (demo removed) |
| Waiting / checked-in / called / in-consultation / completed | Appointment `status` + `queueStatus` from `AppointmentResponse` | `GET /api/v1/appointments` | Connected |
| No-show handling | `POST /api/v1/appointments/{id}/no-show` | AppointmentController | Connected |
| Queue refresh | `refetch` / `actions` mutation invalidation | TanStack Query | Connected |
| Token printing | Print slip using backend `opdToken` | Backend check-in issues `opdToken` | Connected (demo removed) |
| Token reprinting | Same print slip | Backend-issued token only | Connected |
| Estimated waiting time | `DoctorQueueSummary.estimatedWaitMinutes` from dashboard | `GET /api/v1/receptionist/dashboard` | Connected |
| Token numbers controlled by backend | `opdToken` from `AppointmentResponse` after check-in | `POST /api/v1/appointments/{id}/check-in` | Connected |

Note: `GET /api/v1/opd/queue` (OpdQueueController) exists and requires `branchId`; the current queue view is built from appointments + check-in. The OPD queue endpoint is available for future enhancement.

---

## Module 07 — Billing & Payments

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| View billable items / invoices | `billingService.getInvoices()` | `GET /api/v1/patient-bills` (PatientBillController) | Connected (demo removed) |
| Effective consultation fees | `GET /api/v1/appointments/consultation-fee` | AppointmentController | Connected |
| View patient bills | `GET /api/v1/patient-bills` | PatientBillController | Connected |
| Record authorized payments | `billingService.recordPayment()` | `POST /api/v1/patient-bills/{billId}/payments` (PatientPaymentController, Idempotency-Key) | Connected |
| Display payment status | `AppointmentResponse.paymentStatus` / bill status | Backend | Connected |
| View payment history | `GET /api/v1/patient-payments/{paymentId}` exists | PatientPaymentController | Endpoint exists, not surfaced in UI |
| Generate / print receipts | `GET /api/v1/patient-receipts` exists (`/{id}/pdf` returns 501) | PatientReceiptController | Receipt PDF not implemented by backend (501) |
| View outstanding balances | Computed from `amount - paidAmount` | Backend bill data | Connected |
| Advance deposits / refund requests | `POST /api/v1/patient-refunds` exists | PatientRefundController | Not exposed in receptionist UI (finance-controlled) |
| Financial permissions preserved | Receptionist cannot approve invoices, modify prices, or clear finances | Backend enforces; UI only reads bills + records payments | Preserved |
| Versioned tariffs / immutable pricing | `consultation-fee` returns current effective fee | Backend-controlled | Connected |

---

## Module 08 — IPD Admissions & Discharges

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| Doctor admission advice verification | `GET /api/v1/doctor-advice/patient/{patientId}` exists | DoctorAdviceController | Not surfaced in current UI |
| Admission request creation | `ipdService.createAdmissionRequest()` | `POST /api/v1/admission-requests` (RECEP_ADMISSION_CREATE) | Connected |
| Admission request status | `GET /api/v1/admission-requests/{id}` exists | AdmissionRequestController | Endpoint exists |
| Available bed board | `ipdService.getBeds()` | `GET /api/v1/receptionist/ipd/beds` (RECEP_BED_VIEW) | Connected |
| Ward / room details | WardController / RoomController exist | `GET /api/v1/wards`, `/api/v1/rooms` | Endpoints exist |
| Bed status | `GET /api/v1/beds` | BedController | Endpoint exists |
| Admission timeline | Not surfaced | — | Not surfaced |
| Admission slip | `GET /api/v1/admission-requests/{id}/admission-slip` exists | AdmissionRequestController | Endpoint exists |
| Discharge worklist | `GET /api/v1/discharges` / admission discharge | AdmissionController / DischargeController | Endpoints exist |
| Administrative discharge tasks | Not surfaced | — | Not surfaced |
| Bed transfer requests | `POST /api/v1/bed-transfer-requests` exists | BedTransferRequestController | Not exposed in UI |
| Receptionist cannot approve clinical discharge / billing clearance / bed transfer | Backend enforces `IPD_ADMISSION_UPDATE`, `IPD_BED_TRANSFER`, finance clearance | Preserved | Preserved |

---

## Module 09 — Tasks & Shift Handover

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| Assigned tasks | `taskService.getTasks()` | `GET /api/v1/receptionist-tasks` (RECEP_TASK_VIEW) | Connected (demo removed) |
| Task statuses / details | `ReceptionistTaskResponse` | `GET /api/v1/receptionist-tasks` / `/{id}` | Connected |
| Task completion | `taskService.completeTask()` | `POST /api/v1/receptionist-tasks/{id}/complete` | Connected |
| Task creation | `taskService.createTask()` | `POST /api/v1/receptionist-tasks` | Connected |
| Task cancellation | `taskService.cancelTask()` | `POST /api/v1/receptionist-tasks/{id}/cancel` | Connected |
| Shift handover | `GET/POST /api/v1/shift-handovers` exists | ShiftHandoverController | Endpoints exist, not surfaced in Tasks UI |
| Pending work / task history | Task list + `createdAt`/`updatedAt` | Backend | Connected |

---

## Module 10 — Notifications

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| Notification list | `notificationService.getNotifications()` | `GET /api/v1/notifications` | Connected |
| Unread count | `notificationService.getUnreadCount()` | `GET /api/v1/notifications/unread-count` | Connected |
| Mark as read | `markNotificationRead(id)` | `POST /api/v1/notifications/{id}/read` | Connected |
| Mark all as read | `markAllNotificationsRead()` | `POST /api/v1/notifications/read-all` | Connected |
| Clear all | `clearAllNotifications()` | `POST /api/v1/notifications/clear-all` | Connected |
| Clear one | `clearNotification(id)` | `POST /api/v1/notifications/{id}/clear` | Connected |
| Clear-cursor behavior + user/org/branch scoping | Backend-controlled | NotificationController | Preserved |
| Operational alerts | Notification list | Backend | Connected |

---

## Module 11 — Profile & Settings

| Frontend feature | Frontend call | Backend endpoint | Status |
|------------------|---------------|------------------|--------|
| Logged-in receptionist profile | `dashboardService.getProfile()` | `GET /api/v1/me` (MeController) | Connected |
| Account information | `GET /api/v1/me`, `/me/permissions`, `/me/features`, `/me/branches` | MeController | Connected |
| Authorized profile updates | `PUT /api/v1/patients/{patientId}` (for patient profile); user updates via backend | PatientController / UserController | Connected (patient) |
| Password change | `POST /api/v1/users/{id}/reset-password` exists | UserController | Endpoint exists |
| Session management | JWT + auto-refresh on 401 | `POST /api/v1/auth/refresh` | Connected |
| Logout | `clearSession('logout')` → `navigate('/login')` | Backend session invalidation | Connected |

---

## Notes on path/verb reconciliations made
Frontend service paths were corrected to match backend source:
- `GET /patients` → `GET /api/v1/receptionist/patient-directory`
- `GET /patients/:id` → `GET /api/v1/receptionist/patient-profile/{patientId}`
- `POST /patients` (registration) → `POST /api/v1/receptionist/patient-registration`
- `PATCH /patients/:id` → `PUT /api/v1/patients/{patientId}`
- `POST /patients/:id/family-links` → `POST /api/v1/patients/{patientId}/family-relationships`
- `POST /appointments/:id/cancellations` → `POST /api/v1/appointments/{id}/cancel`
- `POST /appointments/:id/check-ins` → `POST /api/v1/appointments/{id}/check-in`
- `POST /appointments/:id/no-show-requests` → `POST /api/v1/appointments/{id}/no-show`
- `GET /billing/invoices` → `GET /api/v1/patient-bills`
- `GET /handover/tasks` → `GET /api/v1/receptionist-tasks`
- `PATCH /handover/tasks/:id` → `POST /api/v1/receptionist-tasks/{id}/complete`
- `GET /doctors` → `GET /api/v1/doctors`
- `GET /ipd/admissions` → `GET /api/v1/receptionist/ipd/admissions`
