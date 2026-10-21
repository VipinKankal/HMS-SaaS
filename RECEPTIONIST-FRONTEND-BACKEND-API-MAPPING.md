# Receptionist frontend/backend API mapping

Status: PARTIAL — verified against controller mappings on 2026-10-21.

| Frontend area | HTTP mapping | Backend controller | Permission / scope | Notes |
|---|---|---|---|---|
| Dashboard | `GET /api/v1/receptionist/dashboard` | `ReceptionistDashboardController` | `RECEP_DASHBOARD_VIEW`; authenticated organization and branch | Used by dashboard and polled every 30 seconds. |
| Patients | `GET/POST/PUT /api/v1/patients` | `PatientController` | Patient RBAC and tenant scope | Shared `patientService`; no duplicate module. |
| Patient profile | `GET /api/v1/receptionist/patient-profile/{patientId}` | `PatientProfileController` | `RECEP_PATIENT_VIEW` | Available in the API façade for profile integration. |
| Appointments | `GET/POST /api/v1/appointments`; `GET /available-slots`; `POST /{id}/check-in`, `/cancel`, `/no-show` | `AppointmentController` | Appointment service authorization and branch scope | Shared `appointmentService`; tokens stay server-authoritative. |
| Doctor schedules | `GET /api/v1/doctors`, `GET /api/v1/doctors/{id}/schedules` | Doctor controllers | Backend RBAC | Read-only receptionist view. |
| Queue | `GET /api/v1/opd/queue` | `OpdQueueController` | Queue policy | Existing client corrected from obsolete `/opd-queue`; clinical start is not exposed in the receptionist UI. |
| Admission requests | `GET/POST /api/v1/admission-requests`, `POST /{id}/submit`, `GET /{id}/admission-slip` | `AdmissionRequestController` | `RECEP_ADMISSION_VIEW/CREATE` | Approve/finalize omitted from receptionist UI. Finalize requires `Idempotency-Key` and authorization. |
| Advice / transfers / passes | `GET /doctor-advice/patient/{id}`, `GET/POST /bed-transfer-requests`, `GET/POST /attendant-passes` | Receptionist controllers | `RECEP_ADMISSION_VIEW`, `RECEP_BED_VIEW` | API façade only where a form requires backend IDs. |
| Discharge status | `GET /discharge-clearances/admission/{id}` | `DischargeClearanceController` | `RECEP_DISCHARGE_VIEW` | No clearance mutation is surfaced. |
| Billing | `GET /patient-bills`, `POST /patientbilling/bills/{id}/payments`, `POST /patientbilling/refunds` | Billing controllers | Billing permissions and tenant scope | Shared billing service; no successful-payment fallback. |
| Worklist | `GET /api/v1/receptionist/worklist` | `DailyWorklistController` | `RECEP_WORKLIST_VIEW` | Used directly. |
| Tasks / handovers | `/api/v1/receptionist-tasks`, `/api/v1/shift-handovers` | Receptionist controllers | `RECEP_TASK_VIEW`, `RECEP_HANDOVER_VIEW` | Tasks integrated; handover form depends on backend-provided staff identifiers. |

All calls use the existing Axios client: JWT/request-id interceptors, normalized failures, and no demo/fake-data fallback.
