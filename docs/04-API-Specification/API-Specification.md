📘 DOCUMENT #4 — COMPLETE API SPECIFICATION
Project: Hospital Management System SaaS
Base URL: /api/v1
Architecture: REST API
Authentication: JWT + Refresh Token
Database: PostgreSQL
Status: Final API Engineering Specification
1. API Purpose
Ye document HMS SaaS ke complete REST API contract ko define karta hai.
API ka use:
- Web frontend
- Mobile applications
- Patient portal
- Internal hospital applications
- External integrations
- PACS/DICOM integration
- Payment gateway
- Notification providers
- Reporting/export services
ke liye hoga.
2. Base URL
Production:
/api/v1

Example:
/api/v1/auth/login
/api/v1/patients
/api/v1/appointments
/api/v1/bills

3. Standard Headers
Request mein normally:
Authorization: Bearer <access-token>
Content-Type: application/json
Accept: application/json
X-Request-Id: <request-id>

Financial/idempotent operations:
Idempotency-Key: <unique-key>

4. Standard Success Response
{
  "success": true,
  "data": {},
  "message": "Operation successful",
  "timestamp": "2026-10-07T10:00:00Z",
  "requestId": "..."
}

5. Standard Error Response
{
  "success": false,
  "error": {
    "code": "PATIENT_NOT_FOUND",
    "message": "Patient not found",
    "details": []
  },
  "timestamp": "2026-10-07T10:00:00Z",
  "requestId": "..."
}

6. HTTP Status Codes
200 OK
201 CREATED
202 ACCEPTED
204 NO_CONTENT
400 BAD_REQUEST
401 UNAUTHORIZED
403 FORBIDDEN
404 NOT_FOUND
409 CONFLICT
422 UNPROCESSABLE_ENTITY
429 TOO_MANY_REQUESTS
500 INTERNAL_SERVER_ERROR
503 SERVICE_UNAVAILABLE

7. Pagination
List APIs:
?page=0&size=20

Maximum:
size=100

Response:
{
  "success": true,
  "data": {
    "content": [],
    "page": 0,
    "size": 20,
    "totalElements": 100,
    "totalPages": 5
  }
}

8. AUTH APIs
Login
POST /api/v1/auth/login

Permission:
PUBLIC

Request:
{
  "email": "user@example.com",
  "password": "********"
}

Response contains:
accessToken
refreshToken
expiresIn
user
organization
branches
permissions

Refresh Token
POST /api/v1/auth/refresh

Logout
POST /api/v1/auth/logout

Change Password
POST /api/v1/auth/change-password

9. ME APIs
Current User
GET /api/v1/me

Current Permissions
GET /api/v1/me/permissions

Current Features
GET /api/v1/me/features

Current Branches
GET /api/v1/me/branches

10. COMPANY APIs
Company-level APIs are primarily for:
SUPER_ADMIN
COMPANY_ADMIN

Endpoints:
GET    /api/v1/companies
POST   /api/v1/companies
GET    /api/v1/companies/{companyId}
PUT    /api/v1/companies/{companyId}
PATCH  /api/v1/companies/{companyId}/status

11. ORGANIZATION APIs
GET    /api/v1/organizations
POST   /api/v1/organizations
GET    /api/v1/organizations/{organizationId}
PUT    /api/v1/organizations/{organizationId}
PATCH  /api/v1/organizations/{organizationId}/status

Organization access must be tenant-controlled.
12. BRANCH APIs
GET    /api/v1/branches
POST   /api/v1/branches
GET    /api/v1/branches/{branchId}
PUT    /api/v1/branches/{branchId}
PATCH  /api/v1/branches/{branchId}/status

Branch switching:
POST /api/v1/me/branches/{branchId}/select

Backend must verify user has access to selected branch.
13. DEPARTMENT APIs
GET    /api/v1/departments
POST   /api/v1/departments
GET    /api/v1/departments/{departmentId}
PUT    /api/v1/departments/{departmentId}
PATCH  /api/v1/departments/{departmentId}/status

14. USER APIs
GET    /api/v1/users
POST   /api/v1/users
GET    /api/v1/users/{userId}
PUT    /api/v1/users/{userId}
PATCH  /api/v1/users/{userId}/status
POST   /api/v1/users/{userId}/reset-password

Sensitive operations require dedicated permissions.
15. ROLE APIs
GET    /api/v1/roles
POST   /api/v1/roles
GET    /api/v1/roles/{roleId}
PUT    /api/v1/roles/{roleId}
DELETE /api/v1/roles/{roleId}

Role permission management:
GET    /api/v1/roles/{roleId}/permissions
PUT    /api/v1/roles/{roleId}/permissions

16. USER ROLE APIs
Assign role:
POST /api/v1/users/{userId}/roles

Remove role:
DELETE /api/v1/users/{userId}/roles/{roleId}

High-risk permission:
ROLE_ASSIGN
ROLE_REMOVE

17. PATIENT APIs
Search
GET /api/v1/patients

Supported filters:
uhid
name
mobile
email
dateOfBirth
gender
identifier
status

Create
POST /api/v1/patients

Permission:
PATIENT_CREATE

Get
GET /api/v1/patients/{patientId}

Update
PUT /api/v1/patients/{patientId}

Archive
PATCH /api/v1/patients/{patientId}/archive

Patient should normally not be hard-deleted.
18. PATIENT CONTACT APIs
GET    /api/v1/patients/{patientId}/contacts
POST   /api/v1/patients/{patientId}/contacts
PUT    /api/v1/patients/{patientId}/contacts/{contactId}
DELETE /api/v1/patients/{patientId}/contacts/{contactId}

19. PATIENT IDENTIFIER APIs
GET  /api/v1/patients/{patientId}/identifiers
POST /api/v1/patients/{patientId}/identifiers

20. PATIENT CONSENT APIs
GET  /api/v1/patients/{patientId}/consents
POST /api/v1/patients/{patientId}/consents

Consent history should remain auditable.
21. DOCTOR APIs
GET    /api/v1/doctors
POST   /api/v1/doctors
GET    /api/v1/doctors/{doctorId}
PUT    /api/v1/doctors/{doctorId}
PATCH  /api/v1/doctors/{doctorId}/status

Doctor profile is linked to internal user.
22. DOCTOR SCHEDULE APIs
GET    /api/v1/doctors/{doctorId}/schedules
POST   /api/v1/doctors/{doctorId}/schedules
PUT    /api/v1/doctors/{doctorId}/schedules/{scheduleId}
DELETE /api/v1/doctors/{doctorId}/schedules/{scheduleId}

23. DOCTOR LEAVE APIs
GET  /api/v1/doctors/{doctorId}/leaves
POST /api/v1/doctors/{doctorId}/leaves
DELETE /api/v1/doctors/{doctorId}/leaves/{leaveId}

24. DOCTOR BLOCKED SLOT APIs
GET    /api/v1/doctors/{doctorId}/blocked-slots
POST   /api/v1/doctors/{doctorId}/blocked-slots
DELETE /api/v1/doctors/{doctorId}/blocked-slots/{slotId}

25. DOCTOR FEE APIs
GET  /api/v1/doctors/{doctorId}/fees
POST /api/v1/doctors/{doctorId}/fees
PUT  /api/v1/doctors/{doctorId}/fees/{feeId}

Fees must be effective-dated.
26. APPOINTMENT APIs
Create
POST /api/v1/appointments

List
GET /api/v1/appointments

Filters:
date
doctorId
patientId
departmentId
status
appointmentType

Get
GET /api/v1/appointments/{appointmentId}

Update
PUT /api/v1/appointments/{appointmentId}

27. APPOINTMENT STATE APIs
Confirm:
POST /api/v1/appointments/{appointmentId}/confirm

Check-in:
POST /api/v1/appointments/{appointmentId}/check-in

Cancel:
POST /api/v1/appointments/{appointmentId}/cancel

No-show:
POST /api/v1/appointments/{appointmentId}/no-show

Complete:
POST /api/v1/appointments/{appointmentId}/complete

Backend must validate state transitions.
28. APPOINTMENT AVAILABILITY
GET /api/v1/appointments/availability

Parameters:
doctorId
branchId
date
appointmentTypeId

Backend checks:
schedule
leave
blocked slots
holiday
existing appointments

29. OPD APIs
Create OPD visit:
POST /api/v1/opd/visits

List:
GET /api/v1/opd/visits

Get:
GET /api/v1/opd/visits/{visitId}

Check-in:
POST /api/v1/opd/visits/{visitId}/check-in

Complete:
POST /api/v1/opd/visits/{visitId}/complete

30. OPD QUEUE APIs
GET /api/v1/opd/queue
POST /api/v1/opd/queue/{visitId}/call
POST /api/v1/opd/queue/{visitId}/start

Queue operations must be branch-specific.
31. VITALS APIs
GET  /api/v1/opd/visits/{visitId}/vitals
POST /api/v1/opd/visits/{visitId}/vitals

Patient vitals can also be retrieved through patient clinical history according to permissions.
32. CONSULTATION APIs
GET  /api/v1/opd/visits/{visitId}/consultation
POST /api/v1/opd/visits/{visitId}/consultation
PUT  /api/v1/consultations/{consultationId}

Complete:
POST /api/v1/consultations/{consultationId}/complete

Amend:
POST /api/v1/consultations/{consultationId}/amend

Amendment requires appropriate permission.
33. CLINICAL NOTES APIs
GET  /api/v1/opd/visits/{visitId}/clinical-notes
POST /api/v1/opd/visits/{visitId}/clinical-notes
PUT  /api/v1/clinical-notes/{noteId}
POST /api/v1/clinical-notes/{noteId}/finalize
POST /api/v1/clinical-notes/{noteId}/amend

34. DIAGNOSIS APIs
Masters:
GET /api/v1/diagnosis-masters

Patient/visit diagnosis:
GET  /api/v1/opd/visits/{visitId}/diagnoses
POST /api/v1/opd/visits/{visitId}/diagnoses
PUT  /api/v1/diagnoses/{diagnosisId}

35. PRESCRIPTION APIs
GET  /api/v1/opd/visits/{visitId}/prescriptions
POST /api/v1/opd/visits/{visitId}/prescriptions
GET  /api/v1/prescriptions/{prescriptionId}
PUT  /api/v1/prescriptions/{prescriptionId}

State actions:
POST /api/v1/prescriptions/{id}/activate
POST /api/v1/prescriptions/{id}/complete
POST /api/v1/prescriptions/{id}/cancel

36. IPD ADMISSION APIs
GET  /api/v1/admissions
POST /api/v1/admissions
GET  /api/v1/admissions/{admissionId}
PUT  /api/v1/admissions/{admissionId}

37. BED APIs
GET /api/v1/beds
GET /api/v1/beds/available
GET /api/v1/beds/{bedId}

Bed assignment:
POST /api/v1/admissions/{admissionId}/bed-assignment
POST /api/v1/admissions/{admissionId}/bed-transfer
POST /api/v1/admissions/{admissionId}/bed-release

38. WARD/ROOM APIs
GET    /api/v1/wards
POST   /api/v1/wards
PUT    /api/v1/wards/{wardId}

GET    /api/v1/rooms
POST   /api/v1/rooms
PUT    /api/v1/rooms/{roomId}

39. ADMISSION DOCTOR APIs
GET  /api/v1/admissions/{admissionId}/doctors
POST /api/v1/admissions/{admissionId}/doctors
DELETE /api/v1/admissions/{admissionId}/doctors/{doctorId}

40. DISCHARGE APIs
Create discharge:
POST /api/v1/admissions/{admissionId}/discharge

Get:
GET /api/v1/admissions/{admissionId}/discharge

Finalize:
POST /api/v1/discharges/{dischargeId}/finalize

Finalization must:
Discharge → FINALIZED
Admission → DISCHARGED
Bed → AVAILABLE

within correct transaction boundaries.
41. LAB TEST MASTER APIs
GET    /api/v1/lab/tests
POST   /api/v1/lab/tests
GET    /api/v1/lab/tests/{testId}
PUT    /api/v1/lab/tests/{testId}
PATCH  /api/v1/lab/tests/{testId}/status

42. LAB ORDER APIs
GET  /api/v1/lab/orders
POST /api/v1/lab/orders
GET  /api/v1/lab/orders/{orderId}

Cancel:
POST /api/v1/lab/orders/{orderId}/cancel

43. LAB SAMPLE APIs
GET  /api/v1/lab/samples
POST /api/v1/lab/orders/{orderId}/samples
POST /api/v1/lab/samples/{sampleId}/collect
POST /api/v1/lab/samples/{sampleId}/receive
POST /api/v1/lab/samples/{sampleId}/reject

44. LAB RESULT APIs
GET  /api/v1/lab/orders/{orderId}/results
POST /api/v1/lab/order-items/{itemId}/results
PUT  /api/v1/lab/results/{resultId}

Verify:
POST /api/v1/lab/results/{resultId}/verify

Finalize:
POST /api/v1/lab/results/{resultId}/finalize

Amend:
POST /api/v1/lab/results/{resultId}/amend

45. LAB REPORT APIs
GET /api/v1/lab/orders/{orderId}/report
POST /api/v1/lab/orders/{orderId}/report/generate
POST /api/v1/lab/reports/{reportId}/finalize
POST /api/v1/lab/reports/{reportId}/amend

Large PDF generation may return:
202 ACCEPTED

46. RADIOLOGY MASTER APIs
Modality:
GET  /api/v1/radiology/modalities
POST /api/v1/radiology/modalities
PUT  /api/v1/radiology/modalities/{id}

Procedure categories:
GET /api/v1/radiology/procedure-categories

Procedures:
GET  /api/v1/radiology/procedures
POST /api/v1/radiology/procedures
PUT  /api/v1/radiology/procedures/{id}

47. RADIOLOGY ORDER APIs
GET  /api/v1/radiology/orders
POST /api/v1/radiology/orders
GET  /api/v1/radiology/orders/{orderId}

Schedule:
POST /api/v1/radiology/orders/{orderId}/schedule

48. RADIOLOGY STUDY APIs
GET /api/v1/radiology/studies
GET /api/v1/radiology/studies/{studyId}
POST /api/v1/radiology/studies/{studyId}/start
POST /api/v1/radiology/studies/{studyId}/complete

49. RADIOLOGY REPORT APIs
GET  /api/v1/radiology/studies/{studyId}/report
POST /api/v1/radiology/studies/{studyId}/report
PUT  /api/v1/radiology/reports/{reportId}

Finalize:
POST /api/v1/radiology/reports/{reportId}/finalize

Amend:
POST /api/v1/radiology/reports/{reportId}/amend

50. DICOM APIs
Study:
GET /api/v1/dicom/studies
GET /api/v1/dicom/studies/{studyId}

Series:
GET /api/v1/dicom/studies/{studyId}/series

Instances:
GET /api/v1/dicom/series/{seriesId}/instances

Viewer:
GET /api/v1/dicom/studies/{studyId}/viewer

The backend must authorize the user before generating/accessing viewer information.
51. PATIENT CHARGE APIs
GET  /api/v1/patient-charges
POST /api/v1/patient-charges
GET  /api/v1/patient-charges/{chargeId}

Charges may originate from:
OPD
IPD
Lab
Radiology
Services
Other configured hospital services

52. PATIENT BILL APIs
Create:
POST /api/v1/patient-bills

List:
GET /api/v1/patient-bills

Get:
GET /api/v1/patient-bills/{billId}

Issue:
POST /api/v1/patient-bills/{billId}/issue

53. PATIENT PAYMENT APIs
POST /api/v1/patient-bills/{billId}/payments
GET  /api/v1/patient-payments
GET  /api/v1/patient-payments/{paymentId}

Payment gateway transaction:
POST /api/v1/patient-payments/{paymentId}/transactions

Webhook:
POST /api/v1/webhooks/payments/patient

Webhook processing must be idempotent.
54. PATIENT REFUND APIs
POST /api/v1/patient-refunds
GET  /api/v1/patient-refunds
GET  /api/v1/patient-refunds/{refundId}

Approval:
POST /api/v1/patient-refunds/{refundId}/approve

Processing:
POST /api/v1/patient-refunds/{refundId}/process

55. PATIENT RECEIPT APIs
GET /api/v1/patient-receipts
GET /api/v1/patient-receipts/{receiptId}
GET /api/v1/patient-receipts/{receiptId}/pdf

56. SaaS SUBSCRIPTION APIs
GET  /api/v1/subscriptions
POST /api/v1/subscriptions
GET  /api/v1/subscriptions/{subscriptionId}
POST /api/v1/subscriptions/{subscriptionId}/activate
POST /api/v1/subscriptions/{subscriptionId}/pause
POST /api/v1/subscriptions/{subscriptionId}/resume
POST /api/v1/subscriptions/{subscriptionId}/cancel

57. PLAN APIs
GET  /api/v1/plans
POST /api/v1/plans
GET  /api/v1/plans/{planId}
PUT  /api/v1/plans/{planId}

58. FEATURE APIs
GET  /api/v1/features
POST /api/v1/features
GET  /api/v1/features/{featureId}
PUT  /api/v1/features/{featureId}

Plan features:
GET /api/v1/plans/{planId}/features
PUT /api/v1/plans/{planId}/features

59. SaaS INVOICE APIs
GET  /api/v1/saas/invoices
POST /api/v1/saas/invoices
GET  /api/v1/saas/invoices/{invoiceId}
POST /api/v1/saas/invoices/{invoiceId}/issue

60. SaaS PAYMENT APIs
GET  /api/v1/saas/payments
POST /api/v1/saas/invoices/{invoiceId}/payments
GET  /api/v1/saas/payments/{paymentId}

61. SaaS COUPON APIs
GET    /api/v1/saas/coupons
POST   /api/v1/saas/coupons
GET    /api/v1/saas/coupons/{couponId}
PUT    /api/v1/saas/coupons/{couponId}
PATCH  /api/v1/saas/coupons/{couponId}/status

Coupon usage:
GET /api/v1/saas/coupons/{couponId}/usages

62. SaaS REFUND APIs
GET  /api/v1/saas/refunds
POST /api/v1/saas/refunds
POST /api/v1/saas/refunds/{refundId}/approve
POST /api/v1/saas/refunds/{refundId}/process

63. NOTIFICATION APIs
GET /api/v1/notifications
GET /api/v1/notifications/{notificationId}
POST /api/v1/notifications/{notificationId}/read
POST /api/v1/notifications/read-all

Templates:
GET    /api/v1/notification-templates
POST   /api/v1/notification-templates
PUT    /api/v1/notification-templates/{templateId}

64. DOCUMENT APIs
GET  /api/v1/documents
POST /api/v1/documents
GET  /api/v1/documents/{documentId}
GET  /api/v1/documents/{documentId}/download

Versions:
GET /api/v1/documents/{documentId}/versions

Access must be authorization-controlled.
65. PATIENT PORTAL APIs
Patient portal base:
/api/v1/portal

Login:
POST /api/v1/portal/auth/login
POST /api/v1/portal/auth/refresh
POST /api/v1/portal/auth/logout

Profile:
GET /api/v1/portal/me
PUT /api/v1/portal/me

Appointments:
GET /api/v1/portal/appointments

Visits:
GET /api/v1/portal/visits

Prescriptions:
GET /api/v1/portal/prescriptions

Lab:
GET /api/v1/portal/lab-reports

Radiology:
GET /api/v1/portal/radiology-reports

DICOM:
GET /api/v1/portal/dicom-studies
GET /api/v1/portal/dicom-studies/{studyId}/viewer

Bills:
GET /api/v1/portal/bills

Payments:
GET /api/v1/portal/payments

Receipts:
GET /api/v1/portal/receipts

Documents:
GET /api/v1/portal/documents

Notifications:
GET /api/v1/portal/notifications

Patient portal must enforce ownership on every endpoint.
66. AUDIT APIs
Audit access must be highly restricted.
GET /api/v1/audit-logs
GET /api/v1/audit-logs/{auditId}

Filters:
user
patient
module
action
entityType
entityId
dateFrom
dateTo
branch

67. REPORT APIs
Hospital reports:
GET /api/v1/reports/opd
GET /api/v1/reports/appointments
GET /api/v1/reports/patients
GET /api/v1/reports/ipd
GET /api/v1/reports/occupancy
GET /api/v1/reports/laboratory
GET /api/v1/reports/radiology
GET /api/v1/reports/patient-billing
GET /api/v1/reports/payments
GET /api/v1/reports/outstanding
GET /api/v1/reports/refunds

SaaS reports:
GET /api/v1/saas/reports/subscriptions
GET /api/v1/saas/reports/invoices
GET /api/v1/saas/reports/payments
GET /api/v1/saas/reports/outstanding
GET /api/v1/saas/reports/refunds
GET /api/v1/saas/reports/coupons

Patient and SaaS revenue must never be combined into one financial report.
68. EXPORT APIs
Large exports may be asynchronous.
Request:
POST /api/v1/reports/exports

Response:
202 ACCEPTED

Check:
GET /api/v1/reports/exports/{exportId}

Download:
GET /api/v1/reports/exports/{exportId}/download

69. HEALTH APIs
Application health:
GET /actuator/health

Detailed health endpoints must be protected.
Health checks may include:
PostgreSQL
Redis
Queue
Object Storage
PACS
External providers

70. WEBHOOK APIs
Webhook endpoints must be isolated and secured.
Examples:
POST /api/v1/webhooks/payments/patient
POST /api/v1/webhooks/payments/saas
POST /api/v1/webhooks/pacs

Webhook processing must support:
signature validation
idempotency
duplicate detection
retry
audit

71. STANDARD ERROR CODES
Examples:
AUTH_INVALID_CREDENTIALS
AUTH_ACCOUNT_LOCKED
AUTH_TOKEN_EXPIRED
AUTH_REFRESH_TOKEN_INVALID

ACCESS_DENIED
BRANCH_ACCESS_DENIED
FEATURE_NOT_ENABLED
SUBSCRIPTION_EXPIRED

ORGANIZATION_NOT_FOUND
BRANCH_NOT_FOUND
USER_NOT_FOUND

PATIENT_NOT_FOUND
PATIENT_DUPLICATE
PATIENT_ARCHIVED

DOCTOR_NOT_FOUND
APPOINTMENT_NOT_FOUND
APPOINTMENT_SLOT_UNAVAILABLE
INVALID_APPOINTMENT_STATE

OPD_VISIT_NOT_FOUND
CONSULTATION_NOT_FOUND
INVALID_CLINICAL_STATE

BED_NOT_AVAILABLE
BED_ALREADY_ASSIGNED
INVALID_ADMISSION_STATE

LAB_ORDER_NOT_FOUND
LAB_SAMPLE_NOT_FOUND
LAB_RESULT_NOT_FOUND
INVALID_LAB_STATE

RADIOLOGY_ORDER_NOT_FOUND
RADIOLOGY_STUDY_NOT_FOUND
RADIOLOGY_REPORT_NOT_FOUND

DICOM_STUDY_NOT_FOUND
PACS_UNAVAILABLE

PATIENT_BILL_NOT_FOUND
PATIENT_PAYMENT_FAILED
PATIENT_REFUND_LIMIT_EXCEEDED

SAAS_INVOICE_NOT_FOUND
SAAS_PAYMENT_FAILED
SAAS_REFUND_LIMIT_EXCEEDED

INVALID_STATE_TRANSITION
DUPLICATE_REQUEST
IDEMPOTENCY_CONFLICT
VALIDATION_ERROR
RESOURCE_CONFLICT

72. API Authorization Matrix
Backend authorization must look conceptually like:
API	Receptionist	Doctor	Lab	Radiologist	Billing	Admin	Owner
Patient Registration	✓	Limited	No	No	Limited	✓	✓
Appointment	✓	✓	No	No	No	✓	✓
OPD	Limited	✓	No	No	No	✓	✓
Clinical	No	✓	No	No	No	Controlled	Controlled
Lab	No	View	✓	No	No	✓	✓
Radiology	No	View	No	✓	No	✓	✓
Patient Billing	Limited	Limited	No	No	✓	✓	✓
SaaS Billing	No	No	No	No	No	No	No
User Management	No	No	No	No	No	✓	✓
Roles	No	No	No	No	No	Controlled	✓
Audit	No	No	No	No	No	Controlled	✓


SaaS Billing access is allowed only to SUPER_ADMIN and COMPANY_ADMIN. Hospital roles and PATIENT have no SaaS Billing access.

Actual access must always be determined by permissions, branch access, organization and business rules.
73. API Security Rule
Frontend se aaya hua:
organizationId
branchId
userId
patientId

automatically trusted nahi hoga.
Backend must verify ownership/access.
74. API State Transition Rule
Frontend directly status update nahi karega:
PUT /appointments/{id}
{
  "status": "COMPLETED"
}

Instead controlled commands:
POST /appointments/{id}/complete

Isse business rules enforce karna easier aur safer rahega.
75. Financial API Rule
Frontend kabhi final amount decide nahi karega.
Frontend:
quantity
service
payment method

send kar sakta hai.
Backend calculate karega:
gross
discount
tax
rounding
grand total
balance

76. API Documentation
SpringDoc/OpenAPI use kiya jayega.
Every endpoint documentation mein:
Endpoint
HTTP Method
Purpose
Authentication
Permission
Path Parameters
Query Parameters
Request Body
Response
Errors
State Rules
Tenant Rules

document hona chahiye.
77. API Versioning
Current:
/api/v1

Breaking changes ke liye:
/api/v2

Existing production clients ko bina migration ke break nahi karna hai.
78. API Definition of Done
API tab complete mani jayegi jab:
✓ Endpoint
✓ DTO
✓ Validation
✓ Authentication
✓ Authorization
✓ Tenant isolation
✓ Branch isolation
✓ Business rules
✓ State transition
✓ Error codes
✓ Audit
✓ Pagination
✓ Idempotency where required
✓ Tests
✓ OpenAPI documentation

79. Final API Architecture
Complete API architecture:
/api/v1
│
├── auth
├── me
├── companies
├── organizations
├── branches
├── departments
├── users
├── roles
├── patients
├── doctors
├── appointments
├── opd
├── clinical
├── admissions
├── wards
├── rooms
├── beds
├── lab
├── radiology
├── dicom
├── patient-charges
├── patient-bills
├── patient-payments
├── patient-refunds
├── patient-receipts
├── subscriptions
├── plans
├── features
├── saas
├── notifications
├── documents
├── portal
├── audit-logs
├── reports
└── webhooks

 