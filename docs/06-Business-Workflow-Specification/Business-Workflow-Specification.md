# 📘 DOCUMENT #6 — COMPLETE BUSINESS WORKFLOW SPECIFICATION

**Project:** Hospital Management System SaaS  
**Architecture:** Multi-Tenant Modular Monolith  
**Backend:** Spring Boot  
**Database:** PostgreSQL  
**API:** REST `/api/v1`  
**Status:** Final Business Workflow Specification

---

# 1. BUSINESS MODEL

System hierarchy:

```text
SaaS Company
      ↓
Organization / Hospital
      ↓
Branch
      ↓
Departments
      ↓
Users / Doctors / Staff
      ↓
Patients
      ↓
Hospital Operations
```

Important:

```text
Company ≠ Organization ≠ Branch ≠ Patient
```

---

# 2. TENANT MODEL

Example:

```text
Company
 ├── Hospital A
 │    ├── Branch A1
 │    └── Branch A2
 │
 └── Hospital B
      ├── Branch B1
      └── Branch B2
```

Hospital A ko Hospital B ka data kabhi access nahi milega.

---

# 3. PATIENT OWNERSHIP MODEL

Patient:

```text
Organization-level
```

Branch-level nahi.

Example:

```text
Hospital A
 ├── Branch A1
 │     └── Patient P100
 │
 └── Branch A2
       └── Same Patient P100
```

Patient ka same UHID organization ke andar maintain hoga.

---

# 4. SUBSCRIPTION MODEL

Subscription:

```text
Branch-level
```

Example:

```text
Hospital A
 ├── Branch A1 → Premium
 └── Branch A2 → Basic
```

Isliye Branch A1 mein enabled feature Branch A2 mein automatically enabled nahi hoga.

---

# 5. SAAS ONBOARDING FLOW

Complete flow:

```text
SaaS Company
      ↓
Create Organization
      ↓
Create Branch
      ↓
Select Plan
      ↓
Create Subscription
      ↓
Create SaaS Invoice
      ↓
Payment
      ↓
Payment Success
      ↓
Subscription ACTIVE
      ↓
Features Enabled
      ↓
Hospital Ready
```

---

# 6. CREATE ORGANIZATION

Company Admin:

```text
Create Hospital
```

System creates:

```text
Organization
```

Required:

```text
Organization Name
Code
Contact
Address
Status
```

---

# 7. CREATE FIRST BRANCH

Organization ke andar first branch:

```text
Main Branch
```

System creates:

```text
Branch
Branch Settings
```

Default configuration initialized hoti hai.

---

# 8. SUBSCRIPTION CREATION

Select:

```text
Plan
Billing Cycle
Start Date
Trial
```

System:

```text
Plan → Features
```

calculate karta hai.

---

# 9. SaaS INVOICE

Subscription ke financial obligation ke liye:

```text
SaaS Invoice
```

create hota hai.

Important:

**SaaS Invoice patient bill nahi hai.**

---

# 10. SaaS PAYMENT

Payment:

```text
SaaS Invoice
      ↓
SaaS Payment
      ↓
SaaS Payment Transaction
      ↓
Gateway
```

Success:

```text
Payment SUCCESS
```

Failure:

```text
Payment FAILED
```

Retry ke liye new transaction create ho sakti hai.

---

# 11. SUBSCRIPTION ACTIVATION

Successful payment ke baad:

```text
Subscription
TRIAL
      ↓
ACTIVE
```

Feature access available hota hai.

---

# 12. HOSPITAL INITIAL SETUP

Hospital Admin setup:

```text
Departments
Doctors
Appointment Types
Visit Types
Services
Wards
Rooms
Beds
Settings
Holidays
Numbering
```

---

# 13. DEPARTMENT SETUP

Example:

```text
General Medicine
Cardiology
Radiology
Pathology
Emergency
```

Departments branch-specific hain.

---

# 14. DOCTOR ONBOARDING

Flow:

```text
Create User
      ↓
Assign DOCTOR Role
      ↓
Create Doctor Profile
      ↓
Assign Branch
      ↓
Assign Department
      ↓
Configure Fee
      ↓
Configure Schedule
```

---

# 15. DOCTOR SCHEDULE

Example:

```text
Monday
10:00–14:00
General OPD
```

System checks:

```text
Schedule
Leave
Blocked Slot
Holiday
Existing Appointment
```

---

# 16. PATIENT REGISTRATION FLOW

Receptionist:

```text
Search Patient
```

System checks:

```text
UHID
Mobile
Name
DOB
Identifiers
```

If existing:

```text
Existing Patient
      ↓
Use Existing UHID
```

If new:

```text
Create Patient
      ↓
Generate UHID
```

---

# 17. UHID RULE

UHID:

```text
Organization-specific
```

Example:

```text
HOSP-A
UHID-000001
```

Same patient multiple branches mein same UHID use karega.

---

# 18. APPOINTMENT FLOW

```text
Patient
   ↓
Branch
   ↓
Department
   ↓
Doctor
   ↓
Appointment Type
   ↓
Date
   ↓
Available Slot
   ↓
Appointment Created
```

Initial state:

```text
BOOKED
```

---

# 19. SLOT VALIDATION

Appointment create karte waqt backend checks:

```text
Doctor Schedule
+
Doctor Leave
+
Blocked Slot
+
Holiday
+
Existing Appointment
+
Branch
+
Appointment Type
```

Agar conflict:

```text
409 APPOINTMENT_SLOT_UNAVAILABLE
```

---

# 20. APPOINTMENT STATES

```text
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
```

Alternative:

```text
BOOKED → CANCELLED
CONFIRMED → CANCELLED
CHECKED_IN → NO_SHOW
```

Only valid transitions allowed.

---

# 21. APPOINTMENT CONFIRMATION

Staff:

```text
Confirm Appointment
```

System:

```text
BOOKED → CONFIRMED
```

Optional notification:

```text
SMS
Email
Portal
```

---

# 22. PATIENT CHECK-IN

Patient arrives.

Receptionist:

```text
Check-in
```

System:

```text
Appointment → CHECKED_IN
```

Then:

```text
Create OPD Visit
```

---

# 23. WALK-IN PATIENT

Walk-in appointment ke bina aa sakta hai.

Flow:

```text
Patient
 ↓
Search/Register
 ↓
Create OPD Visit
 ↓
WAITING
```

Appointment ID:

```text
NULL
```

---

# 24. OPD FLOW

```text
Patient Check-in
      ↓
OPD Visit
      ↓
Waiting Queue
      ↓
Doctor Calls Patient
      ↓
Consultation
```

---

# 25. OPD QUEUE

Queue entry contains:

```text
Token
Patient
Doctor
Visit
Waiting Time
Priority if configured
Status
```

---

# 26. START CONSULTATION

Doctor:

```text
Start Consultation
```

System:

```text
WAITING
   ↓
IN_CONSULTATION
```

---

# 27. VITALS

Vitals may be entered by authorized staff:

```text
Temperature
Blood Pressure
Pulse
Respiratory Rate
SpO2
Weight
Height
Other configured vitals
```

Vitals patient clinical history ka part ban sakte hain.

---

# 28. CONSULTATION FLOW

Doctor reviews:

```text
Patient History
Previous Visits
Vitals
Lab Reports
Radiology Reports
Previous Prescriptions
```

Then enters:

```text
Clinical Notes
Diagnosis
Prescription
```

---

# 29. DIAGNOSIS FLOW

Doctor:

```text
Search Diagnosis
      ↓
Select Master
      ↓
Save Patient Diagnosis
```

Actual diagnosis record mein snapshot:

```text
Code
Name
Status
```

store kiya jayega.

---

# 30. PRESCRIPTION FLOW

```text
Create Prescription
      ↓
Add Items
      ↓
Dosage
      ↓
Frequency
      ↓
Duration
      ↓
Instructions
      ↓
Activate
```

---

# 31. LAB ORDER FROM OPD

Doctor:

```text
Order Lab Test
```

Flow:

```text
Consultation
   ↓
Lab Order
   ↓
Lab Order Items
   ↓
Sample
```

---

# 32. RADIOLOGY ORDER FROM OPD

Doctor:

```text
Order Radiology
```

Flow:

```text
Consultation
   ↓
Radiology Order
   ↓
Scheduling
   ↓
Study
   ↓
PACS/DICOM
```

---

# 33. COMPLETE OPD

Doctor finishes:

```text
Consultation Complete
```

System:

```text
IN_CONSULTATION
       ↓
COMPLETED
```

Possible next action:

```text
Follow-up Appointment
Lab
Radiology
Admission
No further action
```

---

# 34. LAB COMPLETE FLOW

```text
Lab Order
   ↓
Order Items
   ↓
Sample Collection
   ↓
Sample Received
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
Document
   ↓
Patient Portal
```

---

# 35. LAB SAMPLE COLLECTION

Technician:

```text
Collect Sample
```

System records:

```text
Sample Type
Barcode
Collection Time
Collected By
```

State:

```text
PENDING → COLLECTED
```

---

# 36. SAMPLE RECEIVING

Lab:

```text
Receive Sample
```

State:

```text
COLLECTED → RECEIVED
```

---

# 37. SAMPLE REJECTION

If unsuitable:

```text
Reject Sample
```

System requires:

```text
Rejection Reason
```

Sample remains in history.

Recollection:

```text
NEW SAMPLE
```

Old sample is not silently overwritten.

---

# 38. LAB RESULT FLOW

Technician:

```text
Enter Result
```

Then:

```text
RESULT_ENTERED
      ↓
VERIFIED
      ↓
FINALIZED
```

---

# 39. LAB AMENDMENT

Finalized result correction:

```text
FINALIZED
    ↓
AMENDED
```

Old value/history remains auditable.

No silent overwrite.

---

# 40. LAB REPORT

After finalization:

```text
Generate Report
```

Then:

```text
PDF
 ↓
Document
 ↓
Portal
```

---

# 41. RADIOLOGY COMPLETE FLOW

```text
Radiology Order
      ↓
Scheduled
      ↓
Patient Arrives
      ↓
Study Started
      ↓
Imaging Performed
      ↓
PACS
      ↓
DICOM Metadata
      ↓
Study Completed
      ↓
Radiologist
      ↓
Report
      ↓
Finalization
      ↓
Patient Portal
```

---

# 42. DICOM FLOW

Important architecture:

```text
HMS
 ↓
Radiology Study
 ↓
PACS
 ↓
DICOM Study
 ↓
DICOM Series
 ↓
DICOM Instances
```

Actual image files:

```text
PACS
```

PostgreSQL:

```text
Metadata
UIDs
References
```

---

# 43. DICOM UID RELATIONSHIP

```text
Radiology Order
      ↓
Accession Number
      ↓
DICOM Study Instance UID
      ↓
Series Instance UID
      ↓
SOP Instance UID
```

Accession Number and Study UID same cheez nahi hain.

---

# 44. RADIOLOGY REPORT

Radiologist:

```text
Open Study
   ↓
Open DICOM Viewer
   ↓
Review Images
   ↓
Write Report
   ↓
Preliminary / Draft
   ↓
Finalize
```

---

# 45. RADIOLOGY REPORT AMENDMENT

Final report correction:

```text
FINALIZED
    ↓
AMENDED
```

Amendment audited hoga.

---

# 46. IPD ADMISSION FLOW

Admission decision:

```text
Doctor
   ↓
Admission Request
   ↓
Admission Created
   ↓
Bed Availability
   ↓
Bed Assignment
```

---

# 47. BED ASSIGNMENT

```text
Ward
 ↓
Room
 ↓
Bed
```

System checks:

```text
Bed Available?
Branch correct?
Already assigned?
Maintenance?
Blocked?
```

If valid:

```text
Bed → OCCUPIED
```

---

# 48. IPD TREATMENT FLOW

During admission:

```text
Admission
 ↓
Doctors
 ↓
Clinical Care
 ↓
Lab
 ↓
Radiology
 ↓
Patient Charges
 ↓
Interim Billing
```

---

# 49. BED TRANSFER

Transfer:

```text
Current Bed
     ↓
Release Old Assignment
     ↓
Select New Available Bed
     ↓
Create New Assignment
```

Never simply overwrite old bed assignment.

---

# 50. IPD BILLING

During admission, charges may accumulate:

```text
Room
Bed
Services
Lab
Radiology
Other configured hospital charges
```

These become:

```text
Patient Charges
```

Later billing:

```text
Charges
 ↓
Bill
```

---

# 51. DISCHARGE FLOW

```text
Doctor
 ↓
Discharge Draft
 ↓
Summary
 ↓
Instructions
 ↓
Follow-up
 ↓
Finalize
```

Finalization transaction:

```text
Discharge → FINALIZED
Admission → DISCHARGED
Bed Assignment → RELEASED
Bed → AVAILABLE
```

---

# 52. PATIENT BILLING FLOW

Core:

```text
Hospital Service
      ↓
Patient Charge
      ↓
Patient Bill Item
      ↓
Patient Bill
      ↓
Discount
      ↓
Tax
      ↓
Round Off
      ↓
Grand Total
      ↓
Payment
      ↓
Receipt
```

---

# 53. PATIENT BILL CALCULATION

Formula:

```text
Gross Amount
    -
Patient Discount
    =
Taxable Amount
    +
Patient Tax
    =
Net Amount
    +
/- Round Off
    =
Grand Total
```

Server final calculation karega.

---

# 54. PATIENT PAYMENT

```text
Patient Bill
      ↓
Patient Payment
      ↓
Payment Transaction
      ↓
Payment Method/Gateway
      ↓
SUCCESS
      ↓
Receipt
```

---

# 55. PAYMENT FAILURE

```text
Payment
 ↓
Transaction
 ↓
FAILED
```

Bill automatically paid nahi hoga.

Retry:

```text
NEW TRANSACTION
```

old failed transaction overwrite nahi hogi.

---

# 56. PARTIAL PAYMENT

Example:

```text
Bill = ₹10,000
Paid = ₹4,000
Balance = ₹6,000
```

Bill:

```text
PARTIALLY_PAID
```

---

# 57. FULL PAYMENT

```text
Bill = ₹10,000
Paid = ₹10,000
Balance = ₹0
```

Bill:

```text
PAID
```

---

# 58. PATIENT REFUND

Flow:

```text
Refund Request
      ↓
Authorization
      ↓
Approval
      ↓
Refund Processing
      ↓
Refund Transaction
      ↓
Receipt/Record
```

Maximum:

```text
Refund ≤ Successful Paid - Already Refunded
```

---

# 59. SaaS BILLING FLOW

Separate domain:

```text
Subscription
      ↓
SaaS Invoice
      ↓
SaaS Discount/Coupon
      ↓
SaaS Tax
      ↓
SaaS Payment
      ↓
SaaS Transaction
      ↓
SaaS Receipt
```

Patient billing se completely separate.

---

# 60. SaaS COUPON FLOW

```text
Coupon Created
      ↓
Coupon ACTIVE
      ↓
Applied to Eligible SaaS Invoice
      ↓
Usage Recorded
      ↓
Usage Limit Checked
```

Patient billing mein SaaS coupon use nahi hoga.

---

# 61. SUBSCRIPTION EXPIRY

Example:

```text
ACTIVE
  ↓
Invoice overdue
  ↓
Grace period
  ↓
PAUSED
  ↓
EXPIRED
```

Allowed subscription states are TRIAL, ACTIVE, PAUSED, EXPIRED, and CANCELLED only.

TRIAL → ACTIVE
ACTIVE → PAUSED
ACTIVE → EXPIRED
ACTIVE → CANCELLED
PAUSED → ACTIVE
PAUSED → EXPIRED
PAUSED → CANCELLED

EXPIRED and CANCELLED are terminal. Renewal after EXPIRED creates a new subscription according to business rules; it does not reactivate the expired subscription. Historical data access may continue according to policy, while new feature-dependent operations may be blocked.

SaaS Billing access is restricted to SUPER_ADMIN and COMPANY_ADMIN only; hospital roles and PATIENT have no access.
---

# 62. FEATURE ACCESS FLOW

Every protected feature:

```text
Request
 ↓
Authenticated?
 ↓
Organization valid?
 ↓
Branch valid?
 ↓
User has branch access?
 ↓
Permission?
 ↓
Feature enabled?
 ↓
Subscription valid?
 ↓
Business rule?
 ↓
ALLOW
```

Any failure:

```text
DENY
```

---

# 63. NOTIFICATION FLOW

Business event:

```text
Appointment Confirmed
```

Then:

```text
Event
 ↓
Notification Decision
 ↓
Template
 ↓
Notification Record
 ↓
Queue
 ↓
Provider
 ↓
Delivery
 ↓
Notification Log
```

Notification failure se main business transaction rollback nahi hogi.

---

# 64. DOCUMENT FLOW

Example lab report:

```text
Lab Result Finalized
      ↓
Generate PDF
      ↓
Object Storage
      ↓
Document
      ↓
Document Version
      ↓
Portal Access
```

Actual file database mein store karna required nahi.

---

# 65. PATIENT PORTAL FLOW

Patient:

```text
Login
 ↓
Own Patient Account
 ↓
Own Patient Record
```

Can view:

```text
Appointments
Visits
Prescriptions
Lab Reports
Radiology Reports
DICOM Studies
Discharge Documents
Bills
Payments
Receipts
Documents
Notifications
```

---

# 66. PATIENT OWNERSHIP CHECK

Patient portal request:

```text
GET /portal/bills/123
```

Backend checks:

```text
Logged-in Patient
       ↓
Bill Patient
       ↓
Same Patient?
```

If not:

```text
403 ACCESS_DENIED
```

---

# 67. CROSS-BRANCH PATIENT FLOW

Patient:

```text
Branch A
 ↓
OPD
 ↓
Lab
 ↓
Branch B
 ↓
Appointment
 ↓
Radiology
```

Same organization ke andar patient identity reused hogi.

Branch-specific operational records apne branch ke saath linked rahenge.

---

# 68. CROSS-ORGANIZATION ISOLATION

Hospital A patient:

```text
Patient A
```

Hospital B request:

```text
GET Patient A
```

Result:

```text
NOT FOUND / ACCESS DENIED
```

System ko cross-tenant data leak nahi karna.

---

# 69. AUDIT FLOW

Sensitive operation:

```text
User Action
 ↓
Business Operation
 ↓
Audit Event
```

Audit:

```text
Organization
Branch
User
Patient
Module
Entity
Action
Old Value
New Value
IP
User-Agent
Request ID
Timestamp
```

---

# 70. HIGH-RISK BUSINESS ACTIONS

Special permission required:

```text
Refund
Write-off
Clinical Amendment
Lab Finalization
Lab Amendment
Radiology Finalization
Radiology Amendment
Role Assignment
Permission Change
User Disable
Audit Export
Sensitive Data Export
```

---

# 71. CONCURRENCY RULE

Example:

Do receptionists simultaneously same appointment slot book karte hain.

System must prevent:

```text
Double Booking
```

Database/service-level concurrency control required.

Same rule:

```text
Bed Assignment
Number Generation
Payment Processing
Refund Processing
Coupon Usage
```

---

# 72. NUMBER GENERATION

Never:

```text
MAX(number) + 1
```

Use:

```text
numbering_sequences
```

Examples:

```text
UHID
Appointment Number
OPD Token
Admission Number
Lab Order Number
Accession Number
Bill Number
Receipt Number
Invoice Number
```

Concurrency-safe generation required.

---

# 73. STATE TRANSITION RULE

Example:

```text
Appointment = COMPLETED
```

User cannot:

```text
COMPLETED → BOOKED
```

unless explicitly supported by business workflow.

Invalid:

```text
409 INVALID_STATE_TRANSITION
```

---

# 74. TRANSACTION RULE

Critical business operation should be atomic.

Example admission:

```text
Create Admission
+
Assign Bed
+
Create Admission Doctor
```

Failure hone par inconsistent partial state nahi rehni chahiye.

---

# 75. EVENT / ASYNC RULE

Primary business transaction:

```text
Commit
```

then:

```text
Notification
PDF
Email
SMS
Webhook
Analytics
```

asynchronous ho sakte hain.

Notification failure primary operation ko rollback nahi karega.

---

# 76. COMPLETE PATIENT JOURNEY

```text
Patient Registration
        ↓
Appointment
        ↓
Check-in
        ↓
OPD Visit
        ↓
Vitals
        ↓
Consultation
        ↓
Diagnosis
        ↓
Prescription
        ↓
Lab / Radiology
        ↓
Follow-up / Admission
        ↓
Patient Charges
        ↓
Patient Bill
        ↓
Payment
        ↓
Receipt
        ↓
Documents
        ↓
Patient Portal
        ↓
Notifications
```

---

# 77. COMPLETE IPD JOURNEY

```text
OPD / Doctor Decision
        ↓
Admission
        ↓
Bed Assignment
        ↓
Admission Doctor
        ↓
Clinical Care
        ↓
Lab / Radiology
        ↓
Charges
        ↓
Discharge Draft
        ↓
Discharge Finalization
        ↓
Bed Released
        ↓
Final Billing
        ↓
Payment
        ↓
Discharge Document
        ↓
Portal
```

---

# 78. COMPLETE RADIOLOGY JOURNEY

```text
Doctor Order
      ↓
Radiology Order
      ↓
Schedule
      ↓
Study
      ↓
PACS
      ↓
DICOM
      ↓
Radiologist
      ↓
Report
      ↓
Finalize
      ↓
Document
      ↓
Portal / Authorized Viewer
```

---

# 79. COMPLETE LAB JOURNEY

```text
Doctor Order
      ↓
Lab Order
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
Document
      ↓
Portal
```

---

# 80. COMPLETE PATIENT BILLING JOURNEY

```text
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
```

---

# 81. COMPLETE SaaS JOURNEY

```text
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
Coupon/Discount
 ↓
Tax
 ↓
Payment
 ↓
Transaction
 ↓
Subscription ACTIVE
 ↓
Features Enabled
```

---

# 82. COMPLETE SYSTEM JOURNEY

```text
                    SaaS Company
                         │
                         ▼
                   Organization
                         │
                         ▼
                      Branch
                         │
             ┌───────────┴───────────┐
             ▼                       ▼
          Users                 Subscription
             │                       │
             ▼                       ▼
       Permissions                Features
             │
             ▼
          Patients
             │
       ┌─────┼──────┬──────────┐
       ▼     ▼      ▼          ▼
   Appointment OPD  IPD       Billing
       │       │     │           │
       │       │     │           ▼
       │       ├─────┤        Payment
       │       │     │
       ▼       ▼     ▼
      Lab   Radiology Clinical
               │
               ▼
             DICOM
               │
               ▼
          Documents
               │
               ▼
         Patient Portal
```

---

# 83. BUSINESS DATA OWNERSHIP

| Domain | Owner |
|---|---|
| SaaS Subscription | SaaS Company |
| SaaS Billing | SaaS Company |
| Hospital Operations | Organization/Branch |
| Patient | Organization |
| Appointment | Branch |
| OPD | Branch |
| IPD | Branch |
| Lab | Branch |
| Radiology | Branch |
| Patient Billing | Branch |
| Patient Portal | Patient |
| Audit | Organization/System |
| DICOM Metadata | Hospital system |
| Actual DICOM Images | PACS |
| Documents | Object/File Storage |

---

# 84. GOLDEN BUSINESS RULES

### Rule 1

```text
Patient Billing ≠ SaaS Billing
```

### Rule 2

```text
Patient ≠ User
```

### Rule 3

```text
Appointment ≠ OPD Visit
```

### Rule 4

```text
Accession Number ≠ DICOM Study UID
```

### Rule 5

```text
Payment ≠ Payment Transaction
```

### Rule 6

```text
Subscription ≠ SaaS Invoice
```

### Rule 7

```text
Frontend Authorization ≠ Backend Authorization
```

### Rule 8

```text
Finalized clinical data is amended, not silently overwritten.
```

### Rule 9

```text
Rejected sample remains historical; recollection creates a new sample.
```

### Rule 10

```text
Historical financial/clinical records must preserve snapshots.
```

---

# 85. BUSINESS WORKFLOW DEFINITION OF DONE

Workflow complete tab mana jayega jab:

```text
✓ Actor defined
✓ Starting condition defined
✓ Permission defined
✓ Feature requirement defined
✓ Validation defined
✓ State transition defined
✓ Database records defined
✓ Transaction boundary defined
✓ Failure behavior defined
✓ Audit defined
✓ Notification defined
✓ Document behavior defined
✓ Portal behavior defined
✓ End state defined
```

---

# 86. FINAL WORKFLOW PRINCIPLE

HMS mein koi bhi important operation sirf:

```text
Button Click
      ↓
Database Save
```

nahi hoga.

Correct architecture:

```text
User Action
    ↓
Authentication
    ↓
Tenant Validation
    ↓
Branch Validation
    ↓
Permission
    ↓
Feature
    ↓
Business Rule
    ↓
State Validation
    ↓
Transaction
    ↓
Database
    ↓
Audit
    ↓
Async Events
    ↓
Notification / Document / Portal
```

---
 
 