# 📘 DOCUMENT #5 — COMPLETE FRONTEND / UI SPECIFICATION

**Project:** Hospital Management System SaaS  
**Frontend:** React + TypeScript recommended  
**Backend:** Spring Boot REST API  
**API Base:** `/api/v1`  
**Architecture:** Role + Permission + Feature based UI  
**Status:** Final Frontend Engineering Specification

---

# 1. FRONTEND OBJECTIVE

HMS frontend ko:

- role-aware
- permission-aware
- branch-aware
- feature-aware
- responsive
- accessible
- production-grade
- API-driven

hona chahiye.

Frontend kabhi security boundary nahi hoga.

Backend final authorization karega.

---

# 2. FRONTEND ARCHITECTURE

Recommended:

```text
React
TypeScript
Vite
React Router
TanStack Query
React Hook Form
Zod
Axios
Component Library
```

Recommended structure:

```text
src/
├── app/
├── assets/
├── components/
├── layouts/
├── routes/
├── modules/
├── hooks/
├── services/
├── api/
├── auth/
├── permissions/
├── features/
├── store/
├── utils/
├── constants/
├── types/
└── styles/
```

---

# 3. MODULE STRUCTURE

```text
modules/
├── auth/
├── dashboard/
├── company/
├── organization/
├── branch/
├── subscription/
├── users/
├── roles/
├── departments/
├── patients/
├── doctors/
├── appointments/
├── opd/
├── clinical/
├── ipd/
├── laboratory/
├── radiology/
├── dicom/
├── patient-billing/
├── saas-billing/
├── notifications/
├── documents/
├── reports/
├── audit/
└── patient-portal/
```

---

# 4. APPLICATION TYPES

Frontend mein logically do applications/interfaces honge:

### Internal HMS

For:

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
```

### Patient Portal

For:

```text
PATIENT
```

Patient ko internal HMS interface nahi milega.

---

# 5. LOGIN SCREEN

URL:

```text
/login
```

Fields:

```text
Email
Password
Remember Me
```

Actions:

```text
Login
Forgot Password
```

States:

```text
Loading
Success
Invalid credentials
Account locked
Account inactive
Subscription unavailable
Server error
Network error
```

---

# 6. LOGIN FLOW

```text
User opens Login
      ↓
Email + Password
      ↓
POST /auth/login
      ↓
Backend authentication
      ↓
JWT + Refresh Token
      ↓
User information
      ↓
Organization
      ↓
Available branches
      ↓
Permissions
      ↓
Features
      ↓
Dashboard
```

---

# 7. MULTI-BRANCH SELECTION

Agar user ke paas multiple branches hain:

```text
Select Branch
```

Example:

```text
Hospital Main Branch
Hospital City Branch
Hospital Diagnostic Branch
```

Branch selection ke baad frontend current branch context maintain karega.

Backend branch access independently verify karega.

---

# 8. MAIN LAYOUT

Internal HMS:

```text
┌──────────────────────────────────────────────┐
│ Header                                       │
├──────────────┬───────────────────────────────┤
│              │                               │
│ Sidebar      │ Main Content                  │
│              │                               │
│              │                               │
│              │                               │
└──────────────┴───────────────────────────────┘
```

---

# 9. HEADER

Header mein:

```text
Hospital / Branch
Branch Switcher
Global Search
Notifications
User Profile
Logout
```

Role/permission ke according controls visible honge.

---

# 10. SIDEBAR

Sidebar dynamic hoga.

Example:

```text
Dashboard

Patients
Appointments
OPD
IPD
Laboratory
Radiology
Doctors

Patient Billing

Reports
Documents
Notifications

Administration
  Users
  Roles
  Departments
  Settings

Audit Logs
```

SaaS administrators ke liye:

```text
Organizations
Branches
Plans
Features
Subscriptions
SaaS Billing
Coupons
SaaS Reports
```

---

# 11. FEATURE-BASED MENU

Agar branch subscription mein:

```text
LABORATORY
```

enabled nahi hai, to:

```text
Laboratory
```

menu hide/disable ho sakta hai.

Lekin backend bhi feature enforce karega.

Frontend hiding ≠ security.

---

# 12. DASHBOARD

Dashboard role-specific hoga.

---

# 13. HOSPITAL OWNER DASHBOARD

Cards:

```text
Total Patients
Today's Appointments
Today's OPD
Current IPD
Available Beds
Today's Collection
Outstanding Amount
Active Doctors
```

Charts:

```text
Appointments Trend
OPD Trend
Patient Registration
Revenue/Collection
IPD Occupancy
```

Quick actions:

```text
New Patient
New Appointment
New Admission
Billing
Reports
```

---

# 14. HOSPITAL ADMIN DASHBOARD

Focus:

```text
Today's appointments
Waiting queue
IPD census
Available beds
Lab pending
Radiology pending
Billing pending
Staff activity
```

---

# 15. DOCTOR DASHBOARD

Cards:

```text
Today's Appointments
Waiting Patients
In Consultation
Completed
Pending Lab
Pending Radiology
Follow-ups
```

Quick actions:

```text
Open Queue
Start Consultation
Patient Search
Write Prescription
View Reports
```

---

# 16. RECEPTIONIST DASHBOARD

Focus:

```text
Today's appointments
Waiting patients
Checked-in patients
Walk-ins
New registrations
```

Quick actions:

```text
New Patient
Book Appointment
Check-in
Search Patient
```

---

# 17. LAB DASHBOARD

Cards:

```text
Pending Orders
Samples To Collect
Samples Received
Processing
Pending Results
Pending Verification
Pending Finalization
Rejected Samples
```

---

# 18. RADIOLOGIST DASHBOARD

Cards:

```text
Scheduled Studies
In Progress
Pending Reports
Draft Reports
Preliminary Reports
Pending Finalization
```

Quick actions:

```text
Open Study
Open Viewer
Write Report
Finalize Report
```

---

# 19. BILLING DASHBOARD

Focus:

```text
Today's Bills
Paid
Partially Paid
Outstanding
Refund Requests
Today's Collection
```

Important:

**Patient Billing dashboard mein SaaS Billing nahi dikhana.**

---

# 20. PATIENT DASHBOARD

Patient portal:

```text
Upcoming Appointments
Recent Visits
Latest Lab Reports
Latest Radiology Reports
Prescriptions
Outstanding Bills
Recent Payments
Documents
Notifications
```

---

# 21. PATIENT LIST

URL:

```text
/patients
```

Columns:

```text
UHID
Name
Age
Gender
Mobile
Last Visit
Status
Actions
```

Actions:

```text
View
Edit
Appointments
Visits
Billing
Documents
```

Search:

```text
UHID
Name
Mobile
Identifier
```

---

# 22. PATIENT REGISTRATION

Form sections:

### Personal

```text
First Name
Middle Name
Last Name
DOB
Gender
Blood Group
```

### Contact

```text
Mobile
Email
Address
City
State
Postal Code
```

### Identifiers

```text
Government ID
Other Identifier
```

### Consent

Required consent according to configured policy.

---

# 23. DUPLICATE PATIENT WARNING

Registration ke time system existing patients search karega.

Example:

```text
Possible existing patient found

UHID: UHID-000123
Name: Rahul Sharma
Mobile: XXXXXXXX90
DOB: 12-05-1990
```

Actions:

```text
Use Existing Patient
Continue New Registration
```

Duplicate creation prevent/flag business rules ke according hoga.

---

# 24. PATIENT PROFILE

Tabs:

```text
Overview
Appointments
OPD Visits
Clinical
Prescriptions
Laboratory
Radiology
IPD
Billing
Payments
Documents
Consents
Audit/Activity
```

User ko sirf authorized tabs dikhaye jayenge.

---

# 25. PATIENT TIMELINE

Chronological clinical/business timeline:

```text
Appointment
Check-in
OPD Visit
Vitals
Consultation
Diagnosis
Prescription
Lab Order
Lab Result
Radiology Study
Admission
Discharge
Bill
Payment
Document
```

Sensitive information permission ke according display hogi.

---

# 26. DOCTOR LIST

Columns:

```text
Doctor
Department
Specialization
Branches
Status
Today's Schedule
Actions
```

---

# 27. DOCTOR PROFILE

Tabs:

```text
Profile
Branches
Departments
Fees
Schedules
Leaves
Blocked Slots
Appointments
```

---

# 28. APPOINTMENT CALENDAR

Views:

```text
Day
Week
Month
```

Filters:

```text
Doctor
Department
Branch
Appointment Type
Status
```

Calendar slot click:

```text
Book Appointment
```

---

# 29. BOOK APPOINTMENT

Flow:

```text
Select Patient
      ↓
Select Branch
      ↓
Select Department
      ↓
Select Doctor
      ↓
Select Appointment Type
      ↓
Select Date
      ↓
Load Availability
      ↓
Select Slot
      ↓
Confirm
```

Backend final slot availability validate karega.

---

# 30. APPOINTMENT DETAILS

Display:

```text
Patient
Doctor
Department
Branch
Date
Time
Appointment Type
Status
Notes
Created By
```

Actions according to state:

```text
Confirm
Check-in
Cancel
No-show
Complete
```

---

# 31. OPD QUEUE SCREEN

URL:

```text
/opd/queue
```

Columns:

```text
Token
Patient
Appointment
Doctor
Waiting Since
Status
Actions
```

Actions:

```text
Call
Start Consultation
View Patient
```

---

# 32. OPD CONSULTATION SCREEN

Layout:

```text
Patient Summary
       ↓
Vitals
       ↓
Clinical Notes
       ↓
Diagnosis
       ↓
Prescription
       ↓
Lab Orders
       ↓
Radiology Orders
       ↓
Follow-up
```

Doctor ko clinical workflow ek single workspace mein milega.

---

# 33. CLINICAL NOTES UI

Sections:

```text
Chief Complaint
History
Examination
Assessment
Plan
Additional Notes
```

Actions:

```text
Save Draft
Finalize
Amend
```

Finalized clinical record silently overwrite nahi hoga.

---

# 34. DIAGNOSIS UI

Search:

```text
Diagnosis Name
Code
```

Add:

```text
Diagnosis
Status
Notes
```

Possible statuses:

```text
SUSPECTED
ACTIVE
RESOLVED
```

---

# 35. PRESCRIPTION UI

Header:

```text
Patient
Doctor
Visit
Date
```

Items:

```text
Medicine
Dosage
Frequency
Route
Duration
Instructions
```

Actions:

```text
Save Draft
Activate
Complete
Cancel
Print
```

---

# 36. IPD DASHBOARD

Display:

```text
Total Admissions
Current Patients
Available Beds
Occupied Beds
Reserved Beds
Discharges Today
```

---

# 37. BED MANAGEMENT SCREEN

Visual structure:

```text
Ward
  ↓
Room
  ↓
Bed
```

Bed states:

```text
AVAILABLE
RESERVED
OCCUPIED
MAINTENANCE
BLOCKED
```

Colors may be assigned by UI theme, but state labels must also be textual for accessibility.

---

# 38. ADMISSION SCREEN

Sections:

```text
Patient
Admission Type
Doctor
Department
Ward
Room
Bed
Admission Date
Reason
Notes
```

---

# 39. BED TRANSFER UI

Flow:

```text
Current Bed
     ↓
Select New Ward
     ↓
Select Room
     ↓
Select Available Bed
     ↓
Confirm Transfer
```

Backend transaction:

```text
Release Old Assignment
        +
Create New Assignment
```

---

# 40. DISCHARGE UI

Sections:

```text
Admission Summary
Diagnosis
Treatment Summary
Discharge Condition
Instructions
Follow-up
Doctor
Documents
```

Actions:

```text
Save Draft
Finalize Discharge
```

Finalization requires appropriate permission.

---

# 41. LAB DASHBOARD UI

Tabs:

```text
Orders
Samples
Processing
Results
Verification
Finalization
Reports
Rejected Samples
```

---

# 42. LAB ORDER SCREEN

Display:

```text
Order Number
Patient
Doctor
Priority
Tests
Status
```

Actions:

```text
Collect Sample
Receive Sample
Process
Enter Result
Verify
Finalize
```

Only valid actions for current state appear.

---

# 43. SAMPLE COLLECTION UI

Display:

```text
Patient
Order
Sample Type
Barcode
Collection Date/Time
Collected By
```

Action:

```text
Collect
```

Rejected sample:

```text
Reject
Reason
```

Recollection creates a new sample.

---

# 44. LAB RESULT UI

Result entry:

```text
Test
Parameter
Value
Unit
Reference Range
Flag
Comments
```

Actions:

```text
Save
Verify
Finalize
Amend
```

---

# 45. LAB REPORT UI

Display:

```text
Patient
Order
Tests
Results
Verified By
Finalized By
Date
```

Actions:

```text
Preview
Generate PDF
Download
Print
Portal Availability
```

---

# 46. RADIOLOGY DASHBOARD

Tabs:

```text
Orders
Scheduled
In Progress
Completed
Reports
Finalization
```

---

# 47. RADIOLOGY STUDY SCREEN

Display:

```text
Patient
Accession Number
Procedure
Modality
Study Date
Status
```

Actions:

```text
Open Study
Open Viewer
Write Report
Finalize
```

---

# 48. DICOM VIEWER

Viewer access flow:

```text
HMS Login
   ↓
Permission Check
   ↓
Patient/Study Authorization
   ↓
PACS Authorization
   ↓
Generate Controlled Viewer Access
   ↓
Open Viewer
```

Frontend must never expose permanent PACS credentials.

---

# 49. RADIOLOGY REPORT UI

Sections:

```text
Clinical Information
Technique
Findings
Impression
Recommendations
```

States:

```text
DRAFT
PRELIMINARY
FINALIZED
AMENDED
```

---

# 50. PATIENT BILLING UI

Main menu:

```text
Patient Billing
```

Not:

```text
Billing
  ├── Patient
  └── SaaS
```

Instead clear separation:

```text
Patient Billing
SaaS Billing
```

---

# 51. PATIENT BILL SCREEN

Display:

```text
Bill Number
Patient
Date
Gross Amount
Discount
Tax
Round Off
Grand Total
Paid
Balance
Status
```

---

# 52. CREATE PATIENT BILL

Flow:

```text
Select Patient
      ↓
Select Charges
      ↓
Calculate Gross
      ↓
Apply Patient Discount
      ↓
Calculate Patient Tax
      ↓
Round Off
      ↓
Grand Total
      ↓
Issue Bill
```

Frontend displays server-calculated totals.

---

# 53. PATIENT PAYMENT SCREEN

Methods may include configured:

```text
Cash
Card
UPI
Bank Transfer
Online Gateway
Other configured method
```

Payment flow:

```text
Bill
 ↓
Payment
 ↓
Transaction
 ↓
Gateway/Provider
 ↓
Success/Failure
 ↓
Receipt
```

---

# 54. REFUND UI

Refund request:

```text
Payment
Refund Amount
Reason
Method
Notes
```

Backend validates:

```text
Refund <= Successful Paid Amount - Already Refunded
```

High-risk permission required.

---

# 55. SaaS ADMIN UI

SaaS billing completely separate:

```text
SaaS Dashboard
Organizations
Plans
Features
Subscriptions
Invoices
Payments
Coupons
Refunds
Taxes
Reports
```

SaaS Billing screens are available only to SUPER_ADMIN and COMPANY_ADMIN. No hospital role or PATIENT may access them.

---

# 56. PLAN MANAGEMENT

Screen:

```text
Plans
```

Columns:

```text
Plan
Price
Billing Cycle
Features
Status
```

Plan details:

```text
Name
Description
Price
Currency
Billing Cycle
Trial Days
Features
Status
```

---

# 57. FEATURE MANAGEMENT

Features:

```text
OPD
IPD
LAB
RADIOLOGY
DICOM
PATIENT_PORTAL
REPORTS
...
```

Plan-feature mapping UI:

```text
Plan
   ↓
Feature list
   ↓
Enable / Disable
```

---

# 58. SUBSCRIPTION SCREEN

Display:

```text
Organization
Branch
Plan
Status
Start Date
End Date
Trial
Grace Period
Next Billing Date
```

States:

```text
TRIAL
ACTIVE
PAUSED
EXPIRED
CANCELLED
```

---

# 59. SAAS BILLING UI

Screens:

```text
Invoices
Invoice Details
Payments
Transactions
Coupons
Refunds
Receipts
Tax
```

Again:

**No patient billing data in SaaS billing screens.**

---

# 60. NOTIFICATION CENTER

Header bell:

```text
Unread Count
```

Notification screen:

```text
All
Unread
```

Notification detail:

```text
Title
Message
Created At
Status
Action
```

---

# 61. DOCUMENT MANAGEMENT

Documents grouped by business context:

```text
Patient Documents
Clinical Documents
Lab Reports
Radiology Reports
Discharge Documents
Billing Receipts
```

Actions:

```text
View
Download
Print
```

Access must be permission-controlled.

---

# 62. REPORTING UI

Hospital reports:

```text
OPD
Appointments
Patients
Doctors
IPD
Occupancy
Laboratory
Radiology
Billing
Collections
Outstanding
Refunds
Taxes
```

Filters:

```text
Date Range
Branch
Department
Doctor
Status
```

Export:

```text
PDF
Excel
CSV
```

Large reports use asynchronous export.

---

# 63. AUDIT LOG UI

Display:

```text
Timestamp
User
Branch
Module
Action
Entity
Patient
IP Address
Request ID
```

Sensitive values must be masked where appropriate.

---

# 64. USER MANAGEMENT UI

User list:

```text
Name
Email
Role
Branch
Department
Status
Last Login
```

Actions:

```text
View
Edit
Assign Role
Assign Branch
Assign Department
Disable
Reset Password
```

---

# 65. ROLE MANAGEMENT UI

Role screen:

```text
Role Name
Scope
Permissions
Users
Status
```

Permission matrix:

```text
Module
   ↓
Resource
   ↓
Action
```

Example:

```text
PATIENT
 ├── VIEW
 ├── CREATE
 ├── UPDATE
 └── ARCHIVE
```

---

# 66. SETTINGS

Hospital settings:

```text
Hospital Profile
Contact
Address
Timezone
Currency
Tax Configuration
Numbering
Notification Settings
```

Branch settings:

```text
Branch Profile
Address
Contact
Working Hours
Holiday
Numbering
```

---

# 67. GLOBAL SEARCH

Search may include authorized:

```text
Patients
UHID
Appointments
Doctors
Visits
Admissions
Bills
Lab Orders
Radiology Studies
```

Search results must obey tenant + branch + permission + resource ownership.

---

# 68. COMMON TABLE FEATURES

All major tables should support:

```text
Search
Filter
Sort
Pagination
Column visibility
Refresh
Export where permitted
```

---

# 69. COMMON FORM BEHAVIOR

Forms must support:

```text
Validation
Required fields
Field-level errors
Server errors
Unsaved changes warning
Loading
Success
Failure
Retry
```

---

# 70. LOADING STATES

Every async page should have appropriate loading UI.

Avoid blank screens.

Examples:

```text
Skeleton
Spinner
Loading button
Table skeleton
```

---

# 71. EMPTY STATES

Example:

```text
No appointments found.
```

with useful action:

```text
Book Appointment
```

Empty state should not look like an error.

---

# 72. ERROR STATES

Example:

```text
Unable to load appointments.
```

Actions:

```text
Retry
```

If authorization failure:

```text
You do not have permission to access this resource.
```

---

# 73. FEATURE DISABLED STATE

If subscription does not include a feature:

```text
Laboratory is not enabled for this branch's subscription.
```

Optional:

```text
Contact administrator
```

Frontend should not fabricate feature access.

---

# 74. CONFIRMATION DIALOGS

High-risk operations require confirmation:

```text
Delete/Archive
Cancel appointment
Reject sample
Finalize lab result
Amend clinical note
Finalize radiology report
Discharge patient
Refund
Disable user
Change role
Change permissions
```

---

# 75. RESPONSIVE DESIGN

Support:

```text
Desktop
Tablet
Mobile
```

Internal hospital desktop screens may prioritize desktop.

Patient portal must be fully mobile-friendly.

---

# 76. ACCESSIBILITY

UI should support:

```text
Keyboard navigation
Readable labels
ARIA where required
Focus management
Accessible errors
Non-color-only status indicators
```

---

# 77. FRONTEND STATE MANAGEMENT

Server state:

```text
TanStack Query
```

Local UI state:

```text
React state/hooks
```

Global state only where necessary:

```text
Auth
Current user
Current organization
Current branch
Permissions
Feature flags
```

Do not put all server data into global state.

---

# 78. API CLIENT

Central API client should handle:

```text
Base URL
Authorization
Refresh token
Request ID
Error normalization
Timeout
Retry policy
```

Example conceptual flow:

```text
Frontend
   ↓
API Client
   ↓
Access Token
   ↓
Backend
```

401 handling:

```text
Access Token Expired
       ↓
Refresh Token
       ↓
Retry Original Request
```

If refresh fails:

```text
Logout
→ Login Screen
```

---

# 79. FRONTEND SECURITY

Never store:

```text
Passwords
PACS credentials
Payment gateway secret
Database credentials
Private signing keys
```

in frontend.

Never trust:

```text
role
permission
organizationId
branchId
patientId
```

from browser as proof of authorization.

---

# 80. ROUTE GUARDS

Routes can use:

```text
AuthenticatedRoute
PermissionRoute
FeatureRoute
BranchAccessRoute
PatientPortalRoute
```

Example:

```text
/admin/users
```

requires:

```text
Authentication
+
USER_VIEW
+
correct organization
```

But backend still verifies everything.

---

# 81. ROLE-SPECIFIC NAVIGATION

Example receptionist:

```text
Dashboard
Patients
Appointments
OPD
```

Doctor:

```text
Dashboard
Patients
Appointments
OPD
Clinical
Laboratory
Radiology
```

Lab technician:

```text
Dashboard
Laboratory
Patients (limited)
```

Radiologist:

```text
Dashboard
Radiology
DICOM
Patients (authorized)
```

Billing:

```text
Dashboard
Patient Billing
Patients (limited)
Reports
```

---

# 82. PATIENT PORTAL NAVIGATION

```text
Home
Appointments
Visits
Prescriptions
Laboratory
Radiology
Documents
Bills
Payments
Notifications
Profile
```

Patient portal never shows:

```text
Other patients
Internal users
Hospital SaaS billing
Internal audit logs
Internal permissions
```

---

# 83. FRONTEND AUDIT EVENTS

Frontend can generate UI telemetry, but authoritative audit is backend-generated.

Important actions must reach backend and backend creates audit record.

---

# 84. PRINT/PDF

UI may provide:

```text
Print
Preview
Download PDF
```

But official business documents should be generated by controlled backend/document services.

Examples:

```text
Patient Receipt
Lab Report
Radiology Report
Discharge Summary
Invoice
```

---

# 85. NOTIFICATION UX

Business event:

```text
Appointment Confirmed
```

may create:

```text
In-app notification
SMS
Email
```

depending on configuration.

Frontend only displays notification state; delivery is backend responsibility.

---

# 86. PERFORMANCE RULES

Target:

```text
Simple page load/API: ≤ 300ms where practical
CRUD: ≤ 500ms
Search: ≤ 500ms
Complex query: ≤ 1 sec
Dashboard: ≤ 2 sec
```

Large data:

```text
Pagination
Lazy loading
Debounced search
Server-side filtering
Async export
```

---

# 87. FRONTEND TESTING

Required:

```text
Unit Tests
Component Tests
Integration Tests
Route Tests
Permission Tests
E2E Tests
Responsive Tests
Accessibility Tests
```

Critical E2E:

```text
Login
Branch Selection
Patient Registration
Appointment
OPD
Lab
Radiology
DICOM
Admission
Discharge
Patient Billing
Payment
Refund
Patient Portal
```

---

# 88. FRONTEND DEFINITION OF DONE

A screen is complete only when:

```text
✓ Correct route
✓ Correct permission
✓ Correct feature check
✓ Correct API integration
✓ Validation
✓ Loading state
✓ Empty state
✓ Error state
✓ Success state
✓ Responsive UI
✓ Accessibility basics
✓ Unauthorized handling
✓ API error handling
✓ Tests
```

---

# 89. COMPLETE FRONTEND FLOW

```text
Login
  ↓
Authentication
  ↓
Organization
  ↓
Branch Selection
  ↓
Permission Loading
  ↓
Feature Loading
  ↓
Role Dashboard
  ↓
Module
  ↓
Screen
  ↓
API
  ↓
Backend Authorization
  ↓
Business Operation
  ↓
Response
  ↓
UI Update
  ↓
Notification / Audit
```

---

# 90. FINAL FRONTEND RULE

**Frontend ka kaam user experience aur workflow provide karna hai.**

**Backend ka kaam actual security, authorization, tenant isolation, business rules, state transitions aur financial calculations enforce karna hai.**

Isliye:

```text
Frontend Permission
        ≠
Backend Permission
```

 
 