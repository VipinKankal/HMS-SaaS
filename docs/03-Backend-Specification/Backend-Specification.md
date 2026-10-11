📘 DOCUMENT #3 — COMPLETE BACKEND SPECIFICATION
Project: Hospital Management System SaaS
Technology: Java + Spring Boot + PostgreSQL
Architecture: Multi-Tenant Modular Monolith
Status: Final Engineering Specification
1. Document Purpose
Ye document HMS SaaS ke complete backend implementation ke liye authoritative specification hai.
Backend ko is document ke according implement kiya jayega.
Backend ki primary responsibilities:
- Authentication
- Authorization
- Multi-tenancy
- Organization management
- Branch management
- User management
- RBAC
- Subscription and feature enforcement
- Patient management
- Doctor management
- Appointment management
- OPD
- Clinical workflows
- IPD
- Laboratory
- Radiology
- DICOM/PACS integration
- Patient billing
- SaaS billing
- Notifications
- Patient portal
- Documents
- Audit
- Reporting
- Security
- Background jobs
- External integrations
2. Backend Architecture
Backend architecture:
Client
  ↓
API Gateway / Load Balancer
  ↓
Spring Boot Application
  ↓
Security Filter Chain
  ↓
Tenant Context
  ↓
Controller
  ↓
DTO Validation
  ↓
Service
  ↓
Authorization
  ↓
Business Rules
  ↓
Repository
  ↓
PostgreSQL

External systems:
Spring Boot
 ├── PostgreSQL
 ├── Redis
 ├── Queue / Worker
 ├── Object Storage
 ├── PACS
 ├── Email Provider
 ├── SMS Provider
 └── Payment Gateway

3. Technology Stack
Backend must use:
Component	Technology
Language	Java
Framework	Spring Boot
Build	Maven
Database	PostgreSQL
ORM	Spring Data JPA / Hibernate
Migration	Flyway
Security	Spring Security
Authentication	JWT + Refresh Token
API	REST
Validation	Jakarta Bean Validation
Documentation	OpenAPI / Swagger
Cache	Redis
Queue	Queue/Worker architecture
Testing	JUnit + Mockito + Testcontainers
Logging	SLF4J + Logback
Container	Docker
PACS	Orthanc or dcm4chee
File Storage	Object Storage
API Format	JSON


4. Root Package
com.hms

Structure:
com.hms
├── auth
├── company
├── organization
├── branch
├── subscription
├── user
├── rbac
├── patient
├── doctor
├── appointment
├── opd
├── clinical
├── ipd
├── laboratory
├── radiology
├── dicom
├── patientbilling
├── saasbilling
├── notification
├── patientportal
├── document
├── audit
├── master
└── common

5. Standard Module Structure
Every module should follow:
module/
├── controller/
├── service/
├── repository/
├── dto/
├── mapper/
└── entity/

Example:
patient/
├── controller/
│   └── PatientController
├── service/
│   └── PatientService
├── repository/
│   └── PatientRepository
├── dto/
│   ├── CreatePatientRequest
│   ├── UpdatePatientRequest
│   └── PatientResponse
├── mapper/
│   └── PatientMapper
└── entity/
    └── Patient

6. Common Package
common/
├── config/
├── exception/
├── response/
├── security/
├── validation/
├── audit/
├── tenant/
├── pagination/
├── util/
└── enums/

Important common components:
TenantContext
AuthorizationService
AuditService
GlobalExceptionHandler
ApiResponse
PageResponse
RequestIdFilter
SecurityConfig
JwtService

7. Tenant Context
Every authenticated request must establish:
companyId
organizationId
branchId
userId

Example:
TenantContext
 ├── companyId
 ├── organizationId
 ├── branchId
 └── userId

TenantContext must never be trusted directly from frontend input.
Backend must derive and validate it from:
- authenticated user
- user's organization
- user's branch access
- selected branch
- role/permission
8. Multi-Tenant Security
The system must enforce:
Company
   ↓
Organization
   ↓
Branch
   ↓
User

Hospital A must never access Hospital B data.
Example:
Hospital A
 ├── Branch A1
 └── Branch A2

Hospital B
 ├── Branch B1
 └── Branch B2

Hospital A user requesting Hospital B patient:
403 FORBIDDEN

or, where appropriate:
404 NOT_FOUND

The system must never leak whether unauthorized resources exist.
9. Security Authorization Formula
Every protected business operation follows:
ALLOW =
Authentication
AND Organization Match
AND Branch Access
AND Role Active
AND Permission Granted
AND Feature Enabled
AND Resource Ownership
AND Business Rule

No single role check is sufficient.
10. Authentication
Authentication endpoints:
POST /api/v1/auth/login
POST /api/v1/auth/refresh
POST /api/v1/auth/logout
POST /api/v1/auth/change-password

Login flow:
Email + Password
       ↓
Find User
       ↓
Check User Status
       ↓
Validate Password
       ↓
Check Lockout
       ↓
Load Roles
       ↓
Load Permissions
       ↓
Load Branch Access
       ↓
Load Subscription Context
       ↓
Generate Access Token
       ↓
Generate Refresh Token
       ↓
Create Login Audit

11. Password Security
Passwords must:
- never be stored in plain text
- never appear in logs
- never appear in API responses
- never be stored in users
- be stored in user_credentials
Recommended password hashing:
Argon2id

or an appropriately configured strong adaptive password hash supported by the chosen Spring Security setup.
12. JWT
Access token should contain only required claims.
Example conceptual claims:
sub
userId
organizationId
branchId
roles
tokenVersion
iat
exp

Do not put sensitive clinical information inside JWT.
Access tokens should be short-lived.
Refresh tokens should:
- be stored hashed
- support revocation
- have expiry
- be audited
- not be stored in plain text
13. RBAC
Roles:
SUPER_ADMIN
COMPANY_ADMIN
HOSPITAL_OWNER
HOSPITAL_ADMIN
DOCTOR
RECEPTIONIST
LAB_TECHNICIAN
RADIOLOGIST
BILLING_STAFF
PATIENT

Patient portal identity is separate from internal hospital staff identity.
14. Permission Architecture
Permissions are granular.
Examples:
PATIENT_VIEW
PATIENT_CREATE
PATIENT_UPDATE

APPOINTMENT_VIEW
APPOINTMENT_CREATE
APPOINTMENT_CANCEL

OPD_VIEW
OPD_CREATE

CONSULTATION_CREATE
CONSULTATION_COMPLETE
CONSULTATION_AMEND

LAB_RESULT_ENTER
LAB_RESULT_VERIFY
LAB_RESULT_FINALIZE
LAB_RESULT_AMEND

RADIOLOGY_REPORT_FINALIZE
RADIOLOGY_REPORT_AMEND

PATIENT_BILL_CREATE
PATIENT_PAYMENT_CREATE
PATIENT_REFUND_CREATE

USER_CREATE
USER_DISABLE

ROLE_ASSIGN
ROLE_REMOVE

AUDIT_VIEW
REPORT_EXPORT

15. High-Risk Permissions
High-risk operations require dedicated permissions.
Examples:
REFUND
WRITE_OFF
CLINICAL_AMEND
LAB_FINALIZE
LAB_AMEND
RADIOLOGY_FINALIZE
RADIOLOGY_AMEND
ROLE_ASSIGN
ROLE_REMOVE
USER_DISABLE
AUDIT_EXPORT
DATA_EXPORT

16. Subscription Feature Enforcement
Flow:
Plan
 ↓
Features
 ↓
Subscription
 ↓
Branch
 ↓
Feature Access
 ↓
API Operation

Backend must enforce subscription features.
Frontend hiding a menu is not security.
Example:
if feature LAB_ENABLED
    allow lab operation
else
    reject

17. Subscription States
Allowed states:
TRIAL
ACTIVE
PAUSED
EXPIRED
CANCELLED

General rule:
TRIAL  → ACTIVE
ACTIVE → PAUSED
ACTIVE → EXPIRED
ACTIVE → CANCELLED

PAUSED → ACTIVE
PAUSED → EXPIRED
PAUSED → CANCELLED

EXPIRED and CANCELLED are terminal. Renewal after EXPIRED creates a new subscription according to business rules; it does not reactivate the expired subscription.

Invalid transitions return:
409 INVALID_STATE_TRANSITION

18. Patient Module
Patient is organization-level.
Patient is NOT branch-level.
This allows:
Patient
   ↓
Branch A visit
   ↓
Branch B visit
   ↓
Branch C visit

Patient has:
UHID
organizationId
demographics
contacts
identifiers
consents

UHID must be unique within organization.
19. Patient Registration
Flow:
Search Patient
     ↓
Existing?
 ┌───┴───┐
Yes      No
 ↓        ↓
Reuse    Create
UHID     Patient

Before creating a new patient, duplicate detection should be performed.
Patient should normally be archived/inactivated rather than physically deleted.
20. Doctor Module
Doctor architecture:
User
 ↓
Doctor Profile
 ↓
Branch
 ↓
Department
 ↓
Schedule
 ↓
Fees

Doctor data must include professional information separately from authentication data.
21. Appointment Module
Appointment must check:
Doctor
Branch
Department
Appointment Type
Schedule
Leave
Blocked Slot
Holiday
Existing Appointment

Appointment flow:
BOOKED
 ↓
CONFIRMED
 ↓
CHECKED_IN
 ↓
WAITING
 ↓
IN_CONSULTATION
 ↓
COMPLETED

Cancellation and no-show are controlled state transitions.
Appointment concurrency must be handled safely.
Two users must not be able to successfully book the same slot when the business rule disallows it.
22. OPD Module
Appointment and OPD visit are different concepts.
Appointment
   ↓
Check-in
   ↓
OPD Visit

Walk-in:
Walk-in
 ↓
OPD Visit

Appointment ID may therefore be null for walk-ins.
23. OPD Flow
Patient
 ↓
Check-in
 ↓
OPD Visit
 ↓
Vitals
 ↓
Queue
 ↓
Doctor Consultation
 ↓
Diagnosis
 ↓
Prescription
 ↓
Lab/Radiology
 ↓
Follow-up / IPD / Completion

24. Consultation
Consultation lifecycle:
DRAFT
 ↓
COMPLETED
 ↓
AMENDED

Completed clinical records must not simply be overwritten.
Corrections should use controlled amendment/addendum logic.
25. Clinical Notes
Clinical notes should support:
DRAFT
FINAL
AMENDED

Historical versions must remain auditable.
26. Diagnosis
Master diagnosis:
diagnosis_masters

Actual patient diagnosis:
diagnoses

Actual diagnosis must retain historical snapshots such as:
code
name

so master-data changes do not alter historical clinical records.
27. Prescription
Structure:
Prescription
      ↓
Prescription Items

Prescription lifecycle:
DRAFT
 ↓
ACTIVE
 ↓
COMPLETED

Cancellation must follow allowed state transitions.
28. IPD Module
IPD flow:
Admission
 ↓
Ward
 ↓
Room
 ↓
Bed
 ↓
Bed Assignment
 ↓
Admission Doctors
 ↓
Treatment
 ↓
Discharge

Bed transfer:
Old Bed Assignment
       ↓
RELEASED

New Bed Assignment
       ↓
ACTIVE

Do not modify old assignment into the new bed.
29. Bed Concurrency
Backend must guarantee:
One active bed
    ↓
One active assignment

The same bed must not be simultaneously assigned to two admissions.
Database constraints + transactional locking should be used.
30. Laboratory Module
Flow:
Lab Order
 ↓
Lab Order Items
 ↓
Sample
 ↓
Collection
 ↓
Receiving
 ↓
Processing
 ↓
Result
 ↓
Verification
 ↓
Finalization
 ↓
Lab Report

Sample rejection must preserve the rejected sample.
Recollection creates a new sample.
31. Lab Result Lifecycle
RESULT_ENTERED
 ↓
VERIFIED
 ↓
FINALIZED
 ↓
AMENDED

Finalized results must not be silently overwritten.
Amendments must be auditable.
32. Radiology Module
Flow:
Radiology Order
 ↓
Scheduling
 ↓
Study
 ↓
PACS / DICOM
 ↓
Radiologist
 ↓
Report
 ↓
Finalization

Radiology order and DICOM Study UID are different concepts.
33. DICOM/PACS Integration
HMS backend stores DICOM metadata/reference.
Actual image files remain in PACS.
Architecture:
HMS
 ↓
PacsClient
 ↓
Orthanc / dcm4chee
 ↓
DICOM Storage

Interfaces:
PacsClient
├── createStudyReference()
├── getStudy()
├── getSeries()
├── getInstance()
├── getViewerUrl()
└── healthCheck()

Actual implementation may differ depending on selected PACS.
34. DICOM UID Mapping
Radiology Order
      ↓
Accession Number
      ↓
Study Instance UID
      ↓
Series Instance UID
      ↓
SOP Instance UID

These identifiers must not be mixed.
35. Patient Billing
Patient billing is completely separate from SaaS billing.
Flow:
Service
 ↓
Patient Charge
 ↓
Patient Bill
 ↓
Bill Items
 ↓
Discount
 ↓
Tax
 ↓
Payment
 ↓
Receipt

Calculation:
Gross
 ↓
Discount
 ↓
Taxable Amount
 ↓
Tax
 ↓
Round-off
 ↓
Grand Total

Server calculates all amounts.
Frontend totals are never trusted.
36. Patient Payment
Business payment:
patient_payments

Technical gateway attempt:
patient_payment_transactions

One payment may have multiple technical attempts.
Retry must create a new transaction.
37. Patient Refund
Refund flow:
REQUESTED
 ↓
APPROVED
 ↓
PROCESSED

Maximum refundable amount:
Successful Paid Amount
-
Already Refunded Amount

Refunds must be permission-controlled and audited.
38. SaaS Billing
SaaS billing is separate:
SaaS Invoice
 ↓
SaaS Invoice Items
 ↓
Discount/Coupon
 ↓
SaaS Tax
 ↓
SaaS Payment
 ↓
SaaS Receipt

SaaS Billing access is restricted to SUPER_ADMIN and COMPANY_ADMIN only; hospital roles and PATIENT have no access.

Never mix:
patient billing

with:
SaaS billing

39. Notification Architecture
Notification must not block the primary business transaction.
Flow:
Business Event
 ↓
Notification Decision
 ↓
Template
 ↓
Notification
 ↓
Queue
 ↓
Provider
 ↓
Notification Log

Example:
Appointment Created
 ↓
SMS Notification
 ↓
Email Notification

If SMS fails, appointment creation must not rollback.
40. Document Management
Document flow:
Business Record Finalized
 ↓
Generate PDF
 ↓
Object Storage
 ↓
Document Record
 ↓
Document Version
 ↓
Access Control
 ↓
Portal

Database stores metadata.
Actual file is stored in object/file storage.
File keys must be generated by the server.
41. Patient Portal
Patient portal must use separate identity tables:
patient_portal_accounts
patient_portal_credentials
patient_portal_sessions

Patient can access only their own resources.
Examples:
My Profile
My Appointments
My Visits
My Prescriptions
My Lab Reports
My Radiology Reports
My DICOM
My Discharge Documents
My Bills
My Payments
My Receipts
My Documents
My Notifications

42. Audit System
Sensitive operations must create audit logs.
Audit should capture:
organization
branch
user
patient
action
module
entityType
entityId
oldValue
newValue
IP
userAgent
requestId
timestamp

Audit log should be append-only.
Examples:
Patient created
Patient updated
Patient viewed
Clinical record amended
Lab result finalized
Radiology report finalized
Refund processed
Role assigned
User disabled
Data exported

43. API Standards
Base URL:
/api/v1

Success:
{
  "success": true,
  "data": {},
  "message": "Operation successful",
  "timestamp": "...",
  "requestId": "..."
}

Error:
{
  "success": false,
  "error": {
    "code": "PATIENT_NOT_FOUND",
    "message": "Patient not found",
    "details": []
  },
  "timestamp": "...",
  "requestId": "..."
}

44. HTTP Status Codes
Use:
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

45. Validation
All request DTOs must use Bean Validation.
Examples:
@NotNull
@NotBlank
@Email
@Size
@Pattern
@Positive
@PositiveOrZero

Business validation belongs in service/domain logic.
46. DTO Rule
Never expose JPA entities directly from controllers.
Use:
Request DTO
 ↓
Service
 ↓
Entity
 ↓
Mapper
 ↓
Response DTO

47. Pagination
Default:
pageSize = 20

Maximum:
pageSize = 100

Large datasets must always use pagination.
48. Date and Time
API date:
YYYY-MM-DD

Date-time:
ISO-8601

Backend should normalize timestamps to UTC where appropriate.
Branch/hospital timezone must be used for business date/time interpretation.
49. Money
Money must use:
BigDecimal

Never use floating-point types for financial calculations.
Server calculates:
subtotal
discount
tax
rounding
grand total
balance

50. Idempotency
Idempotency should be supported for operations such as:
Payment
Refund
Webhook processing
Important creation operations

Use:
Idempotency-Key

where applicable.
Duplicate requests must not create duplicate financial/business records.
51. Global Exception Handling
All exceptions should pass through:
GlobalExceptionHandler

Expected categories:
ValidationException
AuthenticationException
AuthorizationException
ResourceNotFoundException
ConflictException
InvalidStateTransitionException
BusinessRuleException
ExternalServiceException

Internal stack traces must not be exposed to clients.
52. Request ID
Every request should have:
X-Request-Id

If client sends one, validate and propagate it.
Otherwise backend generates one.
Request ID must be included in:
- logs
- error responses
- audit where applicable
- tracing
53. Transaction Management
Critical business operations must be transactional.
Examples:
Patient registration
Appointment booking
OPD creation
Admission + bed assignment
Discharge + bed release
Bill creation
Payment processing
Refund processing
Subscription activation

Notifications should generally happen asynchronously after successful commit.
54. Concurrency Control
Important concurrency areas:
Appointment slots
Number sequences
Beds
Payments
Refunds
Inventory-independent billing operations
Subscription state
Webhook processing

Use appropriate combination of:
Database constraints
Unique indexes
Optimistic locking
Pessimistic locking
Transactions
Idempotency

Never rely only on Java-level checks.
55. Numbering
Patient UHID, appointment numbers, OPD numbers, invoice numbers, accession numbers etc. must not use:
MAX(number) + 1

Use:
numbering_sequences

with concurrency-safe transaction logic.
56. Background Jobs
Background jobs may handle:
Notifications
Report generation
PDF generation
Large exports
PACS synchronization
Webhook retries
Subscription expiry checks
Invoice reminders
Cleanup
Audit processing where appropriate

Every background job must preserve tenant context:
companyId
organizationId
branchId

57. Redis
Redis may be used for:
Caching
Rate limiting
Temporary tokens
Feature cache
Session-related temporary state
Distributed locks where appropriate

Redis must never become the authoritative source for permanent business data.
58. File Storage
Object storage should contain:
documents
reports
generated PDFs
other approved files

Database stores:
document metadata
storage key
version
content type
size
checksum
visibility

Do not expose unrestricted permanent public URLs.
Use controlled short-lived access URLs where applicable.
59. PACS Security
PACS should not be publicly exposed without appropriate security controls.
Backend should enforce:
HMS authentication
+
HMS authorization
+
PACS authorization

DICOM access must be audited where appropriate.
60. Logging Rules
Never log:
password
JWT
refresh token
OTP
CVV
payment secrets
PACS credentials
database passwords
API secrets

Logs should include:
timestamp
level
requestId
userId
organizationId
branchId
operation
duration
result
error code

61. API Security
Apply:
HTTPS
JWT validation
RBAC
Tenant isolation
Rate limiting
Input validation
Output filtering
CORS policy
CSRF strategy where applicable
Security headers
Secret management

62. Rate Limiting
Apply stricter limits to:
Login
OTP
Password reset
Patient portal authentication
Payment APIs
Public APIs
Expensive reports
Exports

63. Backend Testing
Every module must contain:
Unit Tests
Service
Business Rules
Validators
State Transitions
Calculations

Integration Tests
Controller
Database
Security
Repositories
Transactions

End-to-End Tests
Login
Patient Registration
Appointment
OPD
Lab
Radiology
Billing
Portal
Subscription

64. Testcontainers
Integration testing should use real service containers where practical:
PostgreSQL
Redis
PACS mock/test environment

Do not rely only on mocked databases.
65. Flyway
Database schema must be managed through Flyway.
Example:
V1__initial_schema.sql
V2__add_patient_indexes.sql
V3__add_appointment_constraints.sql

Production database must not be manually modified.
Every schema change requires a migration.
66. Backend Development Order
Implementation order:
1. Project Foundation
2. Common Infrastructure
3. Database/Flyway
4. Authentication
5. Organization
6. Branch
7. RBAC
8. Subscription
9. User
10. Patient
11. Doctor
12. Appointment
13. OPD
14. Clinical
15. IPD
16. Laboratory
17. Radiology
18. DICOM/PACS
19. Patient Billing
20. SaaS Billing
21. Notification
22. Patient Portal
23. Documents
24. Audit
25. Reports
26. Testing
27. Production Hardening

67. Backend Definition of Done
A module is complete only when:
Entity
✓

Repository
✓

DTO
✓

Mapper
✓

Service
✓

Controller
✓

Validation
✓

Authorization
✓

Tenant isolation
✓

Business rules
✓

State transitions
✓

Audit
✓

Exception handling
✓

Pagination where required
✓

Database constraints
✓

Indexes
✓

Unit tests
✓

Integration tests
✓

API documentation
✓

68. Final Backend Rule
Cursor must not implement the entire HMS in one uncontrolled generation.
Implementation must follow:
Specification
 ↓
Module
 ↓
Database Migration
 ↓
Entity
 ↓
Repository
 ↓
DTO
 ↓
Service
 ↓
Authorization
 ↓
Controller
 ↓
Tests
 ↓
Verification
 ↓
Next Module

Each module must be tested before moving to the next module.
FINAL BACKEND VERDICT
The HMS backend will be a:
Secure, multi-tenant, modular Spring Boot monolith with PostgreSQL, strict RBAC, branch-level subscription enforcement, transactional business operations, auditability, PACS/DICOM integration, separate patient/SaaS billing, asynchronous notifications, and production-grade testing.
Document #3 complete.
Next document is #4 — Complete API Specification, jisme hum har major module ke exact REST endpoints, request, response, permissions, HTTP methods aur error codes define karenge.