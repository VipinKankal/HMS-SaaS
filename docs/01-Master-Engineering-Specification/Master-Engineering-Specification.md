DOCUMENT 01 — HMS SaaS MASTER ENGINEERING SPECIFICATION
Version: 1.0
Status: FINAL / MASTER AUTHORITY
Product: Hospital Management System SaaS
Architecture: Multi-Tenant Modular Monolith
Backend: Java + Spring Boot
Database: PostgreSQL 14+
ORM: Spring Data JPA / Hibernate
Migration: Flyway  
1. DOCUMENT AUTHORITY
This document is the Master Engineering Specification for the HMS SaaS project.
It defines the overall product architecture, business model, modules, security principles, database architecture, workflows, APIs, frontend principles, integrations, testing, deployment, and implementation rules.
Authority Rule
The HMS project must follow this priority:
1. Document 01 – Master Engineering Specification
2. Document 02 – Database Specification – 103 Tables
3. Document 03 – Backend Specification
4. Document 04 – API Specification
5. Document 05 – Frontend/UI Specification
6. Document 06 – Business Workflow Specification
7. Document 07 – Security & RBAC Specification
8. Document 08 – Testing, DevOps & Production Specification
If a conflict exists, the higher-priority document wins unless the higher-level document explicitly delegates detailed implementation to a lower-level document.
Critical Rule
Cursor must not invent architecture, tables, modules, roles, workflows, billing rules, security rules, or business logic that contradicts this specification.
If implementation requires a decision that is not defined, it must be identified as an OPEN DECISION rather than silently inventing one.
2. PRODUCT OBJECTIVE
The product is a production-grade Hospital Management System SaaS that allows multiple hospitals/organizations to use the same SaaS platform while maintaining strict tenant isolation.
The system must support:
- Single-branch hospitals
- Multi-branch hospitals
- Hospital owners
- Hospital administrators
- Doctors
- Receptionists
- Laboratory technicians
- Radiologists
- Billing staff
- Patients through a separate patient portal
- SaaS company administrators
- SaaS subscriptions
- Patient billing
- SaaS billing
- OPD
- IPD
- Laboratory
- Radiology
- DICOM/PACS integration
- Documents
- Notifications
- Audit logging
- Reporting
- Role-based access control
3. BUSINESS MODEL
The hierarchy is:
SaaS Company
      │
      ├── Organization / Hospital
      │       │
      │       ├── Branch 1
      │       ├── Branch 2
      │       └── Branch N
      │
      └── Plans / Features / Subscriptions

Terminology
Term	Meaning
Company	SaaS provider
Organization	Hospital/customer tenant
Branch	Physical hospital location
User	Internal hospital/SaaS staff identity
Patient	Hospital patient
Patient Portal Account	Patient-facing login identity
Plan	SaaS subscription plan
Feature	SaaS capability
Subscription	Branch-level SaaS entitlement
Patient Billing	Hospital → Patient
SaaS Billing	SaaS Company → Hospital


4. MULTI-TENANCY MODEL
The application is multi-tenant.
Primary tenant hierarchy:
Company
   ↓
Organization
   ↓
Branch
   ↓
Departments / Users / Operations

Organization isolation
Hospital A must never access:
- Hospital B patients
- Hospital B appointments
- Hospital B bills
- Hospital B doctors
- Hospital B laboratory records
- Hospital B radiology records
- Hospital B DICOM studies
- Hospital B documents
- Hospital B audit records
This must be enforced by the backend.
Frontend hiding is not security.
5. SINGLE-BRANCH AND MULTI-BRANCH SUPPORT
The same architecture supports both.
Single-branch hospital
Organization
   │
   └── Branch

Multi-branch hospital
Organization
   │
   ├── Branch A
   ├── Branch B
   ├── Branch C
   └── Branch D

A user may have access to:
- one branch
- multiple branches
- organization-level operations
depending on role and authorization.
6. SUBSCRIPTION MODEL
Subscription is branch-level.
Example:
Hospital ABC
│
├── Branch Pune
│      └── ACTIVE Subscription
│
└── Branch Mumbai
       └── TRIAL Subscription

Therefore subscription access must be evaluated for the relevant branch.
Subscription states
TRIAL
  ↓
ACTIVE
  ↓
PAUSED
  ↓
ACTIVE / EXPIRED / CANCELLED

ACTIVE
  ↓
EXPIRED

CANCELLED is terminal; renewal or reactivation requires a new subscription.
7. FEATURE MODEL
Feature hierarchy:
Plan
 ↓
Features
 ↓
Branch Subscription
 ↓
Feature Access
 ↓
API / Service / UI / Background Job

Example:
PLAN_PRO
   │
   ├── OPD
   ├── IPD
   ├── LAB
   ├── RADIOLOGY
   ├── DICOM
   └── REPORTING

Feature access must be enforced server-side.
8. TECHNOLOGY STACK
Backend
- Java
- Spring Boot
- Spring Web
- Spring Data JPA
- Hibernate
- Spring Security
- Jakarta Validation
- Flyway
- OpenAPI/Swagger
- JUnit
- Mockito
- Testcontainers
Database
- PostgreSQL 14+
Infrastructure
- Redis
- Queue / background workers
- Object/File Storage
- PACS
DICOM/PACS
Preferred integration options:
- Orthanc
- dcm4chee
The HMS application must interact with PACS through an abstraction such as:
PacsClient
    │
    ├── OrthancClient
    └── Dcm4cheeClient

9. ARCHITECTURAL STYLE
The initial architecture is a:
Modular Monolith
One Spring Boot application contains clearly separated business modules.
External infrastructure:
                 ┌───────────────┐
                 │   Frontend    │
                 └───────┬───────┘
                         │
                         ▼
                 ┌───────────────┐
                 │ Spring Boot   │
                 │ HMS Backend   │
                 └───────┬───────┘
                         │
       ┌─────────────────┼─────────────────┐
       ▼                 ▼                 ▼
 PostgreSQL           Redis             Queue
       │                                   │
       │                                   ▼
       │                             Background Jobs
       │
       ├────────────── Object Storage
       │
       └────────────── PACS

The architecture must allow future extraction of modules into microservices if required.
10. BACKEND MODULES
Root package:
com.hms

Modules:
auth
company
organization
branch
subscription
user
rbac
patient
doctor
appointment
opd
clinical
ipd
laboratory
radiology
dicom
patientbilling
saasbilling
notification
patientportal
document
audit
master
common

11. MODULE STRUCTURE
Each module should normally follow:
module/
├── controller/
├── service/
├── repository/
├── dto/
├── mapper/
└── entity/

Common infrastructure:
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

12. DATABASE ARCHITECTURE
The system has exactly 103 canonical tables.
These tables are authoritative and must not be silently renamed, removed, merged, split, or duplicated.
103 Tables
SaaS / Tenant
1. companies
2. organizations
3. branches
4. plans
5. features
6. plan_features
7. subscriptions
Authentication / Users / RBAC
8. users
9. user_credentials
10. refresh_tokens
11. login_audit_logs
12. roles
13. permissions
14. role_permissions
15. user_roles
16. user_branches
17. user_departments
Hospital Configuration
18. departments
19. hospital_settings
20. branch_settings
21. holidays
Patients
22. patients
23. gender_masters
24. blood_group_masters
25. patient_contacts
26. patient_identifiers
Doctors
27. doctor_profiles
28. doctor_fees
29. doctor_schedules
30. doctor_leaves
31. doctor_blocked_slots
Appointments / OPD
32. appointment_types
33. appointments
34. opd_visits
35. visit_types
36. numbering_sequences
Clinical
37. consultations
38. clinical_notes
39. diagnosis_masters
40. diagnoses
41. prescriptions
42. prescription_items
43. patient_vitals
44. patient_consents
IPD
45. admission_types
46. admissions
47. wards
48. rooms
49. beds
50. bed_assignments
51. admission_doctors
52. discharges
Laboratory
53. sample_types
54. lab_test_masters
55. lab_orders
56. lab_order_items
57. lab_samples
58. lab_results
59. lab_result_values
60. lab_reports
Radiology / DICOM
61. modality_types
62. radiology_modalities
63. radiology_procedure_categories
64. radiology_procedures
65. radiology_orders
66. radiology_studies
67. radiology_reports
68. dicom_studies
69. dicom_series
70. dicom_instances
Patient Billing
71. patient_charges
72. patient_bills
73. patient_bill_items
74. patient_discounts
75. patient_tax_records
76. patient_adjustments
77. payment_methods
78. patient_payments
79. patient_payment_transactions
80. refund_methods
81. patient_refunds
82. patient_receipts
SaaS Billing
83. saas_invoices
84. saas_invoice_items
85. saas_discounts
86. saas_coupons
87. saas_coupon_usages
88. saas_tax_records
89. saas_payments
90. saas_payment_transactions
91. saas_refunds
92. saas_receipts
Notifications
93. notification_templates
94. notifications
95. notification_logs
Patient Portal
96. patient_portal_accounts
97. patient_portal_credentials
98. patient_portal_sessions
Documents / Audit / Masters
99. document_types
100. documents
101. document_versions
102. audit_logs
103. service_masters
Document 02 will define every table at column-by-column engineering level.
13. PATIENT OWNERSHIP MODEL
Patients belong to the organization, not to a branch.
Example:
Organization Hospital ABC

Patient P001

Visit:
Branch A → 2026-01-01

Visit:
Branch B → 2026-02-10

Visit:
Branch A → 2026-03-20

The patient keeps the same organization-level identity.
UHID must be unique within the organization.
14. PATIENT REGISTRATION RULE
Before creating a new patient:
Search existing patient
       ↓
Found?
 ├── YES → use existing patient
 │
 └── NO → create patient

Duplicate patients must be controlled.
Patient deletion should generally be avoided.
Use:
- archive
- inactive
- controlled merge
where appropriate.
15. DOCTOR MODEL
Doctor is an internal user with a professional profile.
Relationship:
User
 ↓
DOCTOR Role
 ↓
Doctor Profile
 ↓
Branch / Department
 ↓
Schedule
 ↓
Fees

Doctor data is distributed across:
- users
- doctor_profiles
- doctor_fees
- doctor_schedules
- doctor_leaves
- doctor_blocked_slots
16. APPOINTMENT MODEL
Appointment and OPD visit are different concepts.
Appointment
Represents scheduled intent.
OPD Visit
Represents actual patient encounter.
Example:
Appointment
    ↓
CHECKED_IN
    ↓
OPD Visit
    ↓
Consultation

Walk-in:
Walk-in
   ↓
OPD Visit

Therefore appointment_id may be NULL for walk-in visits.
17. APPOINTMENT VALIDATION
Before creating an appointment:
1. Patient exists
2. Doctor exists
3. Doctor belongs to organization
4. Doctor has branch access
5. Doctor schedule allows time
6. Doctor is not on leave
7. Slot is not blocked
8. Branch is active
9. Subscription allows appointment feature
10. Existing conflicting appointment does not exist
Appointment booking must be concurrency-safe.
18. NUMBERING
Hospital numbers such as:
- UHID
- OPD number
- IPD number
- Lab accession number
- Radiology accession number
- Receipt number
must use numbering_sequences.
Never use:
MAX(number) + 1

because it is unsafe under concurrency.
19. OPD FLOW
Canonical OPD flow:
Patient
   ↓
Registration / Existing Patient
   ↓
Appointment or Walk-in
   ↓
Check-in
   ↓
OPD Visit
   ↓
Waiting
   ↓
Vitals
   ↓
Doctor Consultation
   ↓
Diagnosis
   ↓
Prescription
   ↓
Lab / Radiology if required
   ↓
Follow-up / Admission / Complete

20. CLINICAL RECORD RULES
Clinical information must be auditable.
Important clinical records:
- consultation
- clinical notes
- diagnoses
- prescriptions
- vitals
- consents
Finalized clinical records must not be silently overwritten.
Corrections should use amendment/version mechanisms.
21. IPD FLOW
Admission Request
      ↓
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
Charges
      ↓
Discharge
      ↓
Bed Released

Transfer:
Old Bed
   ↓
Release Assignment
   ↓
New Bed
   ↓
Create New Assignment

There must not be two active assignments for the same admission.
22. LABORATORY FLOW
Lab Order
   ↓
Lab Order Items
   ↓
Sample Required
   ↓
Sample Collection
   ↓
Barcode / Sample ID
   ↓
Lab Receiving
   ↓
Processing
   ↓
Result Entry
   ↓
Verification
   ↓
Finalization
   ↓
Lab Report
   ↓
Patient Portal / Document

Rejected sample must remain in history.
Recollection creates a new sample.
Final results must not be silently overwritten.
23. RADIOLOGY FLOW
Radiology Order
      ↓
Scheduling
      ↓
Radiology Study
      ↓
Imaging
      ↓
PACS
      ↓
DICOM Study
      ↓
DICOM Series
      ↓
DICOM Instances
      ↓
Radiologist Report
      ↓
Finalized Report
      ↓
Patient Portal / Viewer

24. DICOM ARCHITECTURE
Actual DICOM image files must not be stored directly inside PostgreSQL.
PostgreSQL stores metadata and references.
Actual imaging data is stored in PACS.
Architecture:
HMS
 │
 ├── Radiology Order
 │
 ├── Radiology Study
 │
 └── DICOM Metadata
          │
          ▼
        PACS
          │
     ┌────┴────┐
     ▼         ▼
  Series    Instances

UID hierarchy
Radiology Order
      ↓
Accession Number
      ↓
Study Instance UID
      ↓
Series Instance UID
      ↓
SOP Instance UID

Accession number and DICOM Study Instance UID are different identifiers.
25. PACS SECURITY
PACS must not be exposed as an unrestricted public resource.
The user must first be authorized by HMS.
Conceptually:
User
 ↓
HMS Authentication
 ↓
HMS Authorization
 ↓
Patient / Study Ownership
 ↓
PACS Authorization
 ↓
Controlled Viewer / Access

Sensitive DICOM access should be audited.
26. PATIENT BILLING
Patient billing is:
Hospital → Patient
It is completely separate from SaaS billing.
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
Round-off
   ↓
Grand Total
   ↓
Payment
   ↓
Receipt

Formula:
Gross Amount
      -
Discount
      =
Taxable Amount

Taxable Amount
      +
Tax
      =
Total

Total
      +
/-
Round-off
      =
Grand Total

The server calculates totals.
Client-supplied totals must never be trusted.
27. PATIENT PAYMENT MODEL
Separate:
Payment
Business-level payment record.
Payment Transaction
Technical payment gateway attempt.
Example:
Patient Payment
       │
       ├── Transaction 1 → FAILED
       │
       └── Transaction 2 → SUCCESS

Retry creates a new transaction.
28. PATIENT REFUNDS
Refund cannot exceed:
Successful Paid Amount
-
Already Refunded Amount

Refunds must be permission-controlled and audited.
29. SAAS BILLING
SaaS billing is:
SaaS Company → Hospital/Organization
It is completely separate from patient billing.
Flow:
Subscription
   ↓
SaaS Invoice
   ↓
Invoice Items
   ↓
SaaS Discount
   ↓
Coupon
   ↓
SaaS Tax
   ↓
SaaS Payment
   ↓
Payment Transaction
   ↓
SaaS Receipt

Patient billing tables must never be reused for SaaS billing.
30. TAX SEPARATION
There are separate domains:
Patient Tax
    ↓
patient_tax_records

and
SaaS Tax
    ↓
saas_tax_records

They must not be mixed.
Historical tax values/rates used on financial documents must be preserved.
31. COUPON MODEL
SaaS coupons are promotional rules.
Coupon usage is separately tracked.
SaaS Coupon
    ↓
Coupon Usage
    ↓
SaaS Invoice

Coupon limits must be enforced.
32. NOTIFICATION ARCHITECTURE
Notification must not make the primary business transaction fail.
Flow:
Business Event
      ↓
Notification Decision
      ↓
Template
      ↓
Notification
      ↓
Queue / Provider
      ↓
Notification Log

Example:
Appointment Created
      ↓
SMS/Email/Push decision
      ↓
Notification
      ↓
Provider
      ↓
Delivery Log

If notification fails, appointment creation should normally remain successful.
33. DOCUMENT MANAGEMENT
Generic documents use:
document_types
documents
document_versions

Actual files are stored in object/file storage.
PostgreSQL stores:
- metadata
- ownership
- storage reference
- version
- visibility
- timestamps
Storage keys must be generated by the server.
Sensitive files should use controlled, short-lived access.
34. PATIENT PORTAL
Patient portal is separate from internal staff authentication.
Patient portal can expose authorized patient-owned resources such as:
- profile
- appointments
- visits
- prescriptions
- laboratory reports
- radiology reports
- DICOM viewer access
- discharge documents
- bills
- payments
- receipts
- documents
- notifications
Patient must never access another patient's data.
Patient must not access:
- SaaS billing
- hospital administration
- staff management
- internal audit data
- other patients
- unauthorized clinical data
35. AUTHENTICATION
Internal users:
Email
+
Password

Authentication infrastructure:
- Spring Security
- JWT access token
- Refresh token
- credential management
- login audit
- account lockout
- rate limiting
Passwords must never be stored in plain text.
Refresh tokens should be stored as hashes.
36. TENANT CONTEXT
Every authenticated request should establish a tenant context.
Conceptually:
TenantContext

companyId
organizationId
branchId
userId

Authorization decisions must use this context.
Background jobs must also carry tenant context.
37. SECURITY AUTHORIZATION MODEL
Golden rule:
ALLOW =
Authentication
AND Organization Match
AND Branch Access
AND Role Active
AND Permission Granted
AND Feature Enabled
AND Resource Ownership
AND Business Rule

A role alone does not automatically grant access.
38. RBAC
Core roles:
SUPER_ADMIN
SaaS platform administration.
Does not automatically mean unrestricted clinical access.
COMPANY_ADMIN
Manages:
- organizations
- subscriptions
- SaaS billing
- coupons
- SaaS tax
Does not automatically receive hospital clinical access.

SaaS Billing access is restricted to SUPER_ADMIN and COMPANY_ADMIN only. No hospital role or PATIENT role may access SaaS Billing.
HOSPITAL_OWNER
Hospital business ownership and controlled administration.
HOSPITAL_ADMIN
Hospital operations and administration.
DOCTOR
Clinical work according to assigned permissions and patient relationship.
RECEPTIONIST
Registration, demographics, appointments and check-in.
LAB_TECHNICIAN
Laboratory operations.
RADIOLOGIST
Radiology/DICOM/reporting according to permission.
BILLING_STAFF
Patient billing.
PATIENT
Patient portal identity.
39. PERMISSIONS
Roles contain permissions.
Role
 ↓
Role Permissions
 ↓
Permission

Users can have roles at appropriate organization/branch scope.
Branch access is separate from role assignment.
40. HIGH-RISK OPERATIONS
The following require explicit permissions and strong auditing:
- refunds
- write-offs
- clinical amendments
- lab finalization
- lab amendments
- radiology report finalization
- radiology amendments
- role assignment
- permission changes
- user disabling
- audit/data exports
- sensitive document access
- break-glass access
41. AUDIT LOGGING
Sensitive actions must create audit records.
Audit should capture information such as:
Organization
Branch
User
Patient
Action
Module
Entity Type
Entity ID
Old Value
New Value
IP Address
User Agent
Request ID
Timestamp

Audit records are append-only.
Passwords, tokens, secrets and sensitive authentication credentials must not be logged.
42. STATE MACHINES
Business state changes must use valid transitions only.
Appointment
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

Cancellation/no-show are allowed from applicable states.
OPD
REGISTERED
 ↓
WAITING
 ↓
IN_CONSULTATION
 ↓
COMPLETED

Consultation
DRAFT
 ↓
COMPLETED
 ↓
AMENDED

Clinical Notes
DRAFT
 ↓
FINAL
 ↓
AMENDED

Diagnosis
SUSPECTED
 ↓
ACTIVE
 ↓
RESOLVED

Prescription
DRAFT
 ↓
ACTIVE
 ↓
COMPLETED

Cancellation is allowed from appropriate states.
Admission
ADMITTED
 ↕
ON_HOLD
 ↓
DISCHARGED

Bed Assignment
ACTIVE
 ↓
RELEASED

Bed
AVAILABLE
 ↓
RESERVED
 ↓
OCCUPIED
 ↓
AVAILABLE

Maintenance/blocked states are also supported.
Discharge
DRAFT
 ↓
FINALIZED

Finalization releases the active bed assignment.
Lab Order
ORDERED
 ↓
PROCESSING
 ↓
COMPLETED

Lab Result
RESULT_ENTERED
 ↓
VERIFIED
 ↓
FINALIZED
 ↓
AMENDED

Lab Report
DRAFT
 ↓
VERIFIED
 ↓
FINALIZED
 ↓
AMENDED

Radiology Order
ORDERED
 ↓
SCHEDULED
 ↓
IN_PROGRESS
 ↓
COMPLETED

Radiology Study
SCHEDULED
 ↓
IN_PROGRESS
 ↓
COMPLETED
 ↓
REPORTED

Radiology Report
DRAFT
 ↓
PRELIMINARY
 ↓
FINALIZED
 ↓
AMENDED

Patient Bill
DRAFT
 ↓
ISSUED
 ↓
PARTIALLY_PAID
 ↓
PAID

Patient Payment
PENDING
 ↓
SUCCESS

Alternative:
PENDING → FAILED
PENDING → CANCELLED
SUCCESS → REFUNDED

Payment Transaction
INITIATED
 ↓
PROCESSING
 ↓
SUCCESS / FAILED

Retry creates a new transaction.
Patient Refund
REQUESTED
 ↓
APPROVED
 ↓
PROCESSED

SaaS Invoice
DRAFT
 ↓
ISSUED
 ↓
PARTIALLY_PAID
 ↓
PAID

Overdue:
ISSUED → OVERDUE

SaaS Subscription
TRIAL → ACTIVE
ACTIVE → PAUSED
ACTIVE → EXPIRED
ACTIVE → CANCELLED

PAUSED → ACTIVE
PAUSED → EXPIRED
PAUSED → CANCELLED

EXPIRED is terminal. Renewal must create a new subscription according to business rules; an expired subscription is not reactivated. CANCELLED is terminal.
43. INVALID STATE TRANSITIONS
Invalid state transition must return:
HTTP 409

with error code:
INVALID_STATE_TRANSITION

State changes must be audited where appropriate.
44. API ARCHITECTURE
Base path:
/api/v1

Representative domains:
/api/v1/auth
/api/v1/me
/api/v1/organizations
/api/v1/branches
/api/v1/users
/api/v1/roles
/api/v1/permissions
/api/v1/patients
/api/v1/doctors
/api/v1/appointments
/api/v1/opd
/api/v1/consultations
/api/v1/diagnoses
/api/v1/prescriptions
/api/v1/admissions
/api/v1/wards
/api/v1/rooms
/api/v1/beds
/api/v1/lab
/api/v1/radiology
/api/v1/dicom
/api/v1/patient-billing
/api/v1/saas-billing
/api/v1/subscriptions
/api/v1/notifications
/api/v1/documents
/api/v1/patient-portal
/api/v1/audit

Complete endpoint specification belongs to Document 04.
45. STANDARD API RESPONSE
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

46. HTTP STATUS CODES
Use appropriately:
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

47. API CONVENTIONS
IDs:
UUID

Dates:
YYYY-MM-DD

Date/time:
Use timezone-aware ISO-8601 values.
Internal normalization should use UTC where appropriate.
Money:
BigDecimal

Enums:
UPPERCASE

APIs should generally exchange IDs rather than unnecessarily huge nested objects.
JPA entities must not be returned directly from controllers.
Use DTOs.
48. IDEMPOTENCY
Idempotency should be supported for operations where duplicate execution could create financial or business problems.
Examples:
- payment creation
- payment confirmation
- refunds
- important external callbacks
- selected document operations
- other explicitly identified commands
Use:
Idempotency-Key

where applicable.
49. BILLING SECURITY RULE
The frontend may display calculated totals.
But the backend must independently calculate:
- subtotal
- discounts
- taxable amount
- tax
- round-off
- grand total
- payment eligibility
- refund eligibility
The backend is authoritative.
50. FRONTEND ARCHITECTURE
Frontend must provide:
- authentication
- branch selection
- dashboards
- navigation
- CRUD screens
- workflows
- forms
- tables
- search
- filters
- pagination
- loading states
- empty states
- error states
- permission-denied states
- feature-disabled states
Frontend visibility is only UX.
Backend remains the security boundary.
51. ROLE-BASED DASHBOARDS
Hospital Owner
- patients
- revenue
- appointments
- OPD
- IPD
- outstanding
- branches
- doctors
- reports
Hospital Admin
- appointments
- queues
- IPD census
- beds
- lab
- radiology
- billing
- staff activity
Doctor
- appointments
- patient queue
- patients
- OPD
- consultation
- follow-ups
- pending lab
- pending radiology
Receptionist
- appointments
- waiting queue
- check-ins
- walk-ins
- new patient
- quick appointment
Lab Technician
- pending orders
- samples
- processing
- result entry
- verification
- finalization
- rejected samples
Radiologist
- studies
- DICOM
- reports
- finalization
Billing Staff
Patient billing only.
Patient
Patient portal only.
52. BRANCH SWITCHING
Multi-branch users must be able to select an authorized branch.
Branch switching must update the effective tenant context.
The backend must validate that the user actually has access to the selected branch.
A manipulated branch ID must not grant access.
53. REPORTING
Hospital reports and SaaS reports must remain separate.
Hospital reports
Examples:
- appointments
- OPD
- IPD
- occupancy
- doctors
- patients
- lab
- radiology
- collections
- outstanding
- discounts
- taxes
- refunds
SaaS reports
Examples:
- subscriptions
- SaaS invoices
- SaaS payments
- SaaS outstanding
- coupons
- SaaS refunds
- SaaS taxes
Do not create a misleading combined hospital revenue + SaaS revenue metric.
54. PAGINATION
Default:
20 records

Maximum:
100 records

Large datasets must use pagination.
Search APIs must not return unlimited records.
55. PERFORMANCE TARGETS
Initial engineering targets:
Operation	Target
Simple GET	≤ 300 ms
CRUD	≤ 500 ms
Complex query	≤ 1 sec
Dashboard	≤ 2 sec
Search	≤ 500 ms
Availability check	≤ 1 sec


Heavy reports should be asynchronous.
These are engineering targets and must be validated using load testing.
56. EXPECTED INITIAL CAPACITY
Initial target:
- 1,000+ organizations
- 5,000+ branches
- 50,000+ users
- millions of records
- 1,000+ concurrent active users
Actual limits must be validated through load testing rather than assumed.
57. AVAILABILITY / RECOVERY TARGETS
Target:
99.9% monthly core API availability

Recovery targets:
RPO ≤ 15 minutes
RTO ≤ 2 hours

These targets exclude planned maintenance and certain external dependencies according to the final operational policy.
58. BACKUP
Backups must separately cover:
PostgreSQL
Object/File Storage
PACS
Configuration
Secrets/configuration recovery material

Backup restoration must be tested.
A backup that has never been restored/tested should not be treated as reliable.
59. ENVIRONMENTS
Required environments:
Development
Test
Staging
Production

Production data must not casually be copied into development.
60. FLYWAY
Database schema changes must be managed through Flyway.
Rules:
- versioned migrations
- reviewed migrations
- migration validation
- no manual production schema changes as normal practice
- backward-compatible expand/contract strategy for risky changes
61. TESTING STRATEGY
Testing layers:
Unit Tests
Integration Tests
Repository Tests
Controller/API Tests
Security Tests
Workflow Tests
Database Tests
Concurrency Tests
External Integration Tests
End-to-End Tests
Load Tests
Regression Tests

Testcontainers should be used for realistic PostgreSQL integration testing.
62. CRITICAL TEST AREAS
Special attention must be given to:
- tenant isolation
- branch isolation
- RBAC
- patient ownership
- appointment concurrency
- numbering concurrency
- bed concurrency
- billing calculations
- payment idempotency
- refunds
- subscription enforcement
- DICOM authorization
- document access
- audit logging
- state transitions
63. CI/CD
Recommended workflow:
Feature Branch
      ↓
Pull Request
      ↓
CI
      ↓
Compile
      ↓
Unit Tests
      ↓
Integration Tests
      ↓
Security Checks
      ↓
Code Review
      ↓
Merge
      ↓
Docker Build
      ↓
Staging
      ↓
Smoke Tests
      ↓
Approval
      ↓
Production

64. GIT BRANCHES
Recommended:
main
develop
feature/*
bugfix/*
hotfix/*

Production should be protected.
65. LOGGING
Use:
- SLF4J
- Logback
- structured/request-aware logging where practical
Every request should have a request ID.
Do not log:
- passwords
- access tokens
- refresh tokens
- OTPs
- CVV
- secrets
- PACS credentials
66. MONITORING
Monitor:
Infrastructure
- CPU
- RAM
- disk
- network
Application
- errors
- latency
- throughput
- authentication failures
Database
- connections
- slow queries
- locks
- storage
- replication/backup health where applicable
Queue
- queue depth
- failures
- retry counts
PACS
- availability
- upload failures
- retrieval failures
- synchronization issues
Payments
- gateway failures
- transaction failures
- callback failures
Notifications
- delivery failures
- provider errors
67. RATE LIMITING
Rate limits must protect:
- login
- OTP
- password reset
- patient portal authentication
- payment APIs
- public endpoints
- expensive search/report endpoints
68. ACCOUNT SECURITY
Repeated authentication failures may trigger:
Account Lock

or temporary throttling according to policy.
Inactive users must not authenticate.
Disabled users must not access the application.
69. DATA ACCESS RULE
Every backend data query must be evaluated against the correct tenant and access scope.
Never trust:
organizationId
branchId
patientId
userId

supplied by a client without authorization checks.
70. RESOURCE OWNERSHIP
Authorization should consider relationships.
Example:
Doctor may have:
Doctor
 ↓
Organization
 ↓
Branch
 ↓
Patient Encounter
 ↓
Clinical Record

A doctor cannot simply access every patient because they have the DOCTOR role.
71. BREAK-GLASS ACCESS
Emergency access may be supported through explicit permissions.
Break-glass actions must be:
- explicitly authorized
- strongly audited
- attributable to a user
- associated with the relevant patient/resource
72. EXTERNAL SERVICES
The architecture must isolate external integrations behind interfaces.
Examples:
PacsClient
FileStorageService
NotificationProvider
PaymentGateway

Business modules should not tightly depend on vendor-specific implementation.
73. DICOM EXTERNAL INTERFACE
The DICOM module must support a PACS abstraction.
Example:
PacsClient
├── uploadStudy()
├── getStudy()
├── getSeries()
├── getInstance()
├── searchStudy()
└── generateViewerAccess()

Exact implementation depends on selected PACS.
74. TRANSACTION RULE
Critical business operations should execute inside proper transaction boundaries.
Example:
Admission + bed assignment:
BEGIN
  Create admission
  Reserve/assign bed
  Create doctor assignment
COMMIT

If a critical step fails, the transaction should rollback where appropriate.
External notification should normally happen asynchronously after successful business commit.
75. CONCURRENCY RULES
Concurrency protection is required for:
- appointments
- bed assignment
- numbering sequences
- payments
- refunds
- subscription state
- coupon usage
- other resource allocation operations
Database constraints and transaction isolation/locking must be used where appropriate.
76. SOFT DELETE / ARCHIVING
Important healthcare and financial records should generally not be physically deleted.
Use lifecycle states such as:
- active
- inactive
- archived
- cancelled
- amended
- voided
depending on the domain.
Retention rules must be respected.
77. HISTORICAL SNAPSHOTS
Financial and clinical historical documents must preserve relevant values at the time of the transaction.
Examples:
- service name snapshot
- service price snapshot
- tax rate snapshot
- discount snapshot
- plan price snapshot
- invoice item snapshot
- test name/price snapshot
Historical records must not unexpectedly change because a master record was later edited.
78. MASTER DATA
Master data includes items such as:
- gender
- blood group
- diagnosis
- visit types
- admission types
- sample types
- lab tests
- modality types
- radiology procedures
- services
- payment methods
Masters must be managed with controlled lifecycle rules.
79. FRONTEND ERROR STATES
Every important screen must support:
Loading
Success
Empty
Error
Permission Denied
Feature Disabled
Session Expired
Server Unavailable

Do not show a blank screen when an API fails.
80. SUBSCRIPTION ENFORCEMENT
Feature access must be checked at backend level.
Example:
User requests DICOM
       ↓
Authenticated?
       ↓
Organization valid?
       ↓
Branch access?
       ↓
DICOM permission?
       ↓
DICOM feature enabled?
       ↓
Subscription valid?
       ↓
Resource ownership?
       ↓
ALLOW

81. SUBSCRIPTION STATUS BEHAVIOR
Generally:
TRIAL
Feature access allowed according to trial rules.
ACTIVE
Normal access.
PAUSED
New dependent operations may be blocked according to policy.
EXPIRED
New dependent operations blocked.
Historical access may remain available according to retention/read policy.
CANCELLED
New dependent operations blocked.
Historical records must not disappear.
82. SAAS BILLING VS PATIENT BILLING — ABSOLUTE RULE
Never mix these concepts.
Patient billing
Hospital
   ↓
Patient

Tables:
patient_*

SaaS billing
SaaS Company
   ↓
Hospital

Tables:
saas_*

No generic invoice/payment/refund architecture should blur these two financial domains.
83. DOCUMENT GENERATION
Business documents such as:
- invoices
- receipts
- lab reports
- radiology reports
- discharge summaries
may be generated as PDFs.
The document record belongs to the relevant business domain and generic document infrastructure stores its file/version metadata.
84. PATIENT PORTAL SECURITY
Patient portal access must enforce:
Patient Account
 ↓
Authenticated Patient
 ↓
Patient Identity
 ↓
Resource Patient ID
 ↓
Organization Context
 ↓
ALLOW / DENY

Patient A must never retrieve Patient B's:
- report
- bill
- prescription
- appointment
- document
- DICOM study
by changing an ID in the URL/API request.
85. AUDIT REQUIREMENT
Audit must be especially strong for:
- login
- logout
- failed login
- permission changes
- role changes
- user disable
- patient access
- clinical amendments
- lab finalization
- radiology finalization
- DICOM access
- billing adjustments
- refunds
- write-offs
- document downloads
- break-glass access
- data exports
86. DEVELOPMENT STRATEGY
Do not build the entire backend blindly and then start frontend.
Use vertical slices.
Recommended sequence:
Foundation
   ↓
Authentication
   ↓
Organization / Branch
   ↓
RBAC
   ↓
Subscription / Feature
   ↓
Patient
   ↓
Patient APIs
   ↓
Patient UI
   ↓
Testing
   ↓
Doctor
   ↓
Appointment
   ↓
OPD
   ↓
Clinical
   ↓
IPD
   ↓
Lab
   ↓
Radiology
   ↓
DICOM
   ↓
Patient Billing
   ↓
SaaS Billing
   ↓
Portal
   ↓
Documents
   ↓
Notifications
   ↓
Reports
   ↓
Production hardening

87. FOUNDATION DEVELOPMENT ORDER
The first backend foundation should include:
1. Spring Boot project
2. Maven
3. PostgreSQL connection
4. Flyway
5. Common configuration
6. Global exception handling
7. Standard API response
8. Validation
9. TenantContext
10. Security foundation
11. JWT authentication foundation
12. Audit foundation
13. Logging/request ID
14. Testing foundation
15. Docker/local environment
16. Foundation verification
Only after foundation is stable should business modules begin.
88. CURSOR IMPLEMENTATION RULE
Cursor must implement incrementally.
Never give Cursor an instruction such as:
“Build the entire HMS.”

Instead:
Implement one defined scope.
Compile.
Test.
Review.
Fix.
Commit.
Proceed to next scope.

89. CURSOR MUST NOT
Cursor must not:
- invent additional tables
- remove canonical tables
- rename canonical tables
- merge billing domains
- store passwords in users table
- expose PACS publicly
- store DICOM image binaries in PostgreSQL
- bypass tenant authorization
- return JPA entities directly
- trust client billing totals
- use MAX()+1 for numbering
- silently overwrite finalized clinical records
- silently overwrite finalized reports
- mix SaaS billing and patient billing
- bypass feature checks
- rely only on frontend authorization
90. IMPLEMENTATION CONFLICT RULE
If Cursor encounters a conflict:
Step 1
Check Document 01.
Step 2
Check the relevant detailed document.
Step 3
Check the canonical 103-table structure.
Step 4
Do not silently invent a solution.
Step 5
Mark the issue:
OPEN DECISION

and stop only the affected implementation scope if necessary.
91. DEFINITION OF DONE
A module is not complete merely because the code compiles.
A module is complete only when applicable items are satisfied:
Entity
Repository
Service
DTO
Mapper
Controller
Validation
Authorization
Tenant Isolation
Branch Access
Feature Enforcement
Transactions
State Rules
Audit
Exception Handling
Unit Tests
Integration Tests
API Tests
Documentation
Migration
Frontend Integration
Loading State
Empty State
Error State
Permission State

92. PRODUCTION READINESS
Before production:
Infrastructure
- HTTPS
- firewall
- private database
- private Redis
- protected queue
- protected PACS
- secure object storage
Security
- authentication
- authorization
- tenant isolation
- rate limiting
- secret management
- secure headers
- audit
- encryption where required
Database
- migrations
- indexes
- constraints
- backups
- restore test
Application
- tests
- error handling
- monitoring
- logging
- health checks
Integrations
- PACS
- notifications
- payment gateway
- object storage
Operations
- monitoring
- alerts
- incident process
- rollback plan
93. INCIDENT CLASSIFICATION
Use:
P0 – Critical
P1 – High
P2 – Medium
P3 – Low
P4 – Informational

Examples:
P0
Complete production outage or severe data/security incident.
P1
Major business functionality unavailable.
P2
Important functionality degraded.
P3
Minor issue/workaround available.
P4
Cosmetic/documentation/non-critical issue.
94. CORE END-TO-END FLOW
SaaS onboarding
Company
 ↓
Organization
 ↓
Branch
 ↓
Plan
 ↓
Subscription
 ↓
SaaS Invoice
 ↓
Payment
 ↓
Subscription ACTIVE
 ↓
Features Enabled

95. HOSPITAL SETUP FLOW
Organization
 ↓
Branch
 ↓
Departments
 ↓
Doctors
 ↓
Appointment Types
 ↓
Visit Types
 ↓
Wards
 ↓
Rooms
 ↓
Beds
 ↓
Services
 ↓
Settings
 ↓
Holidays

96. DOCTOR ONBOARDING
User
 ↓
DOCTOR Role
 ↓
Doctor Profile
 ↓
Branch Access
 ↓
Department
 ↓
Schedule
 ↓
Fees

97. PATIENT FLOW
Search Patient
 ↓
Existing?
 ├── Yes → Existing UHID
 │
 └── No → Create Patient

Then:
Appointment / Walk-in
 ↓
Check-in
 ↓
OPD Visit
 ↓
Doctor
 ↓
Consultation
 ↓
Diagnosis
 ↓
Prescription
 ↓
Lab/Radiology
 ↓
Follow-up / IPD / Complete

98. IPD FLOW
Admission
 ↓
Bed Assignment
 ↓
Admission Doctors
 ↓
Treatment
 ↓
Investigations
 ↓
Charges
 ↓
Discharge
 ↓
Final Discharge Document
 ↓
Bed Released

99. LAB FLOW
Order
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
Report
 ↓
Portal

100. RADIOLOGY FLOW
Order
 ↓
Schedule
 ↓
Study
 ↓
Imaging
 ↓
PACS
 ↓
DICOM
 ↓
Radiologist
 ↓
Report
 ↓
Finalization
 ↓
Portal / Viewer

101. PATIENT BILLING FLOW
Service
 ↓
Charge
 ↓
Bill
 ↓
Discount
 ↓
Tax
 ↓
Grand Total
 ↓
Payment
 ↓
Transaction
 ↓
Receipt

102. SAAS BILLING FLOW
Subscription
 ↓
Invoice
 ↓
Invoice Items
 ↓
Discount/Coupon
 ↓
Tax
 ↓
Payment
 ↓
Transaction
 ↓
Receipt

103. NOTIFICATION FLOW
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

104. DOCUMENT FLOW
Business Record Finalized
 ↓
PDF/File Generated
 ↓
Object Storage
 ↓
Document
 ↓
Document Version
 ↓
Authorized Access

105. MASTER ARCHITECTURE SUMMARY
Final architecture:
                         HMS SaaS
                            │
              ┌─────────────┴─────────────┐
              │                           │
        Internal Users              Patient Portal
              │                           │
              └─────────────┬─────────────┘
                            │
                     Spring Boot API
                            │
       ┌────────────────────┼────────────────────┐
       │                    │                    │
   Authentication        RBAC              Tenant Context
       │                    │                    │
       └────────────────────┼────────────────────┘
                            │
     ┌──────────────────────┼──────────────────────┐
     │                      │                      │
 Hospital Modules      Billing Modules       Platform Modules
     │                      │                      │
 OPD / IPD / Lab      Patient Billing       Subscription
 Radiology / DICOM    SaaS Billing          Notification
 Clinical             Payments              Documents
 Appointment                                Audit
 Patient                                   Reporting
     │
     └──────────────────────┬──────────────────────┘
                            │
                      PostgreSQL
                            │
        ┌───────────────────┼──────────────────┐
        │                   │                  │
      Redis               Queue          Object Storage
                                            │
                                            └── Documents
                            │
                           PACS
                            │
                    Orthanc / dcm4chee
                            │
                         DICOM

106. FINAL NON-NEGOTIABLE RULES
The following rules are mandatory:
1. 103 canonical tables remain fixed.
2. Patient belongs to organization, not branch.
3. Subscription is branch-level.
4. Patient billing and SaaS billing are completely separate.
5. Patient tax and SaaS tax are completely separate.
6. Patient discounts and SaaS coupons are separate.
7. DICOM image files are stored in PACS, not PostgreSQL.
8. PostgreSQL stores DICOM metadata/references.
9. Documents use object/file storage; PostgreSQL stores metadata.
10. Passwords never belong in users.
11. Refresh tokens are stored as hashes.
12. Backend is the security boundary.
13. Frontend is never trusted for authorization.
14. Every request must respect tenant isolation.
15. Branch access must be enforced.
16. Feature/subscription access must be enforced server-side.
17. Billing totals are calculated by the server.
18. MAX()+1 must never be used for numbering.
19. Concurrency must be handled for resource allocation.
20. Final clinical records must not be silently overwritten.
21. Final lab/radiology records must use amendment/version mechanisms.
22. Sensitive operations must be audited.
23. PACS must not be publicly unrestricted.
24. Patient portal can access only patient-owned resources.
25. SaaS billing must never be exposed to patients.
26. Company administration does not automatically grant clinical access.
27. Invalid state transitions return HTTP 409.
28. External notifications must not normally rollback successful core business transactions.
29. Database schema changes use Flyway.
30. Cursor must implement incrementally and must not invent conflicting architecture.
107. DOCUMENT 01 COMPLETION CRITERIA
Document 01 is considered complete when the engineering team can answer:
- What is the product?
- Who are the tenants?
- How does multi-tenancy work?
- How do branches work?
- How does subscription work?
- What are the 103 tables?
- What are the major modules?
- How does authentication work?
- How does authorization work?
- How are patients handled?
- How does OPD work?
- How does IPD work?
- How does Lab work?
- How does Radiology/DICOM work?
- How does patient billing work?
- How does SaaS billing work?
- How does the patient portal work?
- How are documents stored?
- How are notifications handled?
- How is auditing handled?
- How are APIs structured?
- How is the system tested?
- How is it deployed?
- What rules must Cursor follow?
Answer: this document defines the master-level answer to all of those questions.
DOCUMENT 01 — END
Next document:
DOCUMENT 02 — COMPLETE DATABASE SPECIFICATION – ALL 103 TABLES
Ismein hum har ek 103 table ko individually define karenge:
Table Name
Purpose
Column Name
Data Type
Nullable
Default
Primary Key
Foreign Key
Unique Constraints
Check Constraints
Indexes
Relationships
Status/Lifecycle
Business Rules
Tenant Rules
Branch Rules
Audit Rules
Delete/Archive Rules
Concurrency Rules
