# HMS SaaS - Unused / Unreached Backend APIs

**Audit date:** 2026-10-17  
**Source of truth:** `_backend_api_usage_matrix.txt` (540 route mappings)  
**Companion:** `HMS-SAAS-ALL-API-COVERAGE-MATRIX.csv` (full machine-readable matrix)

## Summary

| Metric                                                        | Count   |
| ------------------------------------------------------------- | ------- |
| Total backend route mappings (path+verb, incl. alias paths)   | 540     |
| Reached by a reachable frontend workflow (USED_AND_CONNECTED) | 56      |
| **Not reached by any frontend consumer (this report)**        | **484** |
| Intentionally backend-only (inbound webhooks)                 | 11      |

> **Important nuance:** "unused" here means _no frontend API consumer was found_. Many of
> these endpoints are legitimately internal (webhooks, portal-session APIs, master-data
> CRUD, SaaS operator APIs) and simply have no UI yet. They are NOT necessarily dead code.

## Classification legend

- **INTENTIONALLY_BACKEND_ONLY** - inbound webhook receivers; must never be called by the SPA.
- **BACKEND_ONLY** - valid API with no frontend consumer found (infrastructure, portal, or missing UI).

## Top unreached modules (by endpoint count)

- LabResult: 48
- LabSample: 30
- Pacs: 20
- Report: 18
- Admission: 13
- LabTestMaster: 12
- LabReport: 12
- SaasCoupon: 12
- Document: 11
- OpdVisit: 11
- Notification: 10
- SaasInvoice: 10
- PatientPortal: 9
- Prescription: 9
- Auth: 9

---

## Full enumeration by controller

### AdmissionController.java (13)

| Method | Path                                         |
| ------ | -------------------------------------------- |
| DELETE | `/api/v1/admissions/{id}/doctors/{doctorId}` |
| GET    | `/api/v1/admissions/{id}/discharge`          |
| GET    | `/api/v1/admissions/{id}/doctors`            |
| GET    | `/api/v1/admissions/{id}`                    |
| GET    | `/api/v1/admissions`                         |
| POST   | `/api/v1/admissions/{id}/bed-assignment`     |
| POST   | `/api/v1/admissions/{id}/bed-release`        |
| POST   | `/api/v1/admissions/{id}/bed-transfer`       |
| POST   | `/api/v1/admissions/{id}/discharge`          |
| POST   | `/api/v1/admissions/{id}/doctors`            |
| POST   | `/api/v1/admissions/{id}/status`             |
| POST   | `/api/v1/admissions`                         |
| PUT    | `/api/v1/admissions/{id}`                    |

### AdmissionTypeController.java (4)

| Method | Path                           |
| ------ | ------------------------------ |
| GET    | `/api/v1/admission-types/{id}` |
| GET    | `/api/v1/admission-types`      |
| POST   | `/api/v1/admission-types`      |
| PUT    | `/api/v1/admission-types/{id}` |

### AppointmentController.java (7)

| Method | Path                                 |
| ------ | ------------------------------------ |
| POST   | `/api/v1/appointments/{id}/cancel`   |
| POST   | `/api/v1/appointments/{id}/check-in` |
| POST   | `/api/v1/appointments/{id}/complete` |
| POST   | `/api/v1/appointments/{id}/confirm`  |
| POST   | `/api/v1/appointments/{id}/no-show`  |
| POST   | `/api/v1/appointments/{id}/status`   |
| PUT    | `/api/v1/appointments/{id}`          |

### AppointmentTypeController.java (4)

| Method | Path                             |
| ------ | -------------------------------- |
| GET    | `/api/v1/appointment-types/{id}` |
| GET    | `/api/v1/appointment-types`      |
| POST   | `/api/v1/appointment-types`      |
| PUT    | `/api/v1/appointment-types/{id}` |

### AuthController.java (9)

| Method | Path                                |
| ------ | ----------------------------------- |
| DELETE | `/api/v1/auth/sessions/{sessionId}` |
| GET    | `/api/v1/auth/sessions`             |
| POST   | `/api/v1/auth/change-password`      |
| POST   | `/api/v1/auth/logout`               |
| POST   | `/api/v1/auth/logout-all`           |
| POST   | `/api/v1/auth/mfa/disable`          |
| POST   | `/api/v1/auth/mfa/enable`           |
| POST   | `/api/v1/auth/mfa/recovery-codes`   |
| POST   | `/api/v1/auth/mfa/setup`            |

### BedController.java (4)

| Method | Path                     |
| ------ | ------------------------ |
| GET    | `/api/v1/beds/{id}`      |
| GET    | `/api/v1/beds/available` |
| POST   | `/api/v1/beds`           |
| PUT    | `/api/v1/beds/{id}`      |

### BloodGroupMasterController.java (4)

| Method | Path                               |
| ------ | ---------------------------------- |
| GET    | `/api/v1/blood-group-masters/{id}` |
| GET    | `/api/v1/blood-group-masters`      |
| POST   | `/api/v1/blood-group-masters`      |
| PUT    | `/api/v1/blood-group-masters/{id}` |

### BranchSettingController.java (2)

| Method | Path                                   |
| ------ | -------------------------------------- |
| GET    | `/api/v1/branches/{branchId}/settings` |
| PUT    | `/api/v1/branches/{branchId}/settings` |

### BreakGlassController.java (3)

| Method | Path                                  |
| ------ | ------------------------------------- |
| DELETE | `/api/v1/security/break-glass/{id}`   |
| GET    | `/api/v1/security/break-glass/active` |
| POST   | `/api/v1/security/break-glass`        |

### ClinicalNoteController.java (7)

| Method | Path                                           |
| ------ | ---------------------------------------------- |
| GET    | `/api/v1/consultations/{consultationId}/notes` |
| GET    | `/api/v1/opd/visits/{visitId}/clinical-notes`  |
| POST   | `/api/v1/clinical-notes/{noteId}/amend`        |
| POST   | `/api/v1/clinical-notes/{noteId}/finalize`     |
| POST   | `/api/v1/consultations/{consultationId}/notes` |
| POST   | `/api/v1/opd/visits/{visitId}/clinical-notes`  |
| PUT    | `/api/v1/clinical-notes/{noteId}`              |

### CompanyController.java (1)

| Method | Path                     |
| ------ | ------------------------ |
| GET    | `/api/v1/companies/{id}` |

### ConsultationController.java (8)

| Method | Path                                              |
| ------ | ------------------------------------------------- |
| GET    | `/api/v1/consultations/{consultationId}`          |
| GET    | `/api/v1/opd/visits/{visitId}/consultation`       |
| GET    | `/api/v1/opd-visits/{visitId}/consultations`      |
| POST   | `/api/v1/consultations/{consultationId}/amend`    |
| POST   | `/api/v1/consultations/{consultationId}/complete` |
| POST   | `/api/v1/opd/visits/{visitId}/consultation`       |
| POST   | `/api/v1/opd-visits/{visitId}/consultations`      |
| PUT    | `/api/v1/consultations/{consultationId}`          |

### DepartmentController.java (6)

| Method | Path                              |
| ------ | --------------------------------- |
| DELETE | `/api/v1/departments/{id}`        |
| GET    | `/api/v1/departments/{id}`        |
| GET    | `/api/v1/departments`             |
| PATCH  | `/api/v1/departments/{id}/status` |
| POST   | `/api/v1/departments`             |
| PUT    | `/api/v1/departments/{id}`        |

### DiagnosisController.java (6)

| Method | Path                                     |
| ------ | ---------------------------------------- |
| DELETE | `/api/v1/diagnoses/{diagnosisId}`        |
| GET    | `/api/v1/opd/visits/{visitId}/diagnoses` |
| GET    | `/api/v1/opd-visits/{visitId}/diagnoses` |
| POST   | `/api/v1/opd/visits/{visitId}/diagnoses` |
| POST   | `/api/v1/opd-visits/{visitId}/diagnoses` |
| PUT    | `/api/v1/diagnoses/{diagnosisId}`        |

### DiagnosisMasterController.java (4)

| Method | Path                             |
| ------ | -------------------------------- |
| GET    | `/api/v1/diagnosis-masters/{id}` |
| GET    | `/api/v1/diagnosis-masters`      |
| POST   | `/api/v1/diagnosis-masters`      |
| PUT    | `/api/v1/diagnosis-masters/{id}` |

### DischargeController.java (1)

| Method | Path                                        |
| ------ | ------------------------------------------- |
| POST   | `/api/v1/discharges/{dischargeId}/finalize` |

### DoctorBlockedSlotController.java (3)

| Method | Path                                                |
| ------ | --------------------------------------------------- |
| DELETE | `/api/v1/doctors/{doctorId}/blocked-slots/{slotId}` |
| GET    | `/api/v1/doctors/{doctorId}/blocked-slots`          |
| POST   | `/api/v1/doctors/{doctorId}/blocked-slots`          |

### DoctorFeeController.java (4)

| Method | Path                                             |
| ------ | ------------------------------------------------ |
| GET    | `/api/v1/doctors/{doctorId}/fees`                |
| PATCH  | `/api/v1/doctors/{doctorId}/fees/{feeId}/status` |
| POST   | `/api/v1/doctors/{doctorId}/fees`                |
| PUT    | `/api/v1/doctors/{doctorId}/fees/{feeId}`        |

### DoctorLeaveController.java (3)

| Method | Path                                          |
| ------ | --------------------------------------------- |
| DELETE | `/api/v1/doctors/{doctorId}/leaves/{leaveId}` |
| GET    | `/api/v1/doctors/{doctorId}/leaves`           |
| POST   | `/api/v1/doctors/{doctorId}/leaves`           |

### DoctorProfileController.java (3)

| Method | Path                          |
| ------ | ----------------------------- |
| PATCH  | `/api/v1/doctors/{id}/status` |
| POST   | `/api/v1/doctors`             |
| PUT    | `/api/v1/doctors/{id}`        |

### DoctorScheduleController.java (3)

| Method | Path                                                |
| ------ | --------------------------------------------------- |
| DELETE | `/api/v1/doctors/{doctorId}/schedules/{scheduleId}` |
| POST   | `/api/v1/doctors/{doctorId}/schedules`              |
| PUT    | `/api/v1/doctors/{doctorId}/schedules/{scheduleId}` |

### DocumentController.java (11)

| Method | Path                                      |
| ------ | ----------------------------------------- |
| GET    | `/api/v1/documents/{documentId}/content`  |
| GET    | `/api/v1/documents/{documentId}/download` |
| GET    | `/api/v1/documents/{documentId}/versions` |
| GET    | `/api/v1/documents/{documentId}`          |
| GET    | `/api/v1/documents/entity`                |
| GET    | `/api/v1/documents/patients/{patientId}`  |
| GET    | `/api/v1/documents`                       |
| POST   | `/api/v1/documents/{documentId}/archive`  |
| POST   | `/api/v1/documents/{documentId}/download` |
| POST   | `/api/v1/documents/{documentId}/versions` |
| POST   | `/api/v1/documents`                       |

### FeatureController.java (4)

| Method | Path                    |
| ------ | ----------------------- |
| GET    | `/api/v1/features/{id}` |
| GET    | `/api/v1/features`      |
| POST   | `/api/v1/features`      |
| PUT    | `/api/v1/features/{id}` |

### GenderMasterController.java (4)

| Method | Path                          |
| ------ | ----------------------------- |
| GET    | `/api/v1/gender-masters/{id}` |
| GET    | `/api/v1/gender-masters`      |
| POST   | `/api/v1/gender-masters`      |
| PUT    | `/api/v1/gender-masters/{id}` |

### HolidayController.java (5)

| Method | Path                    |
| ------ | ----------------------- |
| DELETE | `/api/v1/holidays/{id}` |
| GET    | `/api/v1/holidays/{id}` |
| GET    | `/api/v1/holidays`      |
| POST   | `/api/v1/holidays`      |
| PUT    | `/api/v1/holidays/{id}` |

### HospitalSettingController.java (2)

| Method | Path                                              |
| ------ | ------------------------------------------------- |
| GET    | `/api/v1/organizations/{organizationId}/settings` |
| PUT    | `/api/v1/organizations/{organizationId}/settings` |

### LabOrderController.java (8)

| Method | Path                             |
| ------ | -------------------------------- |
| GET    | `/api/v1/lab/orders/{id}`        |
| GET    | `/api/v1/lab/orders`             |
| POST   | `/api/v1/lab/orders/{id}/cancel` |
| POST   | `/api/v1/lab/orders`             |
| POST   | `/api/v1/lab-orders/{id}/cancel` |
| POST   | `/api/v1/lab-orders`             |
| PUT    | `/api/v1/lab/orders/{id}/status` |
| PUT    | `/api/v1/lab-orders/{id}/status` |

### LabReportController.java (12)

| Method | Path                                                      |
| ------ | --------------------------------------------------------- |
| GET    | `/api/v1/lab/order/{labOrderId}`                          |
| GET    | `/api/v1/lab/orders/{labOrderId}/report`                  |
| GET    | `/api/v1/lab-reports/order/{labOrderId}`                  |
| GET    | `/api/v1/lab-reports/orders/{labOrderId}/report`          |
| POST   | `/api/v1/lab/order/{labOrderId}/generate`                 |
| POST   | `/api/v1/lab/orders/{labOrderId}/report/generate`         |
| POST   | `/api/v1/lab/reports/{reportId}/amend`                    |
| POST   | `/api/v1/lab/reports/{reportId}/finalize`                 |
| POST   | `/api/v1/lab-reports/order/{labOrderId}/generate`         |
| POST   | `/api/v1/lab-reports/orders/{labOrderId}/report/generate` |
| POST   | `/api/v1/lab-reports/reports/{reportId}/amend`            |
| POST   | `/api/v1/lab-reports/reports/{reportId}/finalize`         |

### LabResultController.java (48)

| Method | Path                                                          |
| ------ | ------------------------------------------------------------- |
| GET    | `/{id}/amend/order/{labOrderId}`                              |
| GET    | `/{id}/amend/order-item/{labOrderItemId}`                     |
| GET    | `/{id}/amend/orders/{labOrderId}/results`                     |
| GET    | `/{id}/finalize/order/{labOrderId}`                           |
| GET    | `/{id}/finalize/order-item/{labOrderItemId}`                  |
| GET    | `/{id}/finalize/orders/{labOrderId}/results`                  |
| GET    | `/{id}/verify/order/{labOrderId}`                             |
| GET    | `/{id}/verify/order-item/{labOrderItemId}`                    |
| GET    | `/{id}/verify/orders/{labOrderId}/results`                    |
| GET    | `/api/v1/lab/order/{labOrderId}`                              |
| GET    | `/api/v1/lab/order-item/{labOrderItemId}`                     |
| GET    | `/api/v1/lab/orders/{labOrderId}/results`                     |
| GET    | `/api/v1/lab-results/order/{labOrderId}`                      |
| GET    | `/api/v1/lab-results/order-item/{labOrderItemId}`             |
| GET    | `/api/v1/lab-results/orders/{labOrderId}/results`             |
| GET    | `/results/{id}/amend/order/{labOrderId}`                      |
| GET    | `/results/{id}/amend/order-item/{labOrderItemId}`             |
| GET    | `/results/{id}/amend/orders/{labOrderId}/results`             |
| GET    | `/results/{id}/finalize/order/{labOrderId}`                   |
| GET    | `/results/{id}/finalize/order-item/{labOrderItemId}`          |
| GET    | `/results/{id}/finalize/orders/{labOrderId}/results`          |
| GET    | `/results/{id}/verify/order/{labOrderId}`                     |
| GET    | `/results/{id}/verify/order-item/{labOrderItemId}`            |
| GET    | `/results/{id}/verify/orders/{labOrderId}/results`            |
| POST   | `/{id}/amend/order-item/{labOrderItemId}/enter`               |
| POST   | `/{id}/amend/order-items/{labOrderItemId}/results`            |
| POST   | `/{id}/finalize/order-item/{labOrderItemId}/enter`            |
| POST   | `/{id}/finalize/order-items/{labOrderItemId}/results`         |
| POST   | `/{id}/verify/order-item/{labOrderItemId}/enter`              |
| POST   | `/{id}/verify/order-items/{labOrderItemId}/results`           |
| POST   | `/api/v1/lab/order-item/{labOrderItemId}/enter`               |
| POST   | `/api/v1/lab/order-items/{labOrderItemId}/results`            |
| POST   | `/api/v1/lab-results/order-item/{labOrderItemId}/enter`       |
| POST   | `/api/v1/lab-results/order-items/{labOrderItemId}/results`    |
| POST   | `/results/{id}/amend/order-item/{labOrderItemId}/enter`       |
| POST   | `/results/{id}/amend/order-items/{labOrderItemId}/results`    |
| POST   | `/results/{id}/finalize/order-item/{labOrderItemId}/enter`    |
| POST   | `/results/{id}/finalize/order-items/{labOrderItemId}/results` |
| POST   | `/results/{id}/verify/order-item/{labOrderItemId}/enter`      |
| POST   | `/results/{id}/verify/order-items/{labOrderItemId}/results`   |
| PUT    | `/{id}/amend/results/{resultId}`                              |
| PUT    | `/{id}/finalize/results/{resultId}`                           |
| PUT    | `/{id}/verify/results/{resultId}`                             |
| PUT    | `/api/v1/lab/results/{resultId}`                              |
| PUT    | `/api/v1/lab-results/results/{resultId}`                      |
| PUT    | `/results/{id}/amend/results/{resultId}`                      |
| PUT    | `/results/{id}/finalize/results/{resultId}`                   |
| PUT    | `/results/{id}/verify/results/{resultId}`                     |

### LabSampleController.java (30)

| Method | Path                                                |
| ------ | --------------------------------------------------- |
| GET    | `/{id}/receive/order/{labOrderId}`                  |
| GET    | `/{id}/receive/samples`                             |
| GET    | `/{id}/reject/order/{labOrderId}`                   |
| GET    | `/{id}/reject/samples`                              |
| GET    | `/api/v1/lab/order/{labOrderId}`                    |
| GET    | `/api/v1/lab/samples`                               |
| GET    | `/api/v1/lab-samples/order/{labOrderId}`            |
| GET    | `/api/v1/lab-samples/samples`                       |
| GET    | `/samples/{id}/receive/order/{labOrderId}`          |
| GET    | `/samples/{id}/receive/samples`                     |
| GET    | `/samples/{id}/reject/order/{labOrderId}`           |
| GET    | `/samples/{id}/reject/samples`                      |
| POST   | `/{id}/receive/order/{labOrderId}`                  |
| POST   | `/{id}/receive/orders/{labOrderId}/samples`         |
| POST   | `/{id}/receive/samples/{sampleId}/collect`          |
| POST   | `/{id}/reject/order/{labOrderId}`                   |
| POST   | `/{id}/reject/orders/{labOrderId}/samples`          |
| POST   | `/{id}/reject/samples/{sampleId}/collect`           |
| POST   | `/api/v1/lab/order/{labOrderId}`                    |
| POST   | `/api/v1/lab/orders/{labOrderId}/samples`           |
| POST   | `/api/v1/lab/samples/{sampleId}/collect`            |
| POST   | `/api/v1/lab-samples/order/{labOrderId}`            |
| POST   | `/api/v1/lab-samples/orders/{labOrderId}/samples`   |
| POST   | `/api/v1/lab-samples/samples/{sampleId}/collect`    |
| POST   | `/samples/{id}/receive/order/{labOrderId}`          |
| POST   | `/samples/{id}/receive/orders/{labOrderId}/samples` |
| POST   | `/samples/{id}/receive/samples/{sampleId}/collect`  |
| POST   | `/samples/{id}/reject/order/{labOrderId}`           |
| POST   | `/samples/{id}/reject/orders/{labOrderId}/samples`  |
| POST   | `/samples/{id}/reject/samples/{sampleId}/collect`   |

### LabTestMasterController.java (12)

| Method | Path                                   |
| ------ | -------------------------------------- |
| DELETE | `/api/v1/lab/tests/{id}`               |
| DELETE | `/api/v1/lab-test-masters/{id}`        |
| GET    | `/api/v1/lab/tests/{id}`               |
| GET    | `/api/v1/lab/tests`                    |
| GET    | `/api/v1/lab-test-masters/{id}`        |
| GET    | `/api/v1/lab-test-masters`             |
| PATCH  | `/api/v1/lab/tests/{id}/status`        |
| PATCH  | `/api/v1/lab-test-masters/{id}/status` |
| POST   | `/api/v1/lab/tests`                    |
| POST   | `/api/v1/lab-test-masters`             |
| PUT    | `/api/v1/lab/tests/{id}`               |
| PUT    | `/api/v1/lab-test-masters/{id}`        |

### MeController.java (5)

| Method | Path                                    |
| ------ | --------------------------------------- |
| GET    | `/api/v1/me/branches`                   |
| GET    | `/api/v1/me/features`                   |
| GET    | `/api/v1/me/permissions`                |
| GET    | `/api/v1/me`                            |
| POST   | `/api/v1/me/branches/{branchId}/select` |

### NotificationController.java (10)

| Method | Path                                          |
| ------ | --------------------------------------------- |
| GET    | `/api/v1/notification-logs`                   |
| GET    | `/api/v1/notifications/{id}`                  |
| GET    | `/api/v1/notification-templates`              |
| PATCH  | `/api/v1/notifications/{id}/cancel`           |
| POST   | `/api/v1/notifications/{id}/dispatch`         |
| POST   | `/api/v1/notifications/{id}/read`             |
| POST   | `/api/v1/notifications/read-all`              |
| POST   | `/api/v1/notifications`                       |
| POST   | `/api/v1/notification-templates`              |
| PUT    | `/api/v1/notification-templates/{templateId}` |

### OpdQueueController.java (3)

| Method | Path                                |
| ------ | ----------------------------------- |
| GET    | `/api/v1/opd/queue`                 |
| POST   | `/api/v1/opd/queue/{visitId}/call`  |
| POST   | `/api/v1/opd/queue/{visitId}/start` |

### OpdVisitController.java (11)

| Method | Path                               |
| ------ | ---------------------------------- |
| GET    | `/api/v1/opd/visits/{id}`          |
| GET    | `/api/v1/opd/visits`               |
| GET    | `/api/v1/opd-visits/{id}`          |
| GET    | `/api/v1/opd-visits`               |
| POST   | `/api/v1/opd/visits/{id}/check-in` |
| POST   | `/api/v1/opd/visits/{id}/complete` |
| POST   | `/api/v1/opd/visits`               |
| POST   | `/api/v1/opd-visits/{id}/status`   |
| POST   | `/api/v1/opd-visits`               |
| PUT    | `/api/v1/opd/visits/{id}`          |
| PUT    | `/api/v1/opd-visits/{id}`          |

### PacsController.java (20)

| Method | Path                                                                        |
| ------ | --------------------------------------------------------------------------- |
| GET    | `/api/v1/dicom/health`                                                      |
| GET    | `/api/v1/dicom/series/{seriesId}/instances`                                 |
| GET    | `/api/v1/dicom/studies/{dicomStudyId}/series/{seriesInstanceUid}/instances` |
| GET    | `/api/v1/dicom/studies/{dicomStudyId}/series`                               |
| GET    | `/api/v1/dicom/studies/{dicomStudyId}/viewer`                               |
| GET    | `/api/v1/dicom/studies/{dicomStudyId}`                                      |
| GET    | `/api/v1/dicom/studies`                                                     |
| GET    | `/api/v1/pacs/health`                                                       |
| GET    | `/api/v1/pacs/series/{seriesId}/instances`                                  |
| GET    | `/api/v1/pacs/studies/{dicomStudyId}/series/{seriesInstanceUid}/instances`  |
| GET    | `/api/v1/pacs/studies/{dicomStudyId}/series`                                |
| GET    | `/api/v1/pacs/studies/{dicomStudyId}/viewer`                                |
| GET    | `/api/v1/pacs/studies/{dicomStudyId}`                                       |
| GET    | `/api/v1/pacs/studies`                                                      |
| POST   | `/api/v1/dicom/studies/{dicomStudyId}/instances`                            |
| POST   | `/api/v1/dicom/studies/{dicomStudyId}/sync`                                 |
| POST   | `/api/v1/dicom/studies`                                                     |
| POST   | `/api/v1/pacs/studies/{dicomStudyId}/instances`                             |
| POST   | `/api/v1/pacs/studies/{dicomStudyId}/sync`                                  |
| POST   | `/api/v1/pacs/studies`                                                      |

### PacsWebhookController.java (1)

| Method | Path                    |
| ------ | ----------------------- |
| POST   | `/api/v1/webhooks/pacs` |

### PatientBillController.java (4)

| Method | Path                                   |
| ------ | -------------------------------------- |
| GET    | `/api/v1/patient-bills/{id}`           |
| GET    | `/api/v1/patient-bills`                |
| POST   | `/api/v1/patient-bills/{billId}/issue` |
| POST   | `/api/v1/patient-bills`                |

### PatientChargeController.java (3)

| Method | Path                           |
| ------ | ------------------------------ |
| GET    | `/api/v1/patient-charges/{id}` |
| GET    | `/api/v1/patient-charges`      |
| POST   | `/api/v1/patient-charges`      |

### PatientConsentController.java (3)

| Method | Path                                                       |
| ------ | ---------------------------------------------------------- |
| GET    | `/api/v1/patients/{patientId}/consents`                    |
| POST   | `/api/v1/patients/{patientId}/consents/{consentId}/revoke` |
| POST   | `/api/v1/patients/{patientId}/consents`                    |

### PatientContactController.java (4)

| Method | Path                                                |
| ------ | --------------------------------------------------- |
| DELETE | `/api/v1/patients/{patientId}/contacts/{contactId}` |
| GET    | `/api/v1/patients/{patientId}/contacts`             |
| POST   | `/api/v1/patients/{patientId}/contacts`             |
| PUT    | `/api/v1/patients/{patientId}/contacts/{contactId}` |

### PatientController.java (2)

| Method | Path                                   |
| ------ | -------------------------------------- |
| PATCH  | `/api/v1/patients/{patientId}/archive` |
| PUT    | `/api/v1/patients/{patientId}`         |

### PatientIdentifierController.java (3)

| Method | Path                                                      |
| ------ | --------------------------------------------------------- |
| DELETE | `/api/v1/patients/{patientId}/identifiers/{identifierId}` |
| GET    | `/api/v1/patients/{patientId}/identifiers`                |
| POST   | `/api/v1/patients/{patientId}/identifiers`                |

### PatientPaymentController.java (5)

| Method | Path                                                |
| ------ | --------------------------------------------------- |
| GET    | `/api/v1/patient-payments/{paymentId}/transactions` |
| GET    | `/api/v1/patient-payments/{paymentId}`              |
| GET    | `/api/v1/patient-payments`                          |
| POST   | `/api/v1/patient-bills/{billId}/payments`           |
| POST   | `/api/v1/patient-payments/{paymentId}/transactions` |

### PatientPaymentWebhookController.java (1)

| Method | Path                                |
| ------ | ----------------------------------- |
| POST   | `/api/v1/webhooks/payments/patient` |

### PatientPortalController.java (9)

| Method | Path                           |
| ------ | ------------------------------ |
| GET    | `/api/v1/portal/appointments`  |
| GET    | `/api/v1/portal/bills`         |
| GET    | `/api/v1/portal/documents`     |
| GET    | `/api/v1/portal/lab-orders`    |
| GET    | `/api/v1/portal/me`            |
| GET    | `/api/v1/portal/prescriptions` |
| GET    | `/api/v1/portal/visits`        |
| POST   | `/api/v1/portal/auth/login`    |
| POST   | `/api/v1/portal/auth/logout`   |

### PatientReceiptController.java (3)

| Method | Path                                       |
| ------ | ------------------------------------------ |
| GET    | `/api/v1/patient-receipts/{receiptId}/pdf` |
| GET    | `/api/v1/patient-receipts/{receiptId}`     |
| GET    | `/api/v1/patient-receipts`                 |

### PatientRefundController.java (5)

| Method | Path                                         |
| ------ | -------------------------------------------- |
| GET    | `/api/v1/patient-refunds/{refundId}`         |
| GET    | `/api/v1/patient-refunds`                    |
| POST   | `/api/v1/patient-refunds/{refundId}/approve` |
| POST   | `/api/v1/patient-refunds/{refundId}/process` |
| POST   | `/api/v1/patient-refunds`                    |

### PatientVitalController.java (2)

| Method | Path                                  |
| ------ | ------------------------------------- |
| GET    | `/api/v1/patients/{patientId}/vitals` |
| POST   | `/api/v1/patients/{patientId}/vitals` |

### PaymentMethodController.java (5)

| Method | Path                           |
| ------ | ------------------------------ |
| DELETE | `/api/v1/payment-methods/{id}` |
| GET    | `/api/v1/payment-methods/{id}` |
| GET    | `/api/v1/payment-methods`      |
| POST   | `/api/v1/payment-methods`      |
| PUT    | `/api/v1/payment-methods/{id}` |

### PermissionController.java (2)

| Method | Path                                 |
| ------ | ------------------------------------ |
| GET    | `/api/v1/permissions/{permissionId}` |
| GET    | `/api/v1/permissions`                |

### PlanFeatureController.java (2)

| Method | Path                              |
| ------ | --------------------------------- |
| GET    | `/api/v1/plans/{planId}/features` |
| PUT    | `/api/v1/plans/{planId}/features` |

### PortalResourceController.java (7)

| Method | Path                               |
| ------ | ---------------------------------- |
| GET    | `/api/v1/portal/dicom`             |
| GET    | `/api/v1/portal/discharges`        |
| GET    | `/api/v1/portal/lab-reports`       |
| GET    | `/api/v1/portal/notifications`     |
| GET    | `/api/v1/portal/payments`          |
| GET    | `/api/v1/portal/radiology-reports` |
| GET    | `/api/v1/portal/receipts`          |

### PrescriptionController.java (9)

| Method | Path                                         |
| ------ | -------------------------------------------- |
| GET    | `/api/v1/opd/visits/{visitId}/prescriptions` |
| GET    | `/api/v1/opd-visits/{visitId}/prescriptions` |
| GET    | `/api/v1/prescriptions/{prescriptionId}`     |
| POST   | `/api/v1/opd/visits/{visitId}/prescriptions` |
| POST   | `/api/v1/opd-visits/{visitId}/prescriptions` |
| POST   | `/api/v1/prescriptions/{id}/activate`        |
| POST   | `/api/v1/prescriptions/{id}/cancel`          |
| POST   | `/api/v1/prescriptions/{id}/complete`        |
| PUT    | `/api/v1/prescriptions/{prescriptionId}`     |

### RadiologyModalityController.java (5)

| Method | Path                                |
| ------ | ----------------------------------- |
| DELETE | `/api/v1/radiology/modalities/{id}` |
| GET    | `/api/v1/radiology/modalities/{id}` |
| GET    | `/api/v1/radiology/modalities`      |
| POST   | `/api/v1/radiology/modalities`      |
| PUT    | `/api/v1/radiology/modalities/{id}` |

### RadiologyOrderController.java (4)

| Method | Path                                          |
| ------ | --------------------------------------------- |
| GET    | `/api/v1/radiology/orders/{id}`               |
| GET    | `/api/v1/radiology/orders`                    |
| POST   | `/api/v1/radiology/orders/{orderId}/schedule` |
| POST   | `/api/v1/radiology/orders`                    |

### RadiologyProcedureCategoryController.java (5)

| Method | Path                                          |
| ------ | --------------------------------------------- |
| DELETE | `/api/v1/radiology/procedure-categories/{id}` |
| GET    | `/api/v1/radiology/procedure-categories/{id}` |
| GET    | `/api/v1/radiology/procedure-categories`      |
| POST   | `/api/v1/radiology/procedure-categories`      |
| PUT    | `/api/v1/radiology/procedure-categories/{id}` |

### RadiologyProcedureController.java (5)

| Method | Path                                |
| ------ | ----------------------------------- |
| DELETE | `/api/v1/radiology/procedures/{id}` |
| GET    | `/api/v1/radiology/procedures/{id}` |
| GET    | `/api/v1/radiology/procedures`      |
| POST   | `/api/v1/radiology/procedures`      |
| PUT    | `/api/v1/radiology/procedures/{id}` |

### RadiologyReportController.java (3)

| Method | Path                                            |
| ------ | ----------------------------------------------- |
| POST   | `/api/v1/radiology/reports/{reportId}/amend`    |
| POST   | `/api/v1/radiology/reports/{reportId}/finalize` |
| PUT    | `/api/v1/radiology/reports/{reportId}`          |

### RadiologyStudyController.java (6)

| Method | Path                                           |
| ------ | ---------------------------------------------- |
| GET    | `/api/v1/radiology/studies/{studyId}/report`   |
| GET    | `/api/v1/radiology/studies/{studyId}`          |
| GET    | `/api/v1/radiology/studies`                    |
| POST   | `/api/v1/radiology/studies/{studyId}/complete` |
| POST   | `/api/v1/radiology/studies/{studyId}/report`   |
| POST   | `/api/v1/radiology/studies/{studyId}/start`    |

### RefundMethodController.java (5)

| Method | Path                          |
| ------ | ----------------------------- |
| DELETE | `/api/v1/refund-methods/{id}` |
| GET    | `/api/v1/refund-methods/{id}` |
| GET    | `/api/v1/refund-methods`      |
| POST   | `/api/v1/refund-methods`      |
| PUT    | `/api/v1/refund-methods/{id}` |

### ReportController.java (18)

| Method | Path                                          |
| ------ | --------------------------------------------- |
| GET    | `/api/v1/reports/{code}`                      |
| GET    | `/api/v1/reports/appointments`                |
| GET    | `/api/v1/reports/exports/{exportId}/content`  |
| GET    | `/api/v1/reports/exports/{exportId}`          |
| GET    | `/api/v1/reports/exports`                     |
| GET    | `/api/v1/reports/ipd`                         |
| GET    | `/api/v1/reports/laboratory`                  |
| GET    | `/api/v1/reports/occupancy`                   |
| GET    | `/api/v1/reports/opd`                         |
| GET    | `/api/v1/reports/outstanding`                 |
| GET    | `/api/v1/reports/patient-billing`             |
| GET    | `/api/v1/reports/patients`                    |
| GET    | `/api/v1/reports/payments`                    |
| GET    | `/api/v1/reports/radiology`                   |
| GET    | `/api/v1/reports/refunds`                     |
| GET    | `/api/v1/reports`                             |
| POST   | `/api/v1/reports/{code}/exports`              |
| POST   | `/api/v1/reports/exports/{exportId}/download` |

### RoleController.java (7)

| Method | Path                                 |
| ------ | ------------------------------------ |
| DELETE | `/api/v1/roles/{roleId}`             |
| GET    | `/api/v1/roles/{roleId}/permissions` |
| GET    | `/api/v1/roles/{roleId}`             |
| GET    | `/api/v1/roles`                      |
| POST   | `/api/v1/roles`                      |
| PUT    | `/api/v1/roles/{roleId}/permissions` |
| PUT    | `/api/v1/roles/{roleId}`             |

### RoomController.java (4)

| Method | Path                 |
| ------ | -------------------- |
| GET    | `/api/v1/rooms/{id}` |
| GET    | `/api/v1/rooms`      |
| POST   | `/api/v1/rooms`      |
| PUT    | `/api/v1/rooms/{id}` |

### SaasCouponController.java (12)

| Method | Path                               |
| ------ | ---------------------------------- |
| GET    | `/api/v1/saas/coupons/{id}/usages` |
| GET    | `/api/v1/saas/coupons/{id}`        |
| GET    | `/api/v1/saas/coupons`             |
| GET    | `/api/v1/saas-coupons/{id}/usages` |
| GET    | `/api/v1/saas-coupons/{id}`        |
| GET    | `/api/v1/saas-coupons`             |
| PATCH  | `/api/v1/saas/coupons/{id}/status` |
| PATCH  | `/api/v1/saas-coupons/{id}/status` |
| POST   | `/api/v1/saas/coupons`             |
| POST   | `/api/v1/saas-coupons`             |
| PUT    | `/api/v1/saas/coupons/{id}`        |
| PUT    | `/api/v1/saas-coupons/{id}`        |

### SaasInvoiceController.java (10)

| Method | Path                                |
| ------ | ----------------------------------- |
| GET    | `/api/v1/saas/invoices/{id}`        |
| GET    | `/api/v1/saas/invoices`             |
| GET    | `/api/v1/saas-invoices/{id}`        |
| GET    | `/api/v1/saas-invoices`             |
| POST   | `/api/v1/saas/invoices/{id}/cancel` |
| POST   | `/api/v1/saas/invoices/{id}/issue`  |
| POST   | `/api/v1/saas/invoices`             |
| POST   | `/api/v1/saas-invoices/{id}/cancel` |
| POST   | `/api/v1/saas-invoices/{id}/issue`  |
| POST   | `/api/v1/saas-invoices`             |

### SaasPaymentController.java (8)

| Method | Path                                         |
| ------ | -------------------------------------------- |
| GET    | `/api/v1/saas/invoices/{invoiceId}/payments` |
| GET    | `/api/v1/saas/payments/{paymentId}`          |
| GET    | `/api/v1/saas/payments`                      |
| GET    | `/api/v1/saas-invoices/{invoiceId}/payments` |
| GET    | `/api/v1/saas-payments/{paymentId}`          |
| GET    | `/api/v1/saas-payments`                      |
| POST   | `/api/v1/saas/invoices/{invoiceId}/payments` |
| POST   | `/api/v1/saas-invoices/{invoiceId}/payments` |

### SaasPaymentWebhookController.java (1)

| Method | Path                             |
| ------ | -------------------------------- |
| POST   | `/api/v1/webhooks/payments/saas` |

### SaasReceiptController.java (3)

| Method | Path                                         |
| ------ | -------------------------------------------- |
| GET    | `/api/v1/saas-invoices/{invoiceId}/receipts` |
| GET    | `/api/v1/saas-receipts/{id}`                 |
| GET    | `/api/v1/saas-receipts`                      |

### SaasRefundController.java (4)

| Method | Path                                      |
| ------ | ----------------------------------------- |
| GET    | `/api/v1/saas/refunds`                    |
| POST   | `/api/v1/saas/refunds/{refundId}/approve` |
| POST   | `/api/v1/saas/refunds/{refundId}/process` |
| POST   | `/api/v1/saas/refunds`                    |

### SaasReportController.java (6)

| Method | Path                                 |
| ------ | ------------------------------------ |
| GET    | `/api/v1/saas/reports/coupons`       |
| GET    | `/api/v1/saas/reports/invoices`      |
| GET    | `/api/v1/saas/reports/outstanding`   |
| GET    | `/api/v1/saas/reports/payments`      |
| GET    | `/api/v1/saas/reports/refunds`       |
| GET    | `/api/v1/saas/reports/subscriptions` |

### SampleTypeController.java (5)

| Method | Path                        |
| ------ | --------------------------- |
| DELETE | `/api/v1/sample-types/{id}` |
| GET    | `/api/v1/sample-types/{id}` |
| GET    | `/api/v1/sample-types`      |
| POST   | `/api/v1/sample-types`      |
| PUT    | `/api/v1/sample-types/{id}` |

### ServiceMasterController.java (4)

| Method | Path                           |
| ------ | ------------------------------ |
| GET    | `/api/v1/service-masters/{id}` |
| GET    | `/api/v1/service-masters`      |
| POST   | `/api/v1/service-masters`      |
| PUT    | `/api/v1/service-masters/{id}` |

### SubscriptionController.java (2)

| Method | Path                                |
| ------ | ----------------------------------- |
| POST   | `/api/v1/subscriptions/{id}/pause`  |
| POST   | `/api/v1/subscriptions/{id}/resume` |

### UserController.java (3)

| Method | Path                                                |
| ------ | --------------------------------------------------- |
| DELETE | `/api/v1/users/{userId}/departments/{departmentId}` |
| POST   | `/api/v1/users/{userId}/departments/{departmentId}` |
| POST   | `/api/v1/users/{userId}/unlock`                     |

### UserRoleController.java (2)

| Method | Path                                    |
| ------ | --------------------------------------- |
| DELETE | `/api/v1/users/{userId}/roles/{roleId}` |
| POST   | `/api/v1/users/{userId}/roles`          |

### VisitTypeController.java (4)

| Method | Path                       |
| ------ | -------------------------- |
| GET    | `/api/v1/visit-types/{id}` |
| GET    | `/api/v1/visit-types`      |
| POST   | `/api/v1/visit-types`      |
| PUT    | `/api/v1/visit-types/{id}` |

### WardController.java (4)

| Method | Path                 |
| ------ | -------------------- |
| GET    | `/api/v1/wards/{id}` |
| GET    | `/api/v1/wards`      |
| POST   | `/api/v1/wards`      |
| PUT    | `/api/v1/wards/{id}` |

---

## Priority recommendations

**P2 - likely missing UI for existing features (reachable user need):**

- Patient billing UI exists but calls wrong paths (see Report 4); the real
  `PatientBillController` / `PatientPaymentController` / `PatientRefundController`
  endpoints are unreached. **Wire the frontend to these.**
- Radiology UI calls non-existent `/radiology-orders`; real endpoints live under
  `RadiologyOrderController` / `RadiologyStudyController` / `RadiologyReportController`. **Rewire.**
- OPD queue UI calls `/opd-queue`; real `OpdQueueController` endpoints are unreached. **Rewire.**
- Laboratory workflow/lab-report UI calls `/lab-orders/*`; real endpoints are under
  `LabOrderController` / `LabSampleController` / `LabResultController` / `LabReportController`. **Rewire.**
- Clinical notes/diagnosis: real `ClinicalNoteController` / `DiagnosisController` unreached. **Rewire.**

**P3 - infrastructure / no UI expected (accept or document):**

- `*WebhookController` (11) - by design.
- `PatientPortalController` / `PortalResourceController` - patient portal UI is placeholder (Report 4).
- Master-data controllers (Gender/BloodGroup/VisitType/AppointmentType/SampleType/...) - reference data;
  frontends often hard-code these; acceptable but consider surfacing in admin UI.
- SaaS operator APIs (`SaasInvoice`/`SaasCoupon`/`SaasPayment`/`SaasRefund`/`SaasReceipt`/`SaasReport`)
  - operator console not built; expected if SaaS ops are manual for now.
