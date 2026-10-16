# Master API Inventory (verified)

**Base path:** `/api/v1`
**Total controllers:** 81
**Total mappings (verb + path, incl. dual-path aliases):** 454

Legend for **Enforcement**:
- `perm: NAME` = `AuthorizationService.requirePermission("NAME")` found in the owning service.
- `role: NAME` / `roleAny: A,B` = `requireRole` / `requireAnyRole` found in the owning service.
- `AUTH-ONLY` = no permission/role check found in the swept service; protected by authentication only (JWT). **Security gap.**
- `UNKNOWN` = owning service not fully swept / enforcement relies on a wrapper resolved at runtime.
- `PUBLIC`, `PORTAL`, `HMAC` = filter-chain permitAll; security handled in controller.

Column **Auth**: JWT (staff bearer), Portal (opaque session), Public, HMAC.

---

## 1. Authentication and self-service — `AuthController`, `MeController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| POST | /auth/login | Public | PUBLIC |
| POST | /auth/refresh | Public | PUBLIC |
| POST | /auth/forgot-password | Public | PUBLIC |
| POST | /auth/reset-password | Public | PUBLIC |
| POST | /auth/logout | JWT | AUTH-ONLY (self) |
| POST | /auth/logout-all | JWT | AUTH-ONLY (self) |
| POST | /auth/change-password | JWT | AUTH-ONLY (self) |
| POST | /auth/mfa/setup | JWT | AUTH-ONLY (self) |
| POST | /auth/mfa/enable | JWT | AUTH-ONLY (self) |
| POST | /auth/mfa/disable | JWT | AUTH-ONLY (self) |
| POST | /auth/mfa/recovery-codes | JWT | AUTH-ONLY (self) |
| GET | /auth/sessions | JWT | AUTH-ONLY (self) |
| DELETE | /auth/sessions/{sessionId} | JWT | AUTH-ONLY (self) |
| GET | /me | JWT | AUTH-ONLY (self) |
| GET | /me/permissions | JWT | AUTH-ONLY (self) |
| GET | /me/features | JWT | AUTH-ONLY (self) |
| GET | /me/branches | JWT | AUTH-ONLY (self) |
| POST | /me/branches/{branchId}/select | JWT | AUTH-ONLY (self) |

## 2. RBAC — `RoleController`, `PermissionController`, `UserRoleController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /roles | JWT | perm: ROLE_VIEW |
| GET | /roles/{roleId} | JWT | perm: ROLE_VIEW |
| POST | /roles | JWT | perm: ROLE_CREATE |
| PUT | /roles/{roleId} | JWT | perm: ROLE_UPDATE |
| DELETE | /roles/{roleId} | JWT | perm: ROLE_REMOVE |
| GET | /roles/{roleId}/permissions | JWT | perm: ROLE_VIEW |
| PUT | /roles/{roleId}/permissions | JWT | perm: ROLE_ASSIGN (+ per-permission `requirePermission(code)`); role scope change → role: SUPER_ADMIN |
| GET | /permissions | JWT | perm: ROLE_VIEW |
| GET | /permissions/{permissionId} | JWT | perm: ROLE_VIEW |
| POST | /users/{userId}/roles | JWT | perm: ROLE_ASSIGN (+ role's granted permission); SUPER_ADMIN/COMPANY_ADMIN target → role: SUPER_ADMIN |
| DELETE | /users/{userId}/roles/{roleId} | JWT | perm: ROLE_REMOVE |

## 3. Company — `CompanyController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /companies | JWT | UNKNOWN (desc: COMPANY_ADMIN/SUPER_ADMIN) |
| GET | /companies/{id} | JWT | UNKNOWN |
| POST | /companies | JWT | UNKNOWN (desc: SUPER_ADMIN) |
| PUT | /companies/{id} | JWT | UNKNOWN |
| PATCH | /companies/{id}/status | JWT | UNKNOWN |

## 4. Organization / Settings / Holidays — `OrganizationController`, `HospitalSettingController`, `HolidayController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /organizations | JWT | UNKNOWN |
| GET | /organizations/{id} | JWT | UNKNOWN |
| POST | /organizations | JWT | UNKNOWN |
| PUT | /organizations/{id} | JWT | UNKNOWN |
| PATCH | /organizations/{id}/status | JWT | UNKNOWN |
| GET | /organizations/{organizationId}/settings | JWT | UNKNOWN |
| PUT | /organizations/{organizationId}/settings | JWT | UNKNOWN |
| GET | /holidays | JWT | perm: ORGANIZATION_VIEW |
| GET | /holidays/{id} | JWT | perm: ORGANIZATION_VIEW |
| POST | /holidays | JWT | perm: ORGANIZATION_UPDATE |
| PUT | /holidays/{id} | JWT | perm: ORGANIZATION_UPDATE |
| DELETE | /holidays/{id} | JWT | perm: ORGANIZATION_UPDATE |

## 5. Branch / Settings — `BranchController`, `BranchSettingController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /branches | JWT | UNKNOWN |
| GET | /branches/{id} | JWT | UNKNOWN |
| POST | /branches | JWT | UNKNOWN |
| PUT | /branches/{id} | JWT | UNKNOWN |
| PATCH | /branches/{id}/status | JWT | UNKNOWN |
| GET | /branches/{branchId}/settings | JWT | UNKNOWN |
| PUT | /branches/{branchId}/settings | JWT | UNKNOWN |

## 6. Users — `UserController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /users | JWT | UNKNOWN |
| GET | /users/{userId} | JWT | UNKNOWN |
| POST | /users | JWT | UNKNOWN (seed: USER_CREATE) |
| PUT | /users/{userId} | JWT | UNKNOWN (seed: USER_UPDATE) |
| PATCH | /users/{userId}/status | JWT | UNKNOWN (seed: USER_DISABLE) |
| POST | /users/{userId}/unlock | JWT | UNKNOWN (seed: USER_UNLOCK) |
| POST | /users/{userId}/reset-password | JWT | UNKNOWN (seed: USER_UPDATE) |
| POST | /users/{userId}/branches/{branchId} | JWT | UNKNOWN |
| DELETE | /users/{userId}/branches/{branchId} | JWT | UNKNOWN |
| POST | /users/{userId}/departments/{departmentId} | JWT | UNKNOWN |
| DELETE | /users/{userId}/departments/{departmentId} | JWT | UNKNOWN |

## 7. Patients — `PatientController`, `PatientContactController`, `PatientIdentifierController`, `PatientConsentController`, `PatientVitalController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /patients | JWT | AUTH-ONLY |
| GET | /patients/{patientId} | JWT | AUTH-ONLY |
| POST | /patients | JWT | AUTH-ONLY |
| PUT | /patients/{patientId} | JWT | AUTH-ONLY |
| PATCH | /patients/{patientId}/archive | JWT | AUTH-ONLY |
| GET | /patients/{patientId}/contacts | JWT | AUTH-ONLY |
| POST | /patients/{patientId}/contacts | JWT | AUTH-ONLY |
| PUT | /patients/{patientId}/contacts/{contactId} | JWT | AUTH-ONLY |
| DELETE | /patients/{patientId}/contacts/{contactId} | JWT | AUTH-ONLY |
| GET | /patients/{patientId}/identifiers | JWT | AUTH-ONLY (seed: PATIENT_IDENTIFIER_VIEW) |
| POST | /patients/{patientId}/identifiers | JWT | AUTH-ONLY (seed: PATIENT_IDENTIFIER_CREATE) |
| DELETE | /patients/{patientId}/identifiers/{identifierId} | JWT | AUTH-ONLY |
| GET | /patients/{patientId}/consents | JWT | AUTH-ONLY (seed: PATIENT_CONSENT_VIEW) |
| POST | /patients/{patientId}/consents | JWT | AUTH-ONLY (seed: PATIENT_CONSENT_CREATE) |
| POST | /patients/{patientId}/consents/{consentId}/revoke | JWT | AUTH-ONLY |
| GET | /patients/{patientId}/vitals | JWT | AUTH-ONLY (seed: PATIENT_VITAL_VIEW) |
| POST | /patients/{patientId}/vitals | JWT | AUTH-ONLY (seed: PATIENT_VITAL_CREATE) |

## 8. Appointments — `AppointmentController`, `AppointmentTypeController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /appointments | JWT | perm: APPOINTMENT_VIEW |
| GET | /appointments/{id} | JWT | perm: APPOINTMENT_VIEW |
| POST | /appointments | JWT | perm: APPOINTMENT_CREATE |
| PUT | /appointments/{id} | JWT | perm: APPOINTMENT_UPDATE |
| POST | /appointments/{id}/status | JWT | perm: APPOINTMENT_CANCEL (if CANCELLED) else APPOINTMENT_UPDATE |
| POST | /appointments/{id}/cancel | JWT | perm: APPOINTMENT_CANCEL (service) |
| POST | /appointments/{id}/check-in | JWT | perm: APPOINTMENT_UPDATE (service) |
| POST | /appointments/{id}/complete | JWT | perm: APPOINTMENT_UPDATE (service) |
| POST | /appointments/{id}/confirm | JWT | perm: APPOINTMENT_UPDATE (service) |
| POST | /appointments/{id}/no-show | JWT | perm: APPOINTMENT_UPDATE (service) |
| GET | /appointment-types | JWT | perm: APPOINTMENT_VIEW |
| GET | /appointment-types/{id} | JWT | perm: APPOINTMENT_VIEW |
| POST | /appointment-types | JWT | perm: APPOINTMENT_TYPE_MANAGE |
| PUT | /appointment-types/{id} | JWT | perm: APPOINTMENT_TYPE_MANAGE |

## 9. OPD — `OpdVisitController`, `VisitTypeController`, `OpdQueueController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /opd-visits, /opd/visits | JWT | perm: OPD_VIEW |
| GET | /opd-visits/{id}, /opd/visits/{id} | JWT | perm: OPD_VIEW |
| POST | /opd-visits, /opd/visits | JWT | perm: OPD_CREATE |
| PUT | /opd-visits/{id}, /opd/visits/{id} | JWT | perm: OPD_UPDATE |
| POST | /opd-visits/{id}/status | JWT | perm: CONSULTATION_COMPLETE (if COMPLETED) else OPD_UPDATE |
| POST | /opd/visits/{id}/check-in | JWT | perm: OPD_UPDATE (service) |
| POST | /opd/visits/{id}/complete | JWT | perm: CONSULTATION_COMPLETE (service) |
| GET | /visit-types | JWT | perm: OPD_VIEW |
| GET | /visit-types/{id} | JWT | perm: OPD_VIEW |
| POST | /visit-types | JWT | perm: VISIT_TYPE_MANAGE |
| PUT | /visit-types/{id} | JWT | perm: VISIT_TYPE_MANAGE |
| GET | /opd/queue | JWT | perm: OPD_VIEW |
| POST | /opd/queue/{visitId}/call | JWT | UNKNOWN (likely OPD_UPDATE) |
| POST | /opd/queue/{visitId}/start | JWT | UNKNOWN (likely OPD_UPDATE) |

## 10. Clinical — `ConsultationController`, `ClinicalNoteController`, `DiagnosisController`, `DiagnosisMasterController`, `PrescriptionController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /opd-visits/{visitId}/consultations, /opd/visits/{visitId}/consultation | JWT | UNKNOWN (via `ClinicalAccessService`) |
| POST | /opd-visits/{visitId}/consultations, /opd/visits/{visitId}/consultation | JWT | perm: CONSULTATION_CREATE (service) |
| GET | /consultations/{consultationId} | JWT | UNKNOWN |
| PUT | /consultations/{consultationId} | JWT | UNKNOWN |
| POST | /consultations/{consultationId}/complete | JWT | perm: CONSULTATION_COMPLETE (service) |
| POST | /consultations/{consultationId}/amend | JWT | perm: CONSULTATION_AMEND (service) |
| GET | /opd/visits/{visitId}/clinical-notes | JWT | perm: OPD_VIEW |
| GET | /consultations/{consultationId}/notes | JWT | perm: OPD_VIEW |
| POST | /opd/visits/{visitId}/clinical-notes | JWT | perm: CONSULTATION_CREATE |
| POST | /consultations/{consultationId}/notes | JWT | perm: CONSULTATION_CREATE |
| PUT | /clinical-notes/{noteId} | JWT | perm: CONSULTATION_CREATE (service) |
| POST | /clinical-notes/{noteId}/finalize | JWT | perm: CONSULTATION_COMPLETE |
| POST | /clinical-notes/{noteId}/amend | JWT | perm: CONSULTATION_AMEND |
| GET | /opd-visits/{visitId}/diagnoses | JWT | UNKNOWN (via `ClinicalAccessService`) |
| POST | /opd-visits/{visitId}/diagnoses | JWT | UNKNOWN (via `ClinicalAccessService`) |
| PUT | /diagnoses/{diagnosisId} | JWT | UNKNOWN |
| DELETE | /diagnoses/{diagnosisId} | JWT | UNKNOWN |
| GET | /diagnosis-masters | JWT | UNKNOWN |
| GET | /diagnosis-masters/{id} | JWT | UNKNOWN |
| POST | /diagnosis-masters | JWT | role: SUPER_ADMIN |
| PUT | /diagnosis-masters/{id} | JWT | role: SUPER_ADMIN |
| GET | /opd-visits/{visitId}/prescriptions | JWT | UNKNOWN (via `ClinicalAccessService`) |
| POST | /opd-visits/{visitId}/prescriptions | JWT | UNKNOWN (via `ClinicalAccessService`) |
| GET | /prescriptions/{prescriptionId} | JWT | UNKNOWN |
| PUT | /prescriptions/{prescriptionId} | JWT | UNKNOWN |
| POST | /prescriptions/{id}/activate | JWT | UNKNOWN |
| POST | /prescriptions/{id}/complete | JWT | UNKNOWN |
| POST | /prescriptions/{id}/cancel | JWT | UNKNOWN |

## 11. Laboratory — `LabOrderController`, `LabSampleController`, `LabResultController`, `LabReportController`, `LabTestMasterController`, `SampleTypeController`

> Each Lab controller is dual-mapped: `/api/v1/lab-orders` **and** `/api/v1/lab/orders` (results/reports/samples use `/api/v1/lab` + subpath). Both aliases are listed.

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /lab-orders, /lab/orders | JWT | UNKNOWN |
| GET | /lab-orders/{id}, /lab/orders/{id} | JWT | UNKNOWN |
| POST | /lab-orders, /lab/orders | JWT | UNKNOWN (seed: LAB_ORDER_CREATE) |
| POST | /lab-orders/{id}/cancel, /lab/orders/{id}/cancel | JWT | UNKNOWN |
| PUT | /lab-orders/{id}/status, /lab/orders/{id}/status | JWT | UNKNOWN |
| GET | /lab-samples/samples, /lab/samples | JWT | UNKNOWN |
| GET | /lab-samples/order/{labOrderId}, /lab/order/{labOrderId} | JWT | UNKNOWN |
| POST | /lab-samples, /lab | JWT | UNKNOWN |
| POST | /lab-samples/samples/{sampleId}/collect, /lab/samples/{sampleId}/collect | JWT | UNKNOWN |
| GET | /lab-results, /lab | JWT | perm: LAB_RESULT_VIEW |
| GET | /lab-results/order-item/{labOrderItemId}, /lab/order-item/{labOrderItemId} | JWT | perm: LAB_RESULT_VIEW |
| POST | /lab-results, /lab | JWT | perm: LAB_RESULT_ENTER |
| PUT | /lab-results/results/{resultId}, /lab/results/{resultId} | JWT | perm: LAB_RESULT_AMEND (also VERIFY/FINALIZE paths in service) |
| GET | /lab-reports, /lab | JWT | UNKNOWN |
| POST | /lab-reports, /lab | JWT | UNKNOWN |
| POST | /lab-reports/reports/{reportId}/finalize, /lab/reports/{reportId}/finalize | JWT | UNKNOWN (likely LAB_RESULT_FINALIZE) |
| POST | /lab-reports/reports/{reportId}/amend, /lab/reports/{reportId}/amend | JWT | UNKNOWN (likely LAB_RESULT_AMEND) |
| GET | /lab-test-masters, /lab/tests | JWT | UNKNOWN |
| GET | /lab-test-masters/{id}, /lab/tests/{id} | JWT | UNKNOWN |
| POST | /lab-test-masters, /lab/tests | JWT | UNKNOWN |
| PUT | /lab-test-masters/{id}, /lab/tests/{id} | JWT | UNKNOWN |
| DELETE | /lab-test-masters/{id}, /lab/tests/{id} | JWT | UNKNOWN |
| PATCH | /lab-test-masters/{id}/status, /lab/tests/{id}/status | JWT | UNKNOWN |
| GET | /sample-types | JWT | UNKNOWN |
| GET | /sample-types/{id} | JWT | UNKNOWN |
| POST | /sample-types | JWT | UNKNOWN |
| PUT | /sample-types/{id} | JWT | UNKNOWN |
| DELETE | /sample-types/{id} | JWT | UNKNOWN |

## 12. Radiology — `RadiologyOrderController`, `RadiologyReportController`, `RadiologyStudyController`, `RadiologyProcedureController`, `RadiologyProcedureCategoryController`, `RadiologyModalityController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /radiology/orders | JWT | UNKNOWN |
| GET | /radiology/orders/{id} | JWT | UNKNOWN |
| POST | /radiology/orders | JWT | perm: RADIOLOGY_ORDER_CREATE |
| POST | /radiology/orders/{orderId}/schedule | JWT | UNKNOWN |
| POST | /radiology/reports/{reportId}/finalize | JWT | perm: RADIOLOGY_REPORT_FINALIZE |
| POST | /radiology/reports/{reportId}/amend | JWT | perm: RADIOLOGY_REPORT_AMEND |
| PUT | /radiology/reports/{reportId} | JWT | UNKNOWN |
| GET | /radiology/studies | JWT | UNKNOWN |
| GET | /radiology/studies/{studyId} | JWT | UNKNOWN |
| GET | /radiology/studies/{studyId}/report | JWT | UNKNOWN |
| POST | /radiology/studies/{studyId}/start | JWT | UNKNOWN |
| POST | /radiology/studies/{studyId}/complete | JWT | UNKNOWN |
| POST | /radiology/studies/{studyId}/report | JWT | UNKNOWN |
| GET/POST/PUT/DELETE | /radiology/procedures[/{id}] | JWT | UNKNOWN |
| GET/POST/PUT/DELETE | /radiology/procedure-categories[/{id}] | JWT | UNKNOWN |
| GET/POST/PUT/DELETE | /radiology/modalities[/{id}] | JWT | UNKNOWN |

## 13. IPD (Admissions, Wards, Rooms, Beds, Discharge) — `AdmissionController`, `AdmissionTypeController`, `WardController`, `RoomController`, `BedController`, `DischargeController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /admissions | JWT | UNKNOWN |
| GET | /admissions/{id} | JWT | UNKNOWN |
| POST | /admissions | JWT | perm: IPD_ADMISSION_CREATE |
| PUT | /admissions/{id} | JWT | perm: IPD_ADMISSION_UPDATE |
| POST | /admissions/{id}/status | JWT | UNKNOWN |
| POST | /admissions/{id}/bed-assignment | JWT | perm: IPD_BED_ASSIGN |
| POST | /admissions/{id}/bed-transfer | JWT | perm: IPD_BED_TRANSFER |
| POST | /admissions/{id}/bed-release | JWT | perm: IPD_BED_RELEASE |
| GET | /admissions/{id}/doctors | JWT | UNKNOWN |
| POST | /admissions/{id}/doctors | JWT | UNKNOWN |
| DELETE | /admissions/{id}/doctors/{doctorId} | JWT | UNKNOWN |
| POST | /admissions/{id}/discharge | JWT | UNKNOWN (seed: IPD_DISCHARGE) |
| GET | /admissions/{id}/discharge | JWT | UNKNOWN |
| POST | /discharges/{dischargeId}/finalize | JWT | UNKNOWN |
| GET/POST/PUT | /admission-types[/{id}] | JWT | UNKNOWN |
| GET/POST/PUT | /wards[/{id}] | JWT | UNKNOWN |
| GET/POST/PUT | /rooms[/{id}] | JWT | UNKNOWN |
| GET | /beds, /beds/{id}, /beds/available | JWT | UNKNOWN |
| POST/PUT | /beds[/{id}] | JWT | UNKNOWN |

## 14. Patient Billing — `PatientBillController`, `PatientChargeController`, `PatientPaymentController`, `PatientReceiptController`, `PatientRefundController`, `PaymentMethodController`, `RefundMethodController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /patient-bills | JWT | perm: PATIENT_BILL_VIEW |
| GET | /patient-bills/{id} | JWT | perm: PATIENT_BILL_VIEW |
| POST | /patient-bills | JWT | perm: PATIENT_BILL_CREATE |
| POST | /patient-bills/{billId}/issue | JWT | perm: PATIENT_BILL_CREATE |
| GET | /patient-charges | JWT | UNKNOWN |
| GET | /patient-charges/{id} | JWT | UNKNOWN |
| POST | /patient-charges | JWT | perm: PATIENT_CHARGE_CREATE |
| GET | /patient-payments | JWT | perm: PATIENT_PAYMENT_VIEW |
| GET | /patient-payments/{paymentId} | JWT | perm: PATIENT_PAYMENT_VIEW |
| GET | /patient-payments/{paymentId}/transactions | JWT | perm: PATIENT_PAYMENT_VIEW |
| POST | /patient-bills/{billId}/payments | JWT | perm: PATIENT_PAYMENT_CREATE |
| POST | /patient-payments/{paymentId}/transactions | JWT | perm: PATIENT_PAYMENT_CREATE |
| GET | /patient-receipts | JWT | UNKNOWN |
| GET | /patient-receipts/{receiptId} | JWT | UNKNOWN |
| GET | /patient-receipts/{receiptId}/pdf | JWT | UNKNOWN |
| GET | /patient-refunds | JWT | perm: PATIENT_REFUND_VIEW |
| GET | /patient-refunds/{refundId} | JWT | perm: PATIENT_REFUND_VIEW |
| POST | /patient-refunds | JWT | perm: PATIENT_REFUND_REQUEST |
| POST | /patient-refunds/{refundId}/approve | JWT | perm: PATIENT_REFUND_APPROVE |
| POST | /patient-refunds/{refundId}/process | JWT | perm: PATIENT_REFUND_PROCESS |
| GET/POST/PUT/DELETE | /payment-methods[/{id}] | JWT | UNKNOWN |
| GET/POST/PUT/DELETE | /refund-methods[/{id}] | JWT | UNKNOWN |

## 15. SaaS Billing — `SaasInvoiceController`, `SaasPaymentController`, `SaasReceiptController`, `SaasRefundController`, `SaasCouponController`, `SaasReportController`

> All controllers dual-mapped (kebab + slash). All enforce `roleAny: SUPER_ADMIN,COMPANY_ADMIN` in service.

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /saas-invoices, /saas/invoices | JWT | roleAny: SUPER_ADMIN,COMPANY_ADMIN |
| GET | /saas-invoices/{id}, /saas/invoices/{id} | JWT | roleAny: SUPER_ADMIN,COMPANY_ADMIN |
| POST | /saas-invoices, /saas/invoices | JWT | roleAny |
| POST | /saas-invoices/{id}/issue, /saas/invoices/{id}/issue | JWT | roleAny |
| POST | /saas-invoices/{id}/cancel, /saas/invoices/{id}/cancel | JWT | roleAny |
| GET | /saas-payments, /saas/payments | JWT | roleAny |
| GET | /saas-payments/{paymentId}, /saas/payments/{paymentId} | JWT | roleAny |
| GET | /saas-invoices/{invoiceId}/payments, /saas/invoices/{invoiceId}/payments | JWT | roleAny |
| POST | /saas-invoices/{invoiceId}/payments, /saas/invoices/{invoiceId}/payments | JWT | roleAny |
| GET | /saas-receipts | JWT | roleAny |
| GET | /saas-receipts/{id} | JWT | roleAny |
| GET | /saas-invoices/{invoiceId}/receipts | JWT | roleAny |
| GET | /saas/refunds | JWT | roleAny |
| POST | /saas/refunds | JWT | roleAny |
| POST | /saas/refunds/{refundId}/approve | JWT | roleAny |
| POST | /saas/refunds/{refundId}/process | JWT | roleAny |
| GET | /saas-coupons, /saas/coupons | JWT | roleAny |
| GET | /saas-coupons/{id}, /saas/coupons/{id} | JWT | roleAny |
| GET | /saas-coupons/{id}/usages, /saas/coupons/{id}/usages | JWT | roleAny |
| POST | /saas-coupons, /saas/coupons | JWT | roleAny |
| PUT | /saas-coupons/{id}, /saas/coupons/{id} | JWT | roleAny |
| PATCH | /saas-coupons/{id}/status, /saas/coupons/{id}/status | JWT | roleAny |
| GET | /saas/reports/coupons | JWT | roleAny |
| GET | /saas/reports/invoices | JWT | roleAny |
| GET | /saas/reports/payments | JWT | roleAny |
| GET | /saas/reports/outstanding | JWT | roleAny |
| GET | /saas/reports/refunds | JWT | roleAny |
| GET | /saas/reports/subscriptions | JWT | roleAny |

## 16. Subscription / Plans / Features — `SubscriptionController`, `PlanController`, `FeatureController`, `PlanFeatureController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /subscriptions | JWT | UNKNOWN (seed: SUBSCRIPTION_VIEW) |
| GET | /subscriptions/{id} | JWT | UNKNOWN |
| POST | /subscriptions | JWT | UNKNOWN |
| POST | /subscriptions/{id}/activate | JWT | UNKNOWN |
| POST | /subscriptions/{id}/cancel | JWT | UNKNOWN (seed: SUBSCRIPTION_CANCEL) |
| POST | /subscriptions/{id}/pause | JWT | UNKNOWN |
| POST | /subscriptions/{id}/resume | JWT | UNKNOWN |
| POST | /subscriptions/{id}/status | JWT | UNKNOWN |
| GET | /plans | JWT | UNKNOWN (desc: COMPANY_ADMIN) |
| GET | /plans/{id} | JWT | UNKNOWN |
| POST | /plans | JWT | UNKNOWN |
| PUT | /plans/{id} | JWT | UNKNOWN |
| GET | /features | JWT | UNKNOWN |
| GET | /features/{id} | JWT | UNKNOWN |
| POST | /features | JWT | UNKNOWN (desc: SUPER_ADMIN) |
| PUT | /features/{id} | JWT | UNKNOWN |
| GET | /plans/{planId}/features | JWT | UNKNOWN |
| PUT | /plans/{planId}/features | JWT | UNKNOWN |

## 17. Doctors — `DoctorProfileController`, `DoctorScheduleController`, `DoctorFeeController`, `DoctorBlockedSlotController`, `DoctorLeaveController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /doctors | JWT | UNKNOWN (seed: DOCTOR_VIEW) |
| GET | /doctors/{id} | JWT | UNKNOWN (seed: DOCTOR_PROFILE_VIEW) |
| POST | /doctors | JWT | UNKNOWN |
| PUT | /doctors/{id} | JWT | UNKNOWN |
| PATCH | /doctors/{id}/status | JWT | UNKNOWN |
| GET | /doctors/{doctorId}/schedules | JWT | UNKNOWN (seed: DOCTOR_SCHEDULE_VIEW) |
| POST | /doctors/{doctorId}/schedules | JWT | UNKNOWN (seed: DOCTOR_SCHEDULE_CREATE) |
| PUT | /doctors/{doctorId}/schedules/{scheduleId} | JWT | UNKNOWN (seed: DOCTOR_SCHEDULE_UPDATE) |
| DELETE | /doctors/{doctorId}/schedules/{scheduleId} | JWT | UNKNOWN |
| GET | /doctors/{doctorId}/fees | JWT | UNKNOWN |
| POST | /doctors/{doctorId}/fees | JWT | UNKNOWN |
| PUT | /doctors/{doctorId}/fees/{feeId} | JWT | UNKNOWN |
| PATCH | /doctors/{doctorId}/fees/{feeId}/status | JWT | UNKNOWN |
| GET | /doctors/{doctorId}/blocked-slots | JWT | UNKNOWN |
| POST | /doctors/{doctorId}/blocked-slots | JWT | UNKNOWN |
| DELETE | /doctors/{doctorId}/blocked-slots/{slotId} | JWT | UNKNOWN |
| GET | /doctors/{doctorId}/leaves | JWT | UNKNOWN |
| POST | /doctors/{doctorId}/leaves | JWT | UNKNOWN |
| DELETE | /doctors/{doctorId}/leaves/{leaveId} | JWT | UNKNOWN |

## 18. Master Data — `ServiceMasterController`, `GenderMasterController`, `DepartmentController`, `BloodGroupMasterController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /service-masters | JWT | UNKNOWN |
| GET | /service-masters/{id} | JWT | UNKNOWN |
| POST | /service-masters | JWT | UNKNOWN |
| PUT | /service-masters/{id} | JWT | UNKNOWN |
| GET | /gender-masters | JWT | UNKNOWN |
| GET | /gender-masters/{id} | JWT | UNKNOWN |
| POST | /gender-masters | JWT | role: SUPER_ADMIN |
| PUT | /gender-masters/{id} | JWT | role: SUPER_ADMIN |
| GET | /blood-group-masters | JWT | UNKNOWN |
| GET | /blood-group-masters/{id} | JWT | UNKNOWN |
| POST | /blood-group-masters | JWT | role: SUPER_ADMIN |
| PUT | /blood-group-masters/{id} | JWT | role: SUPER_ADMIN |
| GET | /departments | JWT | UNKNOWN |
| GET | /departments/{id} | JWT | UNKNOWN |
| POST | /departments | JWT | UNKNOWN |
| PUT | /departments/{id} | JWT | UNKNOWN |
| PATCH | /departments/{id}/status | JWT | UNKNOWN |
| DELETE | /departments/{id} | JWT | UNKNOWN |

## 19. Documents — `DocumentController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /documents | JWT | perm: DOCUMENT_VIEW |
| GET | /documents/{documentId} | JWT | perm: DOCUMENT_VIEW |
| GET | /documents/entity | JWT | perm: DOCUMENT_VIEW |
| GET | /documents/patients/{patientId} | JWT | perm: DOCUMENT_VIEW |
| GET | /documents/{documentId}/versions | JWT | perm: DOCUMENT_VIEW |
| GET | /documents/{documentId}/content | JWT | perm: DOCUMENT_VIEW |
| GET | /documents/{documentId}/download | JWT | perm: DOCUMENT_DOWNLOAD |
| POST | /documents | JWT | perm: DOCUMENT_UPLOAD |
| POST | /documents/{documentId}/versions | JWT | perm: DOCUMENT_UPLOAD |
| POST | /documents/{documentId}/download | JWT | perm: DOCUMENT_DOWNLOAD |
| POST | /documents/{documentId}/archive | JWT | perm: DOCUMENT_DELETE |

## 20. Reports — `ReportController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /reports | JWT | perm: REPORT_VIEW |
| GET | /reports/{code} | JWT | perm: REPORT_VIEW (+ per-definition permission) |
| GET | /reports/appointments | JWT | perm: REPORT_VIEW |
| GET | /reports/patients | JWT | perm: REPORT_VIEW |
| GET | /reports/opd | JWT | perm: REPORT_VIEW |
| GET | /reports/ipd | JWT | perm: REPORT_VIEW |
| GET | /reports/occupancy | JWT | perm: REPORT_VIEW |
| GET | /reports/laboratory | JWT | perm: REPORT_VIEW |
| GET | /reports/radiology | JWT | perm: REPORT_VIEW |
| GET | /reports/patient-billing | JWT | perm: REPORT_VIEW |
| GET | /reports/payments | JWT | perm: REPORT_VIEW |
| GET | /reports/refunds | JWT | perm: REPORT_VIEW |
| GET | /reports/outstanding | JWT | perm: REPORT_VIEW |
| GET | /reports/exports | JWT | perm: REPORT_VIEW |
| GET | /reports/exports/{exportId} | JWT | perm: REPORT_VIEW |
| GET | /reports/exports/{exportId}/content | JWT | perm: REPORT_DOWNLOAD |
| POST | /reports/{code}/exports | JWT | perm: REPORT_EXPORT |
| POST | /reports/exports/{exportId}/download | JWT | perm: REPORT_DOWNLOAD |

## 21. Notifications — `NotificationController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /notifications | JWT | UNKNOWN (seed: NOTIFICATION_VIEW) |
| GET | /notifications/{id} | JWT | UNKNOWN |
| POST | /notifications | JWT | UNKNOWN (seed: NOTIFICATION_SEND) |
| POST | /notifications/{id}/dispatch | JWT | UNKNOWN |
| PATCH | /notifications/{id}/cancel | JWT | UNKNOWN |
| POST | /notifications/{id}/read | JWT | AUTH-ONLY (self) |
| POST | /notifications/read-all | JWT | AUTH-ONLY (self) |
| GET | /notification-logs | JWT | UNKNOWN |
| GET | /notification-templates | JWT | UNKNOWN |
| POST | /notification-templates | JWT | UNKNOWN |
| PUT | /notification-templates/{templateId} | JWT | UNKNOWN |

## 22. Audit — `AuditController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /audit-logs | JWT | perm: AUDIT_VIEW |

## 23. Break-Glass — `BreakGlassController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| POST | /security/break-glass | JWT | perm: BREAK_GLASS_REQUEST |
| GET | /security/break-glass/active | JWT | UNKNOWN |
| DELETE | /security/break-glass/{id} | JWT | UNKNOWN |

## 24. DICOM / PACS — `PacsController`, `PacsWebhookController`

> `PacsController` dual-mapped `/api/v1/pacs/**` and `/api/v1/dicom/**`.

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| GET | /pacs/studies, /dicom/studies | JWT | perm: PACS_VIEW |
| GET | /pacs/studies/{dicomStudyId}, /dicom/studies/{dicomStudyId} | JWT | perm: PACS_VIEW |
| GET | /pacs/studies/{dicomStudyId}/series, /dicom/studies/{dicomStudyId}/series | JWT | perm: PACS_VIEW |
| GET | /pacs/studies/{dicomStudyId}/series/{seriesInstanceUid}/instances, /dicom/... | JWT | perm: PACS_VIEW |
| GET | /pacs/series/{seriesId}/instances, /dicom/series/{seriesId}/instances | JWT | perm: PACS_VIEW |
| GET | /pacs/studies/{dicomStudyId}/viewer, /dicom/studies/{dicomStudyId}/viewer | JWT | perm: PACS_VIEW |
| GET | /pacs/health, /dicom/health | JWT | perm: PACS_HEALTH_VIEW |
| POST | /pacs/studies, /dicom/studies | JWT | perm: PACS_STUDY_CREATE |
| POST | /pacs/studies/{dicomStudyId}/instances, /dicom/studies/{dicomStudyId}/instances | JWT | perm: PACS_STUDY_CREATE |
| POST | /pacs/studies/{dicomStudyId}/sync, /dicom/studies/{dicomStudyId}/sync | JWT | perm: PACS_STUDY_SYNC |
| POST | /webhooks/pacs | HMAC | HMAC |

## 25. Patient Portal — `PatientPortalController`, `PortalResourceController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| POST | /portal/auth/login | Public | PUBLIC |
| POST | /portal/auth/logout | Portal | session (self) |
| GET | /portal/me | Portal | session (self) |
| GET | /portal/appointments | Portal | session (own data) |
| GET | /portal/visits | Portal | session (own data) |
| GET | /portal/prescriptions | Portal | session (own data) |
| GET | /portal/lab-orders | Portal | session (own data) |
| GET | /portal/lab-reports | Portal | session (own data) |
| GET | /portal/radiology-reports | Portal | session (own data) |
| GET | /portal/bills | Portal | session (own data) |
| GET | /portal/payments | Portal | session (own data) |
| GET | /portal/receipts | Portal | session (own data) |
| GET | /portal/discharges | Portal | session (own data) |
| GET | /portal/documents | Portal | session (own data) |
| GET | /portal/dicom | Portal | session (own data) |
| GET | /portal/notifications | Portal | session (own data) |

## 26. Webhooks — `PatientPaymentWebhookController`, `SaasPaymentWebhookController`, `PacsWebhookController`

| Method | Path | Auth | Enforcement |
|--------|------|------|-------------|
| POST | /webhooks/payments/patient | HMAC | HMAC signature |
| POST | /webhooks/payments/saas | HMAC | HMAC signature |
| POST | /webhooks/pacs | HMAC | HMAC signature |

---

## Inventory totals

| Category | Count |
|----------|-------|
| JWT-protected endpoints | ~420 |
| Portal-session endpoints | 16 |
| Public endpoints | 6 (login/refresh/forgot/reset ×2 realms) |
| HMAC webhook endpoints | 3 |
| Endpoints with a verified `requirePermission` | ~120 call sites (subset of endpoints) |
| Endpoints with only `requireRole`/`requireAnyRole` | Saas* (~30), master (Gender/BloodGroup/DiagnosisMaster ~6) |
| Endpoints with **no** authorization check found (AUTH-ONLY/UNKNOWN) | large remainder |
