
# 📘 DOCUMENT #7 — COMPLETE SECURITY & RBAC SPECIFICATION

**Project:** Hospital Management System SaaS  
**Security Model:** Multi-Tenant + RBAC + Permission + Resource Ownership  
**Authentication:** JWT + Refresh Token  
**Database:** PostgreSQL  
**Backend:** Spring Boot + Spring Security  
**Status:** Final Security & RBAC Engineering Specification

---

# 1. SECURITY OBJECTIVE

HMS SaaS mein security ka primary objective:

```text
Hospital A
    ↓
Hospital A ka data
    ↓
Hospital A ke authorized users
```

aur:

```text
Hospital B
    ↓
Hospital B ka data
```

ko completely isolated rakhna hai.

Security sirf frontend par depend nahi karegi.

**Final security enforcement backend par hogi.**

---

# 2. SECURITY GOLDEN FORMULA

Har protected request ke liye:

```text
ALLOW =
Authentication
AND Organization Match
AND Branch Access
AND Role Active
AND Permission Granted
AND Feature Enabled
AND Resource Ownership
AND Business Rule
```

Agar kisi bhi condition ka result false hai:

```text
DENY
```

---

# 3. SECURITY HIERARCHY

```text
User
 ↓
Organization
 ↓
Branch
 ↓
Department
 ↓
Role
 ↓
Permission
 ↓
Resource Ownership
 ↓
Business Rule
 ↓
ALLOW / DENY
```

---

# 4. TENANT ISOLATION

Example:

```text
Company
├── Hospital A
│   ├── Branch A1
│   └── Branch A2
│
└── Hospital B
    ├── Branch B1
    └── Branch B2
```

Hospital A ka user:

```text
Hospital B
```

ka koi resource access nahi kar sakta.

---

# 5. ORGANIZATION CONTEXT

Every authenticated internal request mein server-side context:

```text
companyId
organizationId
branchId
userId
```

available hona chahiye.

Conceptual:

```text
TenantContext
├── companyId
├── organizationId
├── branchId
└── userId
```

---

# 6. TENANT CONTEXT TRUST RULE

Client request mein agar:

```json id="3exnva"
{
  "organizationId": "..."
}
```

aaya hai, to backend us value ko blindly trust nahi karega.

Backend authenticated identity aur authorized tenant context se verify karega.

---

# 7. CROSS-TENANT ACCESS PREVENTION

Request:

```text
GET /api/v1/patients/{patientId}
```

Backend:

```text
Authenticated User
       ↓
User Organization
       ↓
Patient Organization
       ↓
Compare
```

Mismatch:

```text
403 ACCESS_DENIED
```

ya resource-existence policy ke according safe `404`.

---

# 8. BRANCH ACCESS

User organization ka member hona sufficient nahi hai.

User ko branch access bhi hona chahiye.

Example:

```text
User
 ├── Organization: Hospital A
 ├── Branch A1: YES
 └── Branch A2: NO
```

A2 ka resource:

```text
DENY
```

---

# 9. USER_BRANCHES

Branch access `user_branches` ke through controlled hoga.

Iska purpose:

```text
User ↔ Branch
```

relationship maintain karna hai.

Role assignment aur branch access ko same concept nahi maana jayega.

---

# 10. USER ROLES

`user_roles` define karta hai:

```text
User
 ↓
Role
```

Role organization-level ya branch-level scope mein ho sakta hai.

---

# 11. ROLE ≠ BRANCH ACCESS

Example:

```text
User = Doctor
Role = DOCTOR
Branch Access = A1
```

Iska matlab:

```text
DOCTOR permission set
+
Branch A1 access
```

Branch A2 access automatically nahi milta.

---

# 12. DEPARTMENT ACCESS

`user_departments` user ko departments se associate karta hai.

Example:

```text
Doctor
 ├── Cardiology
 └── General Medicine
```

Business rules department-based access ko further restrict kar sakte hain.

---

# 13. RBAC MODEL

```text
User
 ↓
User Role
 ↓
Role
 ↓
Role Permission
 ↓
Permission
```

Example:

```text
DOCTOR
 ↓
PATIENT_VIEW
PATIENT_CLINICAL_VIEW
CLINICAL_NOTE_CREATE
CLINICAL_NOTE_UPDATE
PRESCRIPTION_CREATE
LAB_ORDER_CREATE
RADIOLOGY_ORDER_CREATE
```

---

# 14. PERMISSION FORMAT

Recommended:

```text
RESOURCE_ACTION
```

Examples:

```text
PATIENT_VIEW
PATIENT_CREATE
PATIENT_UPDATE
PATIENT_ARCHIVE

APPOINTMENT_VIEW
APPOINTMENT_CREATE
APPOINTMENT_UPDATE
APPOINTMENT_CANCEL

CLINICAL_NOTE_VIEW
CLINICAL_NOTE_CREATE
CLINICAL_NOTE_AMEND

LAB_RESULT_VERIFY
LAB_RESULT_FINALIZE
LAB_RESULT_AMEND

RADIOLOGY_REPORT_FINALIZE
RADIOLOGY_REPORT_AMEND

PATIENT_PAYMENT_VIEW
PATIENT_PAYMENT_CREATE
PATIENT_REFUND_APPROVE
```

---

# 15. SYSTEM ROLES

Canonical roles:

```text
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
```

---

# 16. SUPER ADMIN

Purpose:

```text
SaaS Platform Administration
```

Can manage:

```text
Companies
Organizations
Plans
Features
Subscriptions
Platform configuration
Platform-level audit
```

Important:

**SUPER_ADMIN ko automatic hospital clinical access nahi milega.**

---

# 17. COMPANY ADMIN

Can manage:

```text
Organizations
Branches
Subscriptions
Plans
SaaS invoices
SaaS payments
Coupons
SaaS refunds
SaaS reports
```

Default:

```text
Clinical patient data = NO
```

Unless explicitly assigned controlled permission.

---

# 18. HOSPITAL OWNER

Business-level hospital authority.

Can manage according to assigned permissions:

```text
Branches
Users
Roles
Departments
Doctors
Hospital Settings
Operations
Reports
Patient Billing
```

Owner ko SaaS platform administration automatically nahi milega.

---

# 19. HOSPITAL ADMIN

Hospital operations ka broad administrative role.

Can manage:

```text
Users
Departments
Doctors
Appointments
Patients
OPD
IPD
Lab
Radiology
Patient Billing
Reports
Settings
```

High-risk actions still explicit permission based honge.

---

# 20. DOCTOR

Doctor access:

```text
Own/authorized patients
Appointments
OPD
Clinical notes
Diagnosis
Prescriptions
Lab orders/results
Radiology orders/reports
Follow-ups
```

Doctor automatically:

```text
All patients
All branches
Billing administration
Role management
```

access nahi karega.

---

# 21. RECEPTIONIST

Can access:

```text
Patient registration
Patient demographics
Appointments
Check-in
OPD queue
Basic authorized patient information
```

Cannot by default:

```text
Clinical notes
Prescription creation
Clinical amendments
Lab finalization
Radiology finalization
Refund approval
Role management
```

---

# 22. LAB TECHNICIAN

Can:

```text
Lab orders
Samples
Collection
Receiving
Processing
Result entry
```

Sensitive actions:

```text
Result verification
Finalization
Amendment
```

explicit permission se controlled honge.

---

# 23. RADIOLOGIST

Can:

```text
Radiology studies
DICOM viewer
Radiology reports
Report creation
Report finalization
```

Amendment:

```text
RADIOLOGY_REPORT_AMEND
```

explicit permission.

---

# 24. BILLING STAFF

Primary scope:

```text
Patient Billing
```

Can:

```text
Patient charges
Bills
Payments
Receipts
Outstanding
```

Refund approval/writes-off high-risk permission hain.

Billing staff ko:

```text
SaaS Billing
```

automatically access nahi milega.

---

# 25. PATIENT ROLE

Patient internal HMS role model ka normal staff role nahi hai.

Patient portal identity separate:

```text
patient_portal_accounts
patient_portal_credentials
patient_portal_sessions
```

Patient can access only own authorized information.

---

# 26. ROLE/PERMISSION MATRIX

| Permission Area | Owner | Admin | Doctor | Reception | Lab | Radiology | Billing |
|---|---:|---:|---:|---:|---:|---:|---:|
| Patient View | ✓ | ✓ | ✓ | ✓ | Limited | Limited | Limited |
| Patient Create | ✓ | ✓ | Controlled | ✓ | No | No | Controlled |
| Appointment | ✓ | ✓ | ✓ | ✓ | No | No | No |
| OPD | ✓ | ✓ | ✓ | Limited | No | No | No |
| Clinical | Controlled | Controlled | ✓ | No | No | No | No |
| Lab | ✓ | ✓ | View/Order | No | ✓ | No | No |
| Radiology | ✓ | ✓ | View/Order | No | No | ✓ | No |
| IPD | ✓ | ✓ | ✓ | Limited | Limited | Limited | View |
| Patient Billing | ✓ | ✓ | Limited | Limited | No | No | ✓ |
| Patient Refund | Controlled | Controlled | No | No | No | No | Controlled |
| SaaS Billing | No | No | No | No | No | No | No |
| Users | ✓ | ✓ | No | No | No | No | No |
| Roles | ✓ | Controlled | No | No | No | No | No |
| Audit | ✓ | Controlled | No | No | No | No | No |

Actual authorization permission-level par enforce hogi.

---

# 27. HIGH-RISK PERMISSIONS

Special permissions:

```text
PATIENT_REFUND_APPROVE
PATIENT_REFUND_PROCESS
PATIENT_WRITE_OFF
SAAS_REFUND_APPROVE
SAAS_REFUND_PROCESS

CLINICAL_NOTE_AMEND
CONSULTATION_AMEND

LAB_RESULT_FINALIZE
LAB_RESULT_AMEND
LAB_REPORT_FINALIZE
LAB_REPORT_AMEND

RADIOLOGY_REPORT_FINALIZE
RADIOLOGY_REPORT_AMEND

ROLE_ASSIGN
ROLE_REMOVE
PERMISSION_CHANGE

USER_DISABLE
USER_ENABLE

AUDIT_EXPORT
SENSITIVE_DATA_EXPORT
```

---

# 28. AUTHENTICATION

Login flow:

```text
Email
 ↓
Password
 ↓
Credential Verification
 ↓
Account Status Check
 ↓
Organization Status
 ↓
User Status
 ↓
Authentication Success
 ↓
Access Token
 ↓
Refresh Token
```

---

# 29. PASSWORD SECURITY

Passwords:

```text
Never plain text
Never reversible encryption
```

Store:

```text
Strong password hash
```

Recommended adaptive password hashing such as:

```text
Argon2id / BCrypt
```

with appropriate production configuration.

---

# 30. USER_CREDENTIALS

Password-related information `users` table mein directly store nahi hogi.

Use:

```text
user_credentials
```

for:

```text
Password Hash
Password Changed At
Failed Attempts
Locked Until
Credential Status
```

---

# 31. ACCESS TOKEN

JWT access token short-lived hona chahiye.

Token mein only required claims:

```text
sub
organization context
branch context where applicable
roles/permissions as appropriate
issued-at
expiry
token identifier
```

Sensitive patient/clinical information JWT mein store nahi karni.

---

# 32. REFRESH TOKEN

Refresh tokens:

```text
Plain token database mein store nahi karna.
```

Store:

```text
Hash
```

with metadata:

```text
User
Issued At
Expires At
Revoked At
Device/session information where appropriate
```

---

# 33. REFRESH TOKEN ROTATION

Recommended flow:

```text
Refresh Token
      ↓
Validate
      ↓
Rotate
      ↓
New Access Token
      ↓
New Refresh Token
```

Old refresh token revoke/invalidated according to rotation policy.

---

# 34. LOGOUT

Logout:

```text
Access Session
       ↓
Refresh Token Revocation
       ↓
Session End
```

Compromised session ko revoke karne ki capability honi chahiye.

---

# 35. ACCOUNT LOCKOUT

Repeated failed login:

```text
Failed Attempt
 ↓
Threshold
 ↓
Temporary Lock
```

Response should avoid exposing unnecessary account existence information.

---

# 36. RATE LIMITING

Rate limit required for:

```text
Login
Refresh
Password Reset
OTP if introduced
Patient Portal Login
Public APIs
Payment APIs
Webhook APIs
Expensive Search
Report Generation
Export
```

---

# 37. BRUTE-FORCE PROTECTION

Login protection:

```text
IP/device/user-context based throttling
+
account lockout
+
monitoring
```

Exact thresholds configurable honge.

---

# 38. PASSWORD RESET

Flow:

```text
Forgot Password
      ↓
Request
      ↓
Secure Reset Token
      ↓
Short Expiry
      ↓
New Password
      ↓
Invalidate Existing Sessions where policy requires
```

Reset tokens database mein safely represented/stored honge.

---

# 39. SESSION SECURITY

Sessions should support:

```text
Current Session
Active Sessions
Revoke Session
Logout All Sessions
```

Especially for sensitive healthcare systems.

---

# 40. OBJECT-LEVEL AUTHORIZATION

Role check sufficient nahi hai.

Example:

Doctor ke paas:

```text
PATIENT_VIEW
```

permission hai.

Still backend checks:

```text
Patient belongs to same organization?
Branch allowed?
Doctor-patient relationship/business rule valid?
```

Only then access.

---

# 41. PATIENT OWNERSHIP

Patient resources:

```text
Clinical Notes
Prescriptions
Lab Results
Radiology
Bills
Documents
```

must enforce patient/organization/branch ownership according to resource rules.

---

# 42. DICOM SECURITY

DICOM access:

```text
HMS Authentication
        ↓
HMS Authorization
        ↓
Study Ownership/Access
        ↓
PACS Authorization
        ↓
Controlled Viewer Access
```

Never:

```text
Public PACS URL
Public PACS credentials
Permanent unrestricted viewer URL
```

---

# 43. PACS CREDENTIALS

PACS credentials:

```text
Backend only
```

Frontend:

```text
Never receives PACS username/password
```

---

# 44. DOCUMENT SECURITY

Files:

```text
Object Storage
```

Access:

```text
Authenticated
+
Authorized
```

Server-generated object keys.

Example:

```text
org/{orgId}/branch/{branchId}/patient/{patientId}/...
```

Actual key structure implementation detail ho sakta hai, but user-controlled arbitrary paths allow nahi honge.

---

# 45. DOCUMENT DOWNLOAD

Preferred:

```text
Authorized API
      ↓
Permission Check
      ↓
Short-lived controlled access
```

Permanent public URLs avoid karne hain.

---

# 46. FINANCIAL SECURITY

Financial calculations:

```text
Backend only
```

Frontend amount trusted nahi hoga.

Server calculates:

```text
Gross
Discount
Tax
Round-off
Grand Total
Paid
Balance
Refundable Amount
```

---

# 47. PATIENT BILLING SECURITY

Patient billing permissions separate:

```text
PATIENT_BILL_VIEW
PATIENT_BILL_CREATE
PATIENT_PAYMENT_CREATE
PATIENT_REFUND_REQUEST
PATIENT_REFUND_APPROVE
PATIENT_REFUND_PROCESS
PATIENT_WRITE_OFF
```

---

# 48. SaaS BILLING SECURITY

Separate permissions:

```text
SAAS_INVOICE_VIEW
SAAS_INVOICE_CREATE
SAAS_PAYMENT_VIEW
SAAS_REFUND_APPROVE
SAAS_REFUND_PROCESS
SAAS_COUPON_MANAGE
SAAS_TAX_MANAGE
```

SaaS Billing access is allowed only to SUPER_ADMIN and COMPANY_ADMIN. HOSPITAL_OWNER, HOSPITAL_ADMIN, DOCTOR, RECEPTIONIST, LAB_TECHNICIAN, RADIOLOGIST, BILLING_STAFF, and PATIENT have no SaaS Billing access. Patient Billing permissions remain separate and unchanged.

---

# 49. PAYMENT SECURITY

Never log:

```text
Passwords
JWT
Refresh Tokens
CVV
Payment secrets
Gateway credentials
PACS credentials
```

Payment gateway sensitive information provider-compliant handling ke according hoga.

---

# 50. IDEMPOTENCY

Financial operations:

```text
Payment
Refund
Webhook
Invoice generation where applicable
```

idempotency support karenge.

Example:

```text
Idempotency-Key: abc123
```

Same request repeat hone par duplicate payment/refund create nahi hona chahiye.

---

# 51. WEBHOOK SECURITY

Webhook:

```text
Receive
 ↓
Verify Signature
 ↓
Verify Timestamp/Replay Protection
 ↓
Check Idempotency
 ↓
Process
 ↓
Audit
```

Untrusted webhook ko directly business state change nahi karna.

---

# 52. CSRF / BROWSER SECURITY

If authentication mechanism uses browser cookies, CSRF protection required.

If access token is sent as Authorization header and architecture is configured accordingly, CSRF exposure differs, but browser security controls still required.

Production should configure:

```text
HTTPS
Secure headers
CORS
Content Security Policy where appropriate
```

---

# 53. CORS

Only approved frontend origins:

```text
Production frontend
Staging frontend
Approved environments
```

Allowed origins wildcard nahi hone chahiye for sensitive authenticated APIs.

---

# 54. TLS

Production:

```text
HTTPS only
```

No sensitive healthcare or financial API traffic over plain HTTP.

---

# 55. SECURITY HEADERS

Production application should consider:

```text
HSTS
Content-Security-Policy
X-Content-Type-Options
Referrer-Policy
Frame protections
```

according to deployment architecture.

---

# 56. INPUT VALIDATION

All API inputs:

```text
DTO
+
Bean Validation
+
Business Validation
```

Examples:

```text
@NotNull
@NotBlank
@Size
@Email
@Pattern
```

Business validation service layer mein.

---

# 57. OUTPUT SECURITY

API response mein unnecessary fields return nahi karne.

Example user response mein:

```text
passwordHash
refreshTokenHash
internal secrets
```

kabhi nahi.

---

# 58. MASS ASSIGNMENT PROTECTION

JPA entity ko direct request body se bind nahi karna.

Use:

```text
Request DTO
 ↓
Validation
 ↓
Mapper
 ↓
Entity
```

---

# 59. SQL / QUERY SECURITY

Use parameterized queries / JPA / safe query mechanisms.

User input ko raw SQL mein concatenate nahi karna.

Dynamic sorting/filtering bhi whitelist-based hona chahiye.

---

# 60. SEARCH SECURITY

Patient search endpoint:

```text
GET /patients?name=...
```

must apply:

```text
Organization filter
Branch filter where required
Permission filter
Patient visibility rules
```

Global database search allowed nahi hogi unless explicitly designed and authorized.

---

# 61. ERROR SECURITY

Error response mein:

```text
Database stack trace
SQL query
Internal path
Secrets
Infrastructure details
```

expose nahi karne.

Client ko controlled error:

```text
code
message
details
requestId
```

milega.

---

# 62. AUDIT LOGGING

Sensitive actions always audit:

```text
Login
Logout/security events
Patient data access where policy requires
Clinical amendments
Lab finalization
Radiology finalization
Refund
Write-off
Role changes
Permission changes
User disable
Document access where required
DICOM access where required
Exports
```

---

# 63. AUDIT LOG CONTENT

Minimum:

```text
organizationId
branchId
userId
patientId if applicable
action
module
entityType
entityId
oldValue where appropriate
newValue where appropriate
IP
userAgent
requestId
timestamp
```

---

# 64. AUDIT IMMUTABILITY

Audit logs:

```text
Append-only
```

Normal users ko:

```text
UPDATE
DELETE
```

permission nahi milegi.

---

# 65. SENSITIVE DATA LOGGING

Application logs mein:

```text
No password
No token
No OTP
No CVV
No PACS secret
No payment secret
```

Patient-sensitive information bhi unnecessarily log nahi karni.

---

# 66. DATA ENCRYPTION

At minimum:

```text
TLS in transit
Encrypted backups
Encrypted object storage where supported
Secrets encrypted/protected
```

Highly sensitive fields ke liye encryption/tokenization policy business/legal requirements ke according define hogi.

---

# 67. DATABASE SECURITY

Production database:

```text
Private Network
No public direct access
Strong credentials
Least privilege
Encrypted connections where applicable
Backup protection
Audit/monitoring
```

Application database user ko unnecessary DBA permissions nahi.

---

# 68. REDIS SECURITY

Redis:

```text
Private network
Authentication
Encryption where supported
No public exposure
```

Redis mein sensitive long-lived secrets unnecessarily store nahi karne.

---

# 69. OBJECT STORAGE SECURITY

Object storage:

```text
Private buckets
No public write
No unrestricted public read
Server-side authorization
Short-lived access where needed
Encryption
Lifecycle policies
```

---

# 70. BACKUP SECURITY

Separate backups:

```text
PostgreSQL
Object Storage
PACS
Configuration
Secrets/configuration metadata
```

Backup access production user access se separate hona chahiye.

---

# 71. BACKUP TESTING

Backup successful hona enough nahi.

Regular:

```text
Restore Test
```

required.

Targets:

```text
RPO ≤ 15 minutes
RTO ≤ 2 hours
```

as project targets.

---

# 72. BREAK-GLASS ACCESS

Emergency clinical access ke liye explicit controlled mechanism ho sakta hai.

Example:

```text
Emergency Access
      ↓
Reason Required
      ↓
Explicit Permission
      ↓
Temporary Access
      ↓
Detailed Audit
```

Break-glass normal role permission bypass nahi hai.

---

# 73. BREAK-GLASS AUDIT

Record:

```text
Who
When
Patient
Reason
Resource
Duration
Actions performed
```

---

# 74. MFA

Production security ke liye optional/required MFA architecture support hona chahiye.

Priority:

```text
SUPER_ADMIN
COMPANY_ADMIN
HOSPITAL_OWNER
HOSPITAL_ADMIN
```

and potentially all internal users depending on deployment policy.

Patient portal MFA future capability ke roop mein support ki ja sakti hai.

---

# 75. SECURITY OF BACKGROUND JOBS

Background job ko bhi tenant context carry karna hoga.

Example:

```text
Generate Lab Report
```

job payload:

```text
organizationId
branchId
entityId
requestId/correlationId where applicable
```

Background worker ko "system user" ke naam par unrestricted global access nahi dena.

---

# 76. SCHEDULED JOB SECURITY

Examples:

```text
Subscription expiry processing
Invoice generation
Notifications
Report generation
Document generation
Cleanup
```

Each job:

```text
Scoped
Audited where necessary
Idempotent
Retry-safe
```

---

# 77. FEATURE SECURITY

Feature access:

```text
Subscription
   ↓
Plan
   ↓
Feature
```

But permission still required.

Example:

```text
LAB enabled
```

does not mean receptionist automatically gets:

```text
LAB_RESULT_FINALIZE
```

---

# 78. FEATURE + PERMISSION

Correct formula:

```text
Feature Enabled
AND
Permission Granted
AND
Resource Accessible
```

Then operation allowed.

---

# 79. SUBSCRIPTION SECURITY

Subscription states:

```text
TRIAL
ACTIVE
PAUSED
EXPIRED
CANCELLED
```

Allowed transitions are TRIAL → ACTIVE; ACTIVE → PAUSED, EXPIRED, or CANCELLED; and PAUSED → ACTIVE, EXPIRED, or CANCELLED. EXPIRED and CANCELLED are terminal; renewal after EXPIRED creates a new subscription according to business rules.

Business rules define which operations allowed.

Example:

```text
EXPIRED
```

may block new:

```text
Appointments
Admissions
New reports
```

according to product policy, while historical records may remain readable.

---

# 80. SECURITY OF STATE TRANSITIONS

Client cannot directly force:

```text
status = FINALIZED
```

without backend command validation.

Example:

```text
POST /lab/results/{id}/finalize
```

Backend verifies:

```text
Current State
Permission
Role
Feature
Business Rule
```

---

# 81. CONCURRENCY SECURITY

Sensitive resources need concurrency protection:

```text
Appointment slot
Bed
Number sequence
Payment
Refund
Coupon usage
```

Goal:

```text
No duplicate booking
No double bed assignment
No duplicate financial operation
```

---

# 82. SECURITY MONITORING

Monitor:

```text
Failed logins
Account lockouts
Permission changes
Role changes
Large exports
Repeated denied requests
Suspicious DICOM access
Payment failures
Refund activity
Webhook failures
```

---

# 83. SECURITY ALERTS

Potential alerts:

```text
Multiple failed logins
Sudden bulk data export
Repeated cross-tenant access attempts
Large refund activity
Unusual administrator activity
Repeated PACS failures
```

---

# 84. DATA EXPORT SECURITY

Export permissions separate:

```text
REPORT_VIEW
REPORT_EXPORT
SENSITIVE_DATA_EXPORT
AUDIT_EXPORT
```

Export files:

```text
Temporary
Authorized
Audited
Controlled access
```

---

# 85. API RATE LIMITING CATEGORIES

Suggested categories:

```text
AUTH
PORTAL_AUTH
GENERAL_API
SEARCH
REPORT
EXPORT
PAYMENT
WEBHOOK
FILE
DICOM
```

Each category may have separate limits.

---

# 86. SECURITY TESTING

Must test:

```text
Authentication
Authorization
Tenant isolation
Branch isolation
Object ownership
Role escalation
Permission escalation
JWT validation
Refresh token security
Rate limiting
Input validation
SQL injection
XSS
CSRF where applicable
File upload security
Webhook security
Financial idempotency
DICOM access
```

---

# 87. NEGATIVE SECURITY TESTS

Important tests:

```text
Hospital A user → Hospital B patient
Hospital A user → Hospital B bill
Branch A user → Branch B record
Receptionist → Clinical amendment
Doctor → Role management
Billing staff → SaaS billing
Patient → Another patient
Expired subscription → Protected operation
No feature → Feature API
Revoked token → Protected API
```

All must be denied.

---

# 88. SECURITY DEFINITION OF DONE

Security implementation complete tab:

```text
✓ Authentication
✓ JWT
✓ Refresh token
✓ Password security
✓ Tenant isolation
✓ Branch isolation
✓ RBAC
✓ Permission checks
✓ Resource ownership
✓ Feature checks
✓ Subscription checks
✓ State checks
✓ Rate limiting
✓ Input validation
✓ Audit
✓ Secure file access
✓ PACS security
✓ Payment security
✓ Webhook security
✓ Logging controls
✓ Security tests
```

---

# 89. FINAL SECURITY ARCHITECTURE

```text
                    REQUEST
                       │
                       ▼
                HTTPS / Gateway
                       │
                       ▼
               Authentication
                       │
                       ▼
                 JWT Validation
                       │
                       ▼
                Tenant Context
                       │
                       ▼
               Organization Check
                       │
                       ▼
                  Branch Check
                       │
                       ▼
                 User Status
                       │
                       ▼
                Role / Permission
                       │
                       ▼
                Feature Check
                       │
                       ▼
             Resource Ownership
                       │
                       ▼
                Business Rules
                       │
                       ▼
               State Transition
                       │
                       ▼
                 Transaction
                       │
             ┌─────────┴─────────┐
             ▼                   ▼
          Database              Audit
                                 │
                                 ▼
                           Async Events
```

---

# 90. FINAL SECURITY PRINCIPLE

HMS SaaS mein:

> **“Role hai, isliye access hai” — ye security model nahi hai.**

Correct model:

```text
Authenticated
+
Correct Organization
+
Correct Branch
+
Active User/Role
+
Required Permission
+
Feature Enabled
+
Subscription Valid
+
Resource Ownership
+
Valid Business State
=
ACCESS
```

Kisi ek condition ke fail hone par:

```text
DENY
```

 