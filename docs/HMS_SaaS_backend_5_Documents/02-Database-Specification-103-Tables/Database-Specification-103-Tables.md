DOCUMENT 02 ΓÇö HMS SaaS COMPLETE DATABASE SPECIFICATION
Version: 1.0
Status: Γ£à COMPLETE / FINAL / DATABASE AUTHORITY
Database: PostgreSQL 14+
ORM: Spring Data JPA / Hibernate
Migration: Flyway
Canonical Table Count: 103
1. PURPOSE
Ye document HMS SaaS ke complete database architecture ko define karta hai.
Is document mein har table ke liye define kiya jayega:
- Table name
- Purpose
- Columns
- Data types
- Primary key
- Foreign keys
- Unique constraints
- Check constraints
- Indexes
- Relationships
- Tenant scope
- Branch scope
- Lifecycle
- Business rules
- Audit requirements
- Delete/archive rules
- Concurrency requirements
Document 02 database implementation ke liye authoritative specification hai.
2. DATABASE DESIGN PRINCIPLES
2.1 Primary Keys
Business tables ke primary keys ke liye:
UUID

preferred hai.
Example:
id UUID PRIMARY KEY

2.2 Timestamps
Standard fields:
created_at
updated_at

Timezone-aware timestamp use kiya jayega.
Recommended PostgreSQL type:
TIMESTAMPTZ

2.3 Audit User
Jahan applicable ho:
created_by
updated_by

User UUID ko reference karega.
3. TENANT IDENTIFICATION
Tenant hierarchy:
companies
    Γåô
organizations
    Γåô
branches

Most hospital operational records ultimately organization/branch context se related honge.
4. DELETE POLICY
Healthcare aur financial records ke liye physical delete generally avoid kiya jayega.
Prefer:
- ACTIVE
- INACTIVE
- ARCHIVED
- CANCELLED
- VOIDED
- AMENDED
depending on domain.
5. TABLE 01 ΓÇö companies
Purpose
SaaS platform provider/company ko represent karta hai.
Example:
HMS Technologies Pvt Ltd

Main columns
Column	Type	Required	Purpose
id	UUID	YES	Primary key
name	VARCHAR(200)	YES	Company name
legal_name	VARCHAR(250)	NO	Legal name
code	VARCHAR(50)	YES	Unique company code
email	VARCHAR(255)	YES	Primary email
phone	VARCHAR(30)	NO	Phone
website	VARCHAR(255)	NO	Website
address_line1	VARCHAR(255)	NO	Address
address_line2	VARCHAR(255)	NO	Address
city	VARCHAR(100)	NO	City
state	VARCHAR(100)	NO	State
country	VARCHAR(100)	NO	Country
postal_code	VARCHAR(20)	NO	Postal code
timezone	VARCHAR(100)	YES	Company timezone
currency_code	CHAR(3)	YES	Currency
status	VARCHAR(30)	YES	Status
created_at	TIMESTAMPTZ	YES	Created time
updated_at	TIMESTAMPTZ	YES	Updated time


PK
id

Unique
code

Relationships
Company
 ΓööΓöÇΓöÇ Organizations

Rules
- Company code unique.
- Company cannot be deleted if organizations exist.
- Status controls whether company is operational.
6. TABLE 02 ΓÇö organizations
Purpose
Hospital/customer tenant ko represent karta hai.
Example:
ABC Multispeciality Hospital

Main columns
Column	Type	Required
id	UUID	YES
company_id	UUID	YES
name	VARCHAR(250)	YES
legal_name	VARCHAR(300)	NO
code	VARCHAR(50)	YES
registration_number	VARCHAR(100)	NO
email	VARCHAR(255)	YES
phone	VARCHAR(30)	NO
address_line1	VARCHAR(255)	NO
address_line2	VARCHAR(255)	NO
city	VARCHAR(100)	NO
state	VARCHAR(100)	NO
country	VARCHAR(100)	NO
postal_code	VARCHAR(20)	NO
timezone	VARCHAR(100)	YES
currency_code	CHAR(3)	YES
status	VARCHAR(30)	YES
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


FK
company_id ΓåÆ companies.id

Unique
Organization code should be unique within company.
Conceptually:
UNIQUE(company_id, code)

Relationship
Company
   Γåô
Organization

Rules
- Organization is the hospital/customer tenant.
- All hospital data belongs to an organization.
- One organization can have multiple branches.
7. TABLE 03 ΓÇö branches
Purpose
Hospital ke physical locations.
Columns
Column	Type	Required
id	UUID	YES
organization_id	UUID	YES
name	VARCHAR(200)	YES
code	VARCHAR(50)	YES
registration_number	VARCHAR(100)	NO
phone	VARCHAR(30)	NO
email	VARCHAR(255)	NO
address_line1	VARCHAR(255)	NO
address_line2	VARCHAR(255)	NO
city	VARCHAR(100)	NO
state	VARCHAR(100)	NO
country	VARCHAR(100)	NO
postal_code	VARCHAR(20)	NO
timezone	VARCHAR(100)	YES
status	VARCHAR(30)	YES
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


FK
organization_id ΓåÆ organizations.id

Unique
UNIQUE(organization_id, code)

Rules
- Branch belongs to exactly one organization.
- Branch cannot belong to another organization.
- Branch status controls operational access.
- Subscription is attached at branch level.
8. TABLE 04 ΓÇö plans
Purpose
SaaS subscription plans.
Examples:
STARTER
PRO
ENTERPRISE

Columns
Column	Type	Required
id	UUID	YES
company_id	UUID	YES
name	VARCHAR(100)	YES
code	VARCHAR(50)	YES
description	TEXT	NO
billing_cycle	VARCHAR(30)	YES
price	NUMERIC(19,4)	YES
currency_code	CHAR(3)	YES
trial_days	INTEGER	YES
status	VARCHAR(30)	YES
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


FK
company_id ΓåÆ companies.id

Rules
Plan price changes must not alter historical invoices.
9. TABLE 05 ΓÇö features
Purpose
SaaS feature catalogue.
Examples:
OPD
IPD
LAB
RADIOLOGY
DICOM
REPORTING

Columns
Column	Type	Required
id	UUID	YES
code	VARCHAR(100)	YES
name	VARCHAR(150)	YES
description	TEXT	NO
category	VARCHAR(100)	NO
status	VARCHAR(30)	YES
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


Unique
code

Feature code globally unique.
10. TABLE 06 ΓÇö plan_features
Purpose
Plan aur features ke beech many-to-many relationship.
Plan
 Γåô
Plan Features
 Γåô
Feature

Columns
Column	Type	Required
id	UUID	YES
plan_id	UUID	YES
feature_id	UUID	YES
enabled	BOOLEAN	YES
limits_json	JSONB	NO
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


FK
plan_id ΓåÆ plans.id
feature_id ΓåÆ features.id

Unique
UNIQUE(plan_id, feature_id)

11. TABLE 07 ΓÇö subscriptions
Purpose
Branch ka SaaS subscription lifecycle.
Columns
Column	Type	Required
id	UUID	YES
organization_id	UUID	YES
branch_id	UUID	YES
plan_id	UUID	YES
status	VARCHAR(30)	YES
start_at	TIMESTAMPTZ	YES
trial_end_at	TIMESTAMPTZ	NO
current_period_start	TIMESTAMPTZ	NO
current_period_end	TIMESTAMPTZ	NO
cancelled_at	TIMESTAMPTZ	NO
expired_at	TIMESTAMPTZ	NO
price_snapshot	NUMERIC(19,4)	YES
currency_code	CHAR(3)	YES
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


FK
organization_id ΓåÆ organizations.id
branch_id ΓåÆ branches.id
plan_id ΓåÆ plans.id

Rules
- Subscription is branch-level.
- Organization and branch relationship must match.
- Normally one ACTIVE/TRIAL subscription per branch.
- Subscription controls feature entitlement.
- Historical subscription records must remain available.
12. TABLE 08 ΓÇö users
Purpose
Internal application users.
Examples:
- Hospital Owner
- Hospital Admin
- Doctor
- Receptionist
- Lab Technician
- Radiologist
- Billing Staff
Columns
Column	Type	Required
id	UUID	YES
organization_id	UUID	YES
first_name	VARCHAR(100)	YES
middle_name	VARCHAR(100)	NO
last_name	VARCHAR(100)	YES
email	VARCHAR(255)	YES
phone	VARCHAR(30)	NO
employee_code	VARCHAR(100)	NO
status	VARCHAR(30)	YES
last_login_at	TIMESTAMPTZ	NO
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


Important
Password yahan nahi hoga.
Password belongs to:
user_credentials

Rules
Email unique within organization according to authentication policy.
13. TABLE 09 ΓÇö user_credentials
Purpose
Authentication credentials.
Columns
Column	Type	Required
id	UUID	YES
user_id	UUID	YES
password_hash	VARCHAR(500)	YES
failed_attempts	INTEGER	YES
locked_until	TIMESTAMPTZ	NO
password_changed_at	TIMESTAMPTZ	YES
must_change_password	BOOLEAN	YES
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


FK
user_id ΓåÆ users.id

Unique
user_id

Security
Never store:
- plain password
- raw password
- OTP
- access token
14. TABLE 10 ΓÇö refresh_tokens
Purpose
JWT refresh token lifecycle.
Columns
Column	Type	Required
id	UUID	YES
user_id	UUID	YES
token_hash	VARCHAR(500)	YES
expires_at	TIMESTAMPTZ	YES
revoked_at	TIMESTAMPTZ	NO
created_at	TIMESTAMPTZ	YES
last_used_at	TIMESTAMPTZ	NO


Rules
Store only token hash.
Raw refresh token must not be stored.
15. TABLE 11 ΓÇö login_audit_logs
Purpose
Authentication activity.
Columns
Column	Type	Required
id	UUID	YES
user_id	UUID	NO
organization_id	UUID	NO
email_attempted	VARCHAR(255)	NO
event_type	VARCHAR(50)	YES
success	BOOLEAN	YES
failure_reason	VARCHAR(255)	NO
ip_address	VARCHAR(100)	NO
user_agent	TEXT	NO
request_id	VARCHAR(100)	NO
created_at	TIMESTAMPTZ	YES


Examples
LOGIN_SUCCESS
LOGIN_FAILED
LOGOUT
ACCOUNT_LOCKED
PASSWORD_CHANGED

16. TABLE 12 ΓÇö roles
Purpose
RBAC roles.
Columns
Column	Type	Required
id	UUID	YES
company_id	UUID	NO
organization_id	UUID	NO
code	VARCHAR(100)	YES
name	VARCHAR(150)	YES
description	TEXT	NO
scope_type	VARCHAR(30)	YES
system_role	BOOLEAN	YES
status	VARCHAR(30)	YES
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


Roles can be:
- system/global
- company-level
- organization-level
according to scope.
17. TABLE 13 ΓÇö permissions
Purpose
Fine-grained authorization permissions.
Examples:
PATIENT_VIEW
PATIENT_CREATE
PATIENT_UPDATE
PATIENT_DELETE
PATIENT_EXPORT
BILL_CREATE
BILL_REFUND
RADIOLOGY_REPORT_FINALIZE

Columns
Column	Type	Required
id	UUID	YES
code	VARCHAR(150)	YES
name	VARCHAR(200)	YES
module	VARCHAR(100)	YES
action	VARCHAR(100)	YES
description	TEXT	NO
status	VARCHAR(30)	YES
created_at	TIMESTAMPTZ	YES


Unique
code

18. TABLE 14 ΓÇö role_permissions
Purpose
Role Γåö Permission mapping.
Columns
Column	Type	Required
id	UUID	YES
role_id	UUID	YES
permission_id	UUID	YES
created_at	TIMESTAMPTZ	YES


Unique
UNIQUE(role_id, permission_id)

19. TABLE 15 ΓÇö user_roles
Purpose
User ko roles assign karta hai.
Columns
Column	Type	Required
id	UUID	YES
user_id	UUID	YES
role_id	UUID	YES
organization_id	UUID	YES
branch_id	UUID	NO
status	VARCHAR(30)	YES
assigned_at	TIMESTAMPTZ	YES
assigned_by	UUID	YES


Rules
Branch-level role mein branch_id required.
Organization-level role mein branch NULL ho sakta hai.
20. TABLE 16 ΓÇö user_branches
Purpose
User ko authorized branches assign karta hai.
Columns
Column	Type	Required
id	UUID	YES
user_id	UUID	YES
organization_id	UUID	YES
branch_id	UUID	YES
status	VARCHAR(30)	YES
assigned_at	TIMESTAMPTZ	YES
assigned_by	UUID	YES


Unique
UNIQUE(user_id, branch_id)

Role aur branch access alag concepts hain.
21. TABLE 17 ΓÇö user_departments
Purpose
User ko departments se map karta hai.
Columns
Column	Type	Required
id	UUID	YES
user_id	UUID	YES
department_id	UUID	YES
status	VARCHAR(30)	YES
assigned_at	TIMESTAMPTZ	YES


Unique
UNIQUE(user_id, department_id)

22. TABLE 18 ΓÇö departments
Purpose
Hospital departments.
Examples:
General Medicine
Cardiology
Radiology
Laboratory
Emergency

Columns
Column	Type	Required
id	UUID	YES
organization_id	UUID	YES
branch_id	UUID	YES
name	VARCHAR(150)	YES
code	VARCHAR(50)	YES
description	TEXT	NO
status	VARCHAR(30)	YES
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


Unique
UNIQUE(branch_id, code)

23. TABLE 19 ΓÇö hospital_settings
Purpose
Organization-level configuration.
Columns
Column	Type
id	UUID
organization_id	UUID
hospital_name	VARCHAR(250)
legal_name	VARCHAR(300)
logo_url	VARCHAR(500)
default_language	VARCHAR(20)
timezone	VARCHAR(100)
currency_code	CHAR(3)
date_format	VARCHAR(30)
time_format	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Unique
organization_id

One settings record per organization.
24. TABLE 20 ΓÇö branch_settings
Purpose
Branch-specific settings.
Columns
Column	Type
id	UUID
branch_id	UUID
display_name	VARCHAR(250)
logo_url	VARCHAR(500)
timezone	VARCHAR(100)
receipt_prefix	VARCHAR(30)
invoice_prefix	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Unique
branch_id

25. TABLE 21 ΓÇö holidays
Purpose
Hospital/branch holidays.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
holiday_date	DATE
name	VARCHAR(150)
description	TEXT
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Branch-specific holiday can have branch_id.
26. TABLE 22 ΓÇö patients
Purpose
Organization-level patient master.
Columns
Column	Type	Required
id	UUID	YES
organization_id	UUID	YES
uhid	VARCHAR(100)	YES
first_name	VARCHAR(100)	YES
middle_name	VARCHAR(100)	NO
last_name	VARCHAR(100)	YES
date_of_birth	DATE	NO
gender_id	UUID	NO
blood_group_id	UUID	NO
marital_status	VARCHAR(50)	NO
occupation	VARCHAR(150)	NO
status	VARCHAR(30)	YES
deceased_at	TIMESTAMPTZ	NO
created_at	TIMESTAMPTZ	YES
updated_at	TIMESTAMPTZ	YES


FK
gender_id ΓåÆ gender_masters.id
blood_group_id ΓåÆ blood_group_masters.id

Unique
UNIQUE(organization_id, uhid)

Important
Patient is organization-level, not branch-level.
27. TABLE 23 ΓÇö gender_masters
Purpose
Gender reference/master data.
Columns
Column	Type
id	UUID
code	VARCHAR(30)
name	VARCHAR(100)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


code should be unique.
28. TABLE 24 ΓÇö blood_group_masters
Purpose
Blood group master.
Examples:
A+
A-
B+
B-
AB+
AB-
O+
O-

Columns
Column	Type
id	UUID
code	VARCHAR(20)
name	VARCHAR(50)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


29. TABLE 25 ΓÇö patient_contacts
Purpose
Patient contact information.
Columns
Column	Type
id	UUID
patient_id	UUID
contact_type	VARCHAR(50)
contact_value	VARCHAR(255)
is_primary	BOOLEAN
verified	BOOLEAN
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Examples:
MOBILE
EMAIL
EMERGENCY_CONTACT

30. TABLE 26 ΓÇö patient_identifiers
Purpose
Additional patient identifiers.
Examples:
- Aadhaar-like external identifier
- insurance identifier
- hospital-specific identifier
- government ID
Columns
Column	Type
id	UUID
patient_id	UUID
identifier_type	VARCHAR(100)
identifier_value	VARCHAR(255)
issuing_authority	VARCHAR(200)
is_primary	BOOLEAN
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Sensitive identifiers should be protected according to security policy.
31. TABLE 27 ΓÇö doctor_profiles
Purpose
Doctor's professional profile.
Columns
Column	Type
id	UUID
user_id	UUID
medical_registration_number	VARCHAR(100)
specialization	VARCHAR(200)
qualification	VARCHAR(300)
experience_years	NUMERIC(5,2)
consultation_duration_minutes	INTEGER
bio	TEXT
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Unique
Usually:
user_id

one doctor profile per doctor user.
32. TABLE 28 ΓÇö doctor_fees
Purpose
Doctor consultation fees by branch/appointment type.
Columns
Column	Type
id	UUID
doctor_id	UUID
branch_id	UUID
appointment_type_id	UUID
fee	NUMERIC(19,4)
currency_code	CHAR(3)
effective_from	TIMESTAMPTZ
effective_to	TIMESTAMPTZ
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Historical fee versions must remain available.
33. TABLE 29 ΓÇö doctor_schedules
Purpose
Doctor recurring schedule.
Columns
Column	Type
id	UUID
doctor_id	UUID
branch_id	UUID
department_id	UUID
day_of_week	SMALLINT
start_time	TIME
end_time	TIME
slot_duration_minutes	INTEGER
effective_from	DATE
effective_to	DATE
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


34. TABLE 30 ΓÇö doctor_leaves
Purpose
Doctor leave periods.
Columns
Column	Type
id	UUID
doctor_id	UUID
branch_id	UUID
start_at	TIMESTAMPTZ
end_at	TIMESTAMPTZ
reason	VARCHAR(500)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Appointment availability must consider leave.
35. TABLE 31 ΓÇö doctor_blocked_slots
Purpose
Specific doctor slots block karna.
Columns
Column	Type
id	UUID
doctor_id	UUID
branch_id	UUID
start_at	TIMESTAMPTZ
end_at	TIMESTAMPTZ
reason	VARCHAR(500)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


36. TABLE 32 ΓÇö appointment_types
Purpose
Appointment categories.
Examples:
NEW
FOLLOW_UP
EMERGENCY
ONLINE

Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
name	VARCHAR(100)
code	VARCHAR(50)
duration_minutes	INTEGER
default_fee	NUMERIC(19,4)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


37. TABLE 33 ΓÇö appointments
Purpose
Scheduled patient appointment.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
patient_id	UUID
doctor_id	UUID
department_id	UUID
appointment_type_id	UUID
appointment_number	VARCHAR(100)
scheduled_start_at	TIMESTAMPTZ
scheduled_end_at	TIMESTAMPTZ
status	VARCHAR(40)
reason	TEXT
notes	TEXT
booked_by	UUID
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Critical
Appointment booking must be concurrency-safe.
38. TABLE 34 ΓÇö opd_visits
Purpose
Actual OPD encounter.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
patient_id	UUID
doctor_id	UUID
department_id	UUID
appointment_id	UUID
visit_type_id	UUID
visit_number	VARCHAR(100)
status	VARCHAR(40)
check_in_at	TIMESTAMPTZ
consultation_started_at	TIMESTAMPTZ
completed_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


appointment_id may be NULL for walk-in.
39. TABLE 35 ΓÇö visit_types
Purpose
OPD visit categories.
Examples:
NEW
FOLLOW_UP
EMERGENCY
WALK_IN

Columns
Column	Type
id	UUID
organization_id	UUID
name	VARCHAR(100)
code	VARCHAR(50)
description	TEXT
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


40. TABLE 36 ΓÇö numbering_sequences
Purpose
Concurrency-safe hospital numbering.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
sequence_type	VARCHAR(100)
prefix	VARCHAR(50)
current_value	BIGINT
reset_policy	VARCHAR(50)
last_reset_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Critical rule
Never use:
MAX(number)+1

Use transactional locking/atomic sequence allocation.
41. TABLE 37 ΓÇö consultations
Purpose
OPD consultation record.
Columns
Column	Type
id	UUID
opd_visit_id	UUID
doctor_id	UUID
chief_complaint	TEXT
history_of_present_illness	TEXT
examination_notes	TEXT
assessment	TEXT
plan	TEXT
status	VARCHAR(30)
completed_at	TIMESTAMPTZ
amended_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


One consultation is normally associated with one OPD visit.
42. TABLE 38 ΓÇö clinical_notes
Purpose
Versionable clinical notes.
Columns
Column	Type
id	UUID
patient_id	UUID
opd_visit_id	UUID
author_user_id	UUID
note_type	VARCHAR(100)
content	TEXT
version_number	INTEGER
status	VARCHAR(30)
finalized_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Finalized notes must not be silently overwritten.
43. TABLE 39 ΓÇö diagnosis_masters
Purpose
Standard diagnosis catalogue.
Columns
Column	Type
id	UUID
code	VARCHAR(100)
name	VARCHAR(250)
description	TEXT
coding_system	VARCHAR(100)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


44. TABLE 40 ΓÇö diagnoses
Purpose
Actual patient encounter diagnosis.
Columns
Column	Type
id	UUID
patient_id	UUID
opd_visit_id	UUID
diagnosis_master_id	UUID
code_snapshot	VARCHAR(100)
name_snapshot	VARCHAR(250)
diagnosis_type	VARCHAR(50)
status	VARCHAR(30)
diagnosed_by	UUID
diagnosed_at	TIMESTAMPTZ
resolved_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Important
Master diagnosis later change ho sakta hai, but historical diagnosis snapshot preserve rahega.
45. TABLE 41 ΓÇö prescriptions
Purpose
Prescription header.
Columns
Column	Type
id	UUID
patient_id	UUID
opd_visit_id	UUID
doctor_id	UUID
prescription_number	VARCHAR(100)
status	VARCHAR(30)
notes	TEXT
prescribed_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


46. TABLE 42 ΓÇö prescription_items
Purpose
Prescription medicines/instructions.
Columns
Column	Type
id	UUID
prescription_id	UUID
medicine_name	VARCHAR(250)
dosage	VARCHAR(100)
frequency	VARCHAR(100)
route	VARCHAR(100)
duration_value	INTEGER
duration_unit	VARCHAR(30)
quantity	NUMERIC(12,3)
instructions	TEXT
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


47. TABLE 43 ΓÇö patient_vitals
Purpose
Patient vital observations.
Columns
Column	Type
id	UUID
patient_id	UUID
opd_visit_id	UUID
admission_id	UUID
recorded_by	UUID
recorded_at	TIMESTAMPTZ
temperature	NUMERIC(6,2)
pulse_rate	INTEGER
respiratory_rate	INTEGER
systolic_bp	INTEGER
diastolic_bp	INTEGER
spo2	NUMERIC(5,2)
weight	NUMERIC(8,3)
height	NUMERIC(8,3)
notes	TEXT
created_at	TIMESTAMPTZ


48. TABLE 44 ΓÇö patient_consents
Purpose
Patient consent records.
Columns
Column	Type
id	UUID
patient_id	UUID
consent_type	VARCHAR(100)
consent_version	VARCHAR(50)
status	VARCHAR(30)
consented_at	TIMESTAMPTZ
revoked_at	TIMESTAMPTZ
captured_by	UUID
evidence_document_id	UUID
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Consent evidence should be retained according to policy.
49. TABLE 45 ΓÇö admission_types
Purpose
IPD admission categories.
Examples:
ELECTIVE
EMERGENCY
TRANSFER

Columns
Column	Type
id	UUID
organization_id	UUID
name	VARCHAR(100)
code	VARCHAR(50)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


50. TABLE 46 ΓÇö admissions
Purpose
Patient inpatient admission.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
patient_id	UUID
admission_type_id	UUID
admission_number	VARCHAR(100)
admitting_doctor_id	UUID
admitted_at	TIMESTAMPTZ
discharge_at	TIMESTAMPTZ
status	VARCHAR(30)
reason	TEXT
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


51. TABLE 47 ΓÇö wards
Purpose
Hospital ward.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
name	VARCHAR(150)
code	VARCHAR(50)
ward_type	VARCHAR(100)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


52. TABLE 48 ΓÇö rooms
Purpose
Ward ke rooms.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
ward_id	UUID
room_number	VARCHAR(50)
room_type	VARCHAR(100)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


53. TABLE 49 ΓÇö beds
Purpose
Actual hospital beds.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
ward_id	UUID
room_id	UUID
bed_number	VARCHAR(50)
bed_type	VARCHAR(100)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Unique
Bed number unique within appropriate branch/room scope.
54. TABLE 50 ΓÇö bed_assignments
Purpose
Admission Γåö Bed assignment history.
Columns
Column	Type
id	UUID
admission_id	UUID
bed_id	UUID
assigned_at	TIMESTAMPTZ
released_at	TIMESTAMPTZ
status	VARCHAR(30)
assigned_by	UUID
release_reason	VARCHAR(500)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Critical constraints
At most one active assignment per:
- admission
- bed
55. TABLE 51 ΓÇö admission_doctors
Purpose
Admission ke treating doctors.
Columns
Column	Type
id	UUID
admission_id	UUID
doctor_id	UUID
role_type	VARCHAR(100)
is_primary	BOOLEAN
assigned_at	TIMESTAMPTZ
removed_at	TIMESTAMPTZ
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


56. TABLE 52 ΓÇö discharges
Purpose
Discharge record.
Columns
Column	Type
id	UUID
admission_id	UUID
discharge_number	VARCHAR(100)
discharge_type	VARCHAR(100)
diagnosis_summary	TEXT
treatment_summary	TEXT
discharge_condition	TEXT
instructions	TEXT
follow_up_instructions	TEXT
status	VARCHAR(30)
finalized_by	UUID
finalized_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Finalization must release bed.
57. TABLE 53 ΓÇö sample_types
Purpose
Laboratory sample types.
Examples:
BLOOD
URINE
SERUM
PLASMA

Columns
Column	Type
id	UUID
organization_id	UUID
name	VARCHAR(100)
code	VARCHAR(50)
container_type	VARCHAR(100)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


58. TABLE 54 ΓÇö lab_test_masters
Purpose
Laboratory test catalogue.
Columns
Column	Type
id	UUID
organization_id	UUID
name	VARCHAR(200)
code	VARCHAR(100)
description	TEXT
sample_type_id	UUID
price	NUMERIC(19,4)
turnaround_minutes	INTEGER
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Historical lab order must preserve relevant test information.
59. TABLE 55 ΓÇö lab_orders
Purpose
Lab order header.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
patient_id	UUID
opd_visit_id	UUID
admission_id	UUID
ordered_by	UUID
order_number	VARCHAR(100)
status	VARCHAR(30)
ordered_at	TIMESTAMPTZ
priority	VARCHAR(50)
clinical_notes	TEXT
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


60. TABLE 56 ΓÇö lab_order_items
Purpose
Individual ordered laboratory tests.
Columns
Column	Type
id	UUID
lab_order_id	UUID
lab_test_master_id	UUID
test_code_snapshot	VARCHAR(100)
test_name_snapshot	VARCHAR(200)
price_snapshot	NUMERIC(19,4)
status	VARCHAR(40)
priority	VARCHAR(50)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


61. TABLE 57 ΓÇö lab_samples
Purpose
Physical sample lifecycle.
Columns
Column	Type
id	UUID
lab_order_id	UUID
sample_type_id	UUID
barcode	VARCHAR(150)
collected_by	UUID
collected_at	TIMESTAMPTZ
received_at	TIMESTAMPTZ
rejected_at	TIMESTAMPTZ
rejection_reason	VARCHAR(500)
status	VARCHAR(40)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Rule
Rejected sample remains in history.
Recollection creates a new sample.
62. TABLE 58 ΓÇö lab_results
Purpose
Lab result header.
Columns
Column	Type
id	UUID
lab_order_item_id	UUID
entered_by	UUID
verified_by	UUID
finalized_by	UUID
status	VARCHAR(40)
result_summary	TEXT
entered_at	TIMESTAMPTZ
verified_at	TIMESTAMPTZ
finalized_at	TIMESTAMPTZ
amended_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


63. TABLE 59 ΓÇö lab_result_values
Purpose
Individual result parameters.
Example:
Hemoglobin = 13.5 g/dL

Columns
Column	Type
id	UUID
lab_result_id	UUID
parameter_name	VARCHAR(200)
value_text	TEXT
numeric_value	NUMERIC(19,6)
unit	VARCHAR(50)
reference_range	VARCHAR(200)
abnormal_flag	VARCHAR(30)
sequence_number	INTEGER
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


64. TABLE 60 ΓÇö lab_reports
Purpose
Final laboratory report.
Columns
Column	Type
id	UUID
lab_order_id	UUID
report_number	VARCHAR(100)
status	VARCHAR(40)
generated_at	TIMESTAMPTZ
finalized_at	TIMESTAMPTZ
amended_at	TIMESTAMPTZ
document_id	UUID
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


65. TABLE 61 ΓÇö modality_types
Purpose
Radiology modality master.
Examples:
XRAY
CT
MRI
ULTRASOUND
MAMMOGRAPHY

Columns
Column	Type
id	UUID
code	VARCHAR(50)
name	VARCHAR(100)
description	TEXT
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


66. TABLE 62 ΓÇö radiology_modalities
Purpose
Actual physical imaging equipment.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
modality_type_id	UUID
name	VARCHAR(150)
code	VARCHAR(100)
ae_title	VARCHAR(100)
location	VARCHAR(255)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


67. TABLE 63 ΓÇö radiology_procedure_categories
Purpose
Radiology procedure categories.
Examples:
X-RAY
CT
MRI
USG

Columns
Column	Type
id	UUID
organization_id	UUID
name	VARCHAR(150)
code	VARCHAR(50)
description	TEXT
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


68. TABLE 64 ΓÇö radiology_procedures
Purpose
Radiology procedure master.
Columns
Column	Type
id	UUID
organization_id	UUID
category_id	UUID
name	VARCHAR(200)
code	VARCHAR(100)
price	NUMERIC(19,4)
duration_minutes	INTEGER
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


69. TABLE 65 ΓÇö radiology_orders
Purpose
Radiology order.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
patient_id	UUID
opd_visit_id	UUID
admission_id	UUID
procedure_id	UUID
ordered_by	UUID
accession_number	VARCHAR(100)
status	VARCHAR(40)
priority	VARCHAR(50)
clinical_indication	TEXT
ordered_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Important
accession_number is not DICOM Study Instance UID.
70. TABLE 66 ΓÇö radiology_studies
Purpose
Radiology study lifecycle.
Columns
Column	Type
id	UUID
radiology_order_id	UUID
modality_id	UUID
performed_at	TIMESTAMPTZ
status	VARCHAR(40)
technician_user_id	UUID
completed_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


71. TABLE 67 ΓÇö radiology_reports
Purpose
Radiologist report.
Columns
Column	Type
id	UUID
radiology_study_id	UUID
radiologist_id	UUID
report_number	VARCHAR(100)
findings	TEXT
impression	TEXT
status	VARCHAR(40)
preliminary_at	TIMESTAMPTZ
finalized_at	TIMESTAMPTZ
amended_at	TIMESTAMPTZ
document_id	UUID
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


72. TABLE 68 ΓÇö dicom_studies
Purpose
PACS/DICOM study metadata.
Columns
Column	Type
id	UUID
radiology_study_id	UUID
study_instance_uid	VARCHAR(200)
accession_number	VARCHAR(100)
patient_id	UUID
pacs_system	VARCHAR(100)
pacs_study_id	VARCHAR(255)
study_date	DATE
study_description	VARCHAR(500)
status	VARCHAR(40)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Unique
Study Instance UID must be unique within the relevant PACS/integration context.
73. TABLE 69 ΓÇö dicom_series
Purpose
DICOM series metadata.
Columns
Column	Type
id	UUID
dicom_study_id	UUID
series_instance_uid	VARCHAR(200)
series_number	VARCHAR(50)
modality	VARCHAR(50)
series_description	VARCHAR(500)
pacs_series_id	VARCHAR(255)
status	VARCHAR(40)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


74. TABLE 70 ΓÇö dicom_instances
Purpose
DICOM SOP instance metadata.
Columns
Column	Type
id	UUID
dicom_series_id	UUID
sop_instance_uid	VARCHAR(200)
instance_number	VARCHAR(50)
pacs_instance_id	VARCHAR(255)
storage_reference	VARCHAR(1000)
status	VARCHAR(40)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Critical
Actual image binary is not stored in this table.
75. TABLE 71 ΓÇö patient_charges
Purpose
Patient services/charges.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
patient_id	UUID
service_id	UUID
opd_visit_id	UUID
admission_id	UUID
quantity	NUMERIC(12,3)
unit_price	NUMERIC(19,4)
gross_amount	NUMERIC(19,4)
charge_date	TIMESTAMPTZ
status	VARCHAR(30)
created_by	UUID
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


76. TABLE 72 ΓÇö patient_bills
Purpose
Patient invoice/bill header.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
patient_id	UUID
bill_number	VARCHAR(100)
status	VARCHAR(40)
gross_amount	NUMERIC(19,4)
discount_amount	NUMERIC(19,4)
taxable_amount	NUMERIC(19,4)
tax_amount	NUMERIC(19,4)
round_off	NUMERIC(19,4)
grand_total	NUMERIC(19,4)
paid_amount	NUMERIC(19,4)
outstanding_amount	NUMERIC(19,4)
issued_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


77. TABLE 73 ΓÇö patient_bill_items
Purpose
Bill line items.
Columns
Column	Type
id	UUID
patient_bill_id	UUID
patient_charge_id	UUID
service_name_snapshot	VARCHAR(250)
quantity	NUMERIC(12,3)
unit_price	NUMERIC(19,4)
gross_amount	NUMERIC(19,4)
discount_amount	NUMERIC(19,4)
taxable_amount	NUMERIC(19,4)
tax_amount	NUMERIC(19,4)
total_amount	NUMERIC(19,4)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


78. TABLE 74 ΓÇö patient_discounts
Purpose
Patient bill discount records.
Columns
Column	Type
id	UUID
patient_bill_id	UUID
discount_type	VARCHAR(50)
description	VARCHAR(500)
percentage	NUMERIC(8,4)
amount	NUMERIC(19,4)
approved_by	UUID
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


High-risk discounts may require approval.
79. TABLE 75 ΓÇö patient_tax_records
Purpose
Patient bill tax details.
Columns
Column	Type
id	UUID
patient_bill_id	UUID
patient_bill_item_id	UUID
tax_name	VARCHAR(100)
tax_code	VARCHAR(50)
rate	NUMERIC(8,4)
taxable_amount	NUMERIC(19,4)
tax_amount	NUMERIC(19,4)
created_at	TIMESTAMPTZ


Historical tax snapshot must be preserved.
80. TABLE 76 ΓÇö patient_adjustments
Purpose
Patient financial adjustments.
Examples:
- write-off
- correction
- credit
- debit
- rounding adjustment
Columns
Column	Type
id	UUID
patient_bill_id	UUID
adjustment_type	VARCHAR(50)
amount	NUMERIC(19,4)
reason	VARCHAR(500)
approved_by	UUID
created_by	UUID
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


81. TABLE 77 ΓÇö payment_methods
Purpose
Patient payment methods master.
Examples:
CASH
CARD
UPI
BANK_TRANSFER
ONLINE

Columns
Column	Type
id	UUID
organization_id	UUID
name	VARCHAR(100)
code	VARCHAR(50)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


82. TABLE 78 ΓÇö patient_payments
Purpose
Business-level patient payment.
Columns
Column	Type
id	UUID
patient_bill_id	UUID
patient_id	UUID
payment_method_id	UUID
amount	NUMERIC(19,4)
currency_code	CHAR(3)
status	VARCHAR(40)
paid_at	TIMESTAMPTZ
reference_number	VARCHAR(255)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


83. TABLE 79 ΓÇö patient_payment_transactions
Purpose
Technical payment attempt.
Columns
Column	Type
id	UUID
patient_payment_id	UUID
gateway_name	VARCHAR(100)
transaction_reference	VARCHAR(255)
gateway_request_id	VARCHAR(255)
gateway_response_code	VARCHAR(100)
amount	NUMERIC(19,4)
status	VARCHAR(40)
initiated_at	TIMESTAMPTZ
completed_at	TIMESTAMPTZ
failure_reason	TEXT
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Retry = new transaction.
84. TABLE 80 ΓÇö refund_methods
Purpose
Refund methods.
Examples:
ORIGINAL_PAYMENT_METHOD
BANK_TRANSFER
CASH

Columns
Column	Type
id	UUID
organization_id	UUID
name	VARCHAR(100)
code	VARCHAR(50)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


85. TABLE 81 ΓÇö patient_refunds
Purpose
Patient payment refund.
Columns
Column	Type
id	UUID
patient_payment_id	UUID
refund_method_id	UUID
amount	NUMERIC(19,4)
reason	VARCHAR(500)
status	VARCHAR(40)
requested_by	UUID
approved_by	UUID
processed_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Refund cannot exceed refundable amount.
86. TABLE 82 ΓÇö patient_receipts
Purpose
Patient payment receipt.
Columns
Column	Type
id	UUID
patient_payment_id	UUID
receipt_number	VARCHAR(100)
document_id	UUID
issued_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ


87. TABLE 83 ΓÇö saas_invoices
Purpose
SaaS Company ΓåÆ Hospital invoice.
Columns
Column	Type
id	UUID
company_id	UUID
organization_id	UUID
branch_id	UUID
subscription_id	UUID
invoice_number	VARCHAR(100)
status	VARCHAR(40)
subtotal	NUMERIC(19,4)
discount_amount	NUMERIC(19,4)
taxable_amount	NUMERIC(19,4)
tax_amount	NUMERIC(19,4)
round_off	NUMERIC(19,4)
grand_total	NUMERIC(19,4)
paid_amount	NUMERIC(19,4)
outstanding_amount	NUMERIC(19,4)
issued_at	TIMESTAMPTZ
due_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


88. TABLE 84 ΓÇö saas_invoice_items
Purpose
SaaS invoice line items.
Columns
Column	Type
id	UUID
saas_invoice_id	UUID
plan_id	UUID
description	VARCHAR(500)
quantity	NUMERIC(12,3)
unit_price	NUMERIC(19,4)
price_snapshot	NUMERIC(19,4)
amount	NUMERIC(19,4)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


89. TABLE 85 ΓÇö saas_discounts
Purpose
SaaS invoice discounts.
Columns
Column	Type
id	UUID
saas_invoice_id	UUID
discount_type	VARCHAR(50)
description	VARCHAR(500)
percentage	NUMERIC(8,4)
amount	NUMERIC(19,4)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


90. TABLE 86 ΓÇö saas_coupons
Purpose
SaaS promotional coupon rules.
Columns
Column	Type
id	UUID
company_id	UUID
code	VARCHAR(100)
name	VARCHAR(150)
discount_type	VARCHAR(50)
discount_value	NUMERIC(19,4)
max_discount_amount	NUMERIC(19,4)
max_total_usages	INTEGER
max_usages_per_organization	INTEGER
valid_from	TIMESTAMPTZ
valid_to	TIMESTAMPTZ
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


91. TABLE 87 ΓÇö saas_coupon_usages
Purpose
Coupon usage history.
Columns
Column	Type
id	UUID
coupon_id	UUID
organization_id	UUID
branch_id	UUID
saas_invoice_id	UUID
discount_amount	NUMERIC(19,4)
used_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ


Limits must be concurrency-safe.
92. TABLE 88 ΓÇö saas_tax_records
Purpose
SaaS invoice taxes.
Columns
Column	Type
id	UUID
saas_invoice_id	UUID
saas_invoice_item_id	UUID
tax_name	VARCHAR(100)
tax_code	VARCHAR(50)
rate	NUMERIC(8,4)
taxable_amount	NUMERIC(19,4)
tax_amount	NUMERIC(19,4)
created_at	TIMESTAMPTZ


This is completely separate from patient tax.
93. TABLE 89 ΓÇö saas_payments
Purpose
Business-level SaaS payment.
Columns
Column	Type
id	UUID
saas_invoice_id	UUID
organization_id	UUID
amount	NUMERIC(19,4)
currency_code	CHAR(3)
status	VARCHAR(40)
paid_at	TIMESTAMPTZ
reference_number	VARCHAR(255)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


94. TABLE 90 ΓÇö saas_payment_transactions
Purpose
Technical SaaS payment attempt.
Columns
Column	Type
id	UUID
saas_payment_id	UUID
gateway_name	VARCHAR(100)
transaction_reference	VARCHAR(255)
gateway_request_id	VARCHAR(255)
gateway_response_code	VARCHAR(100)
amount	NUMERIC(19,4)
status	VARCHAR(40)
initiated_at	TIMESTAMPTZ
completed_at	TIMESTAMPTZ
failure_reason	TEXT
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


95. TABLE 91 ΓÇö saas_refunds
Purpose
SaaS payment refunds.
Columns
Column	Type
id	UUID
saas_payment_id	UUID
amount	NUMERIC(19,4)
reason	VARCHAR(500)
status	VARCHAR(40)
requested_by	UUID
approved_by	UUID
processed_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


96. TABLE 92 ΓÇö saas_receipts
Purpose
SaaS payment receipt.
Columns
Column	Type
id	UUID
saas_payment_id	UUID
receipt_number	VARCHAR(100)
document_id	UUID
issued_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ


97. TABLE 93 ΓÇö notification_templates
Purpose
Reusable notification templates.
Columns
Column	Type
id	UUID
organization_id	UUID
code	VARCHAR(100)
channel	VARCHAR(30)
subject_template	VARCHAR(500)
body_template	TEXT
language_code	VARCHAR(20)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Channels:
EMAIL
SMS
PUSH

98. TABLE 94 ΓÇö notifications
Purpose
Business notification record.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
user_id	UUID
patient_id	UUID
template_id	UUID
event_type	VARCHAR(100)
channel	VARCHAR(30)
title	VARCHAR(500)
body	TEXT
status	VARCHAR(40)
scheduled_at	TIMESTAMPTZ
sent_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


99. TABLE 95 ΓÇö notification_logs
Purpose
Provider delivery attempts/logs.
Columns
Column	Type
id	UUID
notification_id	UUID
provider_name	VARCHAR(100)
provider_message_id	VARCHAR(255)
attempt_number	INTEGER
status	VARCHAR(40)
response_code	VARCHAR(100)
response_message	TEXT
attempted_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ


100. TABLE 96 ΓÇö patient_portal_accounts
Purpose
Patient portal identity.
Columns
Column	Type
id	UUID
patient_id	UUID
organization_id	UUID
email	VARCHAR(255)
phone	VARCHAR(30)
status	VARCHAR(30)
verified_at	TIMESTAMPTZ
last_login_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


One patient may have one active portal identity according to product policy.
101. TABLE 97 ΓÇö patient_portal_credentials
Purpose
Patient portal authentication credentials.
Columns
Column	Type
id	UUID
portal_account_id	UUID
password_hash	VARCHAR(500)
failed_attempts	INTEGER
locked_until	TIMESTAMPTZ
password_changed_at	TIMESTAMPTZ
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Again:
Never store plain passwords.
102. TABLE 98 ΓÇö patient_portal_sessions
Purpose
Patient portal session/refresh lifecycle.
Columns
Column	Type
id	UUID
portal_account_id	UUID
token_hash	VARCHAR(500)
expires_at	TIMESTAMPTZ
revoked_at	TIMESTAMPTZ
ip_address	VARCHAR(100)
user_agent	TEXT
created_at	TIMESTAMPTZ
last_used_at	TIMESTAMPTZ


103. TABLE 99 ΓÇö document_types
Purpose
Document classification.
Examples:
LAB_REPORT
RADIOLOGY_REPORT
DISCHARGE_SUMMARY
INVOICE
RECEIPT
PRESCRIPTION

Columns
Column	Type
id	UUID
organization_id	UUID
code	VARCHAR(100)
name	VARCHAR(200)
description	TEXT
allowed_extensions	JSONB
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


104. TABLE 100 ΓÇö documents
Purpose
Generic document metadata.
Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
patient_id	UUID
document_type_id	UUID
entity_type	VARCHAR(100)
entity_id	UUID
title	VARCHAR(300)
file_name	VARCHAR(500)
mime_type	VARCHAR(150)
file_size	BIGINT
storage_provider	VARCHAR(100)
storage_key	VARCHAR(1000)
status	VARCHAR(30)
visibility	VARCHAR(50)
created_by	UUID
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


Important
Actual file binary is stored outside PostgreSQL.
105. TABLE 101 ΓÇö document_versions
Purpose
Document version history.
Columns
Column	Type
id	UUID
document_id	UUID
version_number	INTEGER
file_name	VARCHAR(500)
mime_type	VARCHAR(150)
file_size	BIGINT
storage_key	VARCHAR(1000)
checksum	VARCHAR(255)
created_by	UUID
created_at	TIMESTAMPTZ


Unique
UNIQUE(document_id, version_number)

106. TABLE 102 ΓÇö audit_logs
Purpose
System-wide business/security audit.
Columns
Column	Type
id	UUID
company_id	UUID
organization_id	UUID
branch_id	UUID
user_id	UUID
patient_id	UUID
action	VARCHAR(100)
module	VARCHAR(100)
entity_type	VARCHAR(100)
entity_id	UUID
old_values	JSONB
new_values	JSONB
ip_address	VARCHAR(100)
user_agent	TEXT
request_id	VARCHAR(100)
created_at	TIMESTAMPTZ


Important
Audit records should be append-only.
107. TABLE 103 ΓÇö service_masters
Purpose
Hospital patient-billable services.
Examples:
Doctor Consultation
OPD Registration
Room Charge
Bed Charge
Lab Service
Radiology Service
Procedure

Columns
Column	Type
id	UUID
organization_id	UUID
branch_id	UUID
department_id	UUID
code	VARCHAR(100)
name	VARCHAR(250)
description	TEXT
service_type	VARCHAR(100)
default_price	NUMERIC(19,4)
tax_applicable	BOOLEAN
tax_code	VARCHAR(50)
status	VARCHAR(30)
created_at	TIMESTAMPTZ
updated_at	TIMESTAMPTZ


108. MAJOR RELATIONSHIP MAP
Tenant
companies
    Γöé
    ΓööΓöÇΓöÇ organizations
            Γöé
            ΓööΓöÇΓöÇ branches

Subscription
plans
 Γöé
 Γö£ΓöÇΓöÇ plan_features ΓöÇΓöÇ features
 Γöé
 ΓööΓöÇΓöÇ subscriptions
          Γöé
          ΓööΓöÇΓöÇ branches

Users
users
 Γöé
 Γö£ΓöÇΓöÇ user_credentials
 Γö£ΓöÇΓöÇ refresh_tokens
 Γö£ΓöÇΓöÇ user_roles ΓöÇΓöÇ roles ΓöÇΓöÇ role_permissions ΓöÇΓöÇ permissions
 Γö£ΓöÇΓöÇ user_branches
 ΓööΓöÇΓöÇ user_departments ΓöÇΓöÇ departments

Patient
patients
 Γöé
 Γö£ΓöÇΓöÇ patient_contacts
 Γö£ΓöÇΓöÇ patient_identifiers
 Γö£ΓöÇΓöÇ patient_vitals
 Γö£ΓöÇΓöÇ patient_consents
 Γö£ΓöÇΓöÇ appointments
 Γö£ΓöÇΓöÇ opd_visits
 Γö£ΓöÇΓöÇ admissions
 Γö£ΓöÇΓöÇ lab_orders
 Γö£ΓöÇΓöÇ radiology_orders
 Γö£ΓöÇΓöÇ patient_charges
 Γö£ΓöÇΓöÇ patient_bills
 ΓööΓöÇΓöÇ patient_portal_accounts

109. CLINICAL RELATIONSHIP
opd_visits
    Γöé
    Γö£ΓöÇΓöÇ consultations
    Γö£ΓöÇΓöÇ clinical_notes
    Γö£ΓöÇΓöÇ diagnoses
    Γö£ΓöÇΓöÇ prescriptions
    Γöé      ΓööΓöÇΓöÇ prescription_items
    Γö£ΓöÇΓöÇ lab_orders
    ΓööΓöÇΓöÇ radiology_orders

110. IPD RELATIONSHIP
admissions
    Γöé
    Γö£ΓöÇΓöÇ bed_assignments
    Γöé       ΓööΓöÇΓöÇ beds
    Γöé             ΓööΓöÇΓöÇ rooms
    Γöé                   ΓööΓöÇΓöÇ wards
    Γöé
    Γö£ΓöÇΓöÇ admission_doctors
    ΓööΓöÇΓöÇ discharges

111. LAB RELATIONSHIP
lab_orders
    Γöé
    Γö£ΓöÇΓöÇ lab_order_items
    Γöé       ΓööΓöÇΓöÇ lab_results
    Γöé              ΓööΓöÇΓöÇ lab_result_values
    Γöé
    Γö£ΓöÇΓöÇ lab_samples
    ΓööΓöÇΓöÇ lab_reports

112. RADIOLOGY/DICOM RELATIONSHIP
radiology_orders
       Γöé
       Γåô
radiology_studies
       Γöé
       Γö£ΓöÇΓöÇ radiology_reports
       Γöé
       ΓööΓöÇΓöÇ dicom_studies
               Γöé
               ΓööΓöÇΓöÇ dicom_series
                       Γöé
                       ΓööΓöÇΓöÇ dicom_instances

113. PATIENT BILLING RELATIONSHIP
patient_charges
       Γåô
patient_bill_items
       Γåô
patient_bills
       Γöé
       Γö£ΓöÇΓöÇ patient_discounts
       Γö£ΓöÇΓöÇ patient_tax_records
       Γö£ΓöÇΓöÇ patient_adjustments
       ΓööΓöÇΓöÇ patient_payments
                Γöé
                Γö£ΓöÇΓöÇ patient_payment_transactions
                ΓööΓöÇΓöÇ patient_refunds
                         Γöé
                         ΓööΓöÇΓöÇ patient_receipts

114. SAAS BILLING RELATIONSHIP
subscriptions
       Γåô
saas_invoices
       Γöé
       Γö£ΓöÇΓöÇ saas_invoice_items
       Γö£ΓöÇΓöÇ saas_discounts
       Γö£ΓöÇΓöÇ saas_tax_records
       ΓööΓöÇΓöÇ saas_payments
                Γöé
                Γö£ΓöÇΓöÇ saas_payment_transactions
                Γö£ΓöÇΓöÇ saas_refunds
                ΓööΓöÇΓöÇ saas_receipts

saas_coupons
       Γåô
saas_coupon_usages

115. DOCUMENT RELATIONSHIP
document_types
      Γåô
documents
      Γåô
document_versions

Documents may be linked to:
- patient
- lab report
- radiology report
- discharge
- bill
- receipt
- prescription
- other authorized business entities
116. INDEXING PRINCIPLES
Indexes must be created for:
Foreign keys
Frequently queried foreign keys should be indexed.
Tenant queries
Common patterns:
organization_id
branch_id

Search
Appropriate indexes for:
- UHID
- patient name
- email
- phone
- appointment date
- doctor
- accession number
- invoice number
- receipt number
- report number
Status
Status indexes where queries frequently filter by active/pending states.
Dates
Operational queries frequently use:
- appointment date
- admission date
- report date
- billing date
- payment date
117. UNIQUE CONSTRAINT PRINCIPLES
Examples:
organization + branch code
organization + UHID
branch + department code
user + branch
role + permission
plan + feature
document + version number

Uniqueness should be enforced at the database level where business uniqueness is required.
118. FOREIGN KEY RULES
Foreign keys must preserve tenant consistency.
Example:
A branch referenced by a patient billing record must belong to the same organization as the record.
Application validation plus database relationships must work together.
119. MONEY STORAGE
Financial amounts should use:
NUMERIC(19,4)

rather than floating-point types.
Never use:
FLOAT
DOUBLE

for authoritative financial calculations.
120. JSONB USAGE
JSONB may be used for:
- flexible metadata
- configuration
- provider response metadata
- limits
- audit snapshots
But core relational business fields should not be hidden inside JSONB unnecessarily.
121. AUDIT SNAPSHOTS
For financial and sensitive modifications, old/new values may be stored in:
JSONB

inside audit_logs.
Sensitive credentials must never be copied into audit records.
122. DATABASE CONCURRENCY
The database design must protect:
- appointment slots
- bed assignments
- numbering
- coupon usage
- payment state
- refund state
- subscription state
Application-level checks alone are insufficient where concurrent requests can race.
123. DATABASE MIGRATION
Every schema change must be through Flyway.
Examples:
V1__initial_schema.sql
V2__add_patient_indexes.sql
V3__add_radiology_fields.sql

Actual migration naming/versioning must follow the project's agreed convention.
124. DATABASE IMPLEMENTATION RULE
Cursor must create the database from this specification.
It must not:
- invent missing tables
- merge tables
- remove tables
- duplicate tables
- create a second generic billing system
- create a second user system
- create a second patient system
- move DICOM binary data into PostgreSQL
125. 103-TABLE FINAL CHECKLIST
01 companies                         Γ£ô
02 organizations                    Γ£ô
03 branches                         Γ£ô
04 plans                            Γ£ô
05 features                         Γ£ô
06 plan_features                    Γ£ô
07 subscriptions                    Γ£ô
08 users                            Γ£ô
09 user_credentials                 Γ£ô
10 refresh_tokens                   Γ£ô
11 login_audit_logs                 Γ£ô
12 roles                            Γ£ô
13 permissions                      Γ£ô
14 role_permissions                 Γ£ô
15 user_roles                       Γ£ô
16 user_branches                    Γ£ô
17 user_departments                 Γ£ô
18 departments                      Γ£ô
19 hospital_settings                Γ£ô
20 branch_settings                  Γ£ô
21 holidays                         Γ£ô
22 patients                         Γ£ô
23 gender_masters                   Γ£ô
24 blood_group_masters              Γ£ô
25 patient_contacts                 Γ£ô
26 patient_identifiers              Γ£ô
27 doctor_profiles                  Γ£ô
28 doctor_fees                      Γ£ô
29 doctor_schedules                 Γ£ô
30 doctor_leaves                    Γ£ô
31 doctor_blocked_slots             Γ£ô
32 appointment_types                Γ£ô
33 appointments                     Γ£ô
34 opd_visits                       Γ£ô
35 visit_types                      Γ£ô
36 numbering_sequences              Γ£ô
37 consultations                    Γ£ô
38 clinical_notes                   Γ£ô
39 diagnosis_masters                Γ£ô
40 diagnoses                        Γ£ô
41 prescriptions                    Γ£ô
42 prescription_items               Γ£ô
43 patient_vitals                   Γ£ô
44 patient_consents                 Γ£ô
45 admission_types                  Γ£ô
46 admissions                       Γ£ô
47 wards                            Γ£ô
48 rooms                            Γ£ô
49 beds                             Γ£ô
50 bed_assignments                  Γ£ô
51 admission_doctors                Γ£ô
52 discharges                       Γ£ô
53 sample_types                     Γ£ô
54 lab_test_masters                 Γ£ô
55 lab_orders                       Γ£ô
56 lab_order_items                  Γ£ô
57 lab_samples                      Γ£ô
58 lab_results                      Γ£ô
59 lab_result_values                Γ£ô
60 lab_reports                      Γ£ô
61 modality_types                   Γ£ô
62 radiology_modalities             Γ£ô
63 radiology_procedure_categories   Γ£ô
64 radiology_procedures             Γ£ô
65 radiology_orders                 Γ£ô
66 radiology_studies                Γ£ô
67 radiology_reports                Γ£ô
68 dicom_studies                    Γ£ô
69 dicom_series                     Γ£ô
70 dicom_instances                  Γ£ô
71 patient_charges                  Γ£ô
72 patient_bills                    Γ£ô
73 patient_bill_items               Γ£ô
74 patient_discounts                Γ£ô
75 patient_tax_records              Γ£ô
76 patient_adjustments              Γ£ô
77 payment_methods                  Γ£ô
78 patient_payments                 Γ£ô
79 patient_payment_transactions     Γ£ô
80 refund_methods                   Γ£ô
81 patient_refunds                  Γ£ô
82 patient_receipts                 Γ£ô
83 saas_invoices                    Γ£ô
84 saas_invoice_items               Γ£ô
85 saas_discounts                   Γ£ô
86 saas_coupons                     Γ£ô
87 saas_coupon_usages               Γ£ô
88 saas_tax_records                 Γ£ô
89 saas_payments                    Γ£ô
90 saas_payment_transactions        Γ£ô
91 saas_refunds                     Γ£ô
92 saas_receipts                    Γ£ô
93 notification_templates           Γ£ô
94 notifications                    Γ£ô
95 notification_logs                Γ£ô
96 patient_portal_accounts          Γ£ô
97 patient_portal_credentials       Γ£ô
98 patient_portal_sessions          Γ£ô
99 document_types                   Γ£ô
100 documents                       Γ£ô
101 document_versions               Γ£ô
102 audit_logs                      Γ£ô
103 service_masters                 Γ£ô

DOCUMENT 02 ΓÇö FINAL DATABASE RULE
These 103 tables are the canonical HMS SaaS database structure.
The next detailed engineering document will use exactly these table names and relationships.
Document 02 complete.
Next:
DOCUMENT 03 ΓÇö COMPLETE BACKEND SPECIFICATION
Usmein hum define karenge:
- Spring Boot project structure
- packages
- entities
- repositories
- services
- controllers
- DTOs
- mappers
- security
- TenantContext
- transactions
- exception handling
- validation
- state machines
- business services
- background jobs
- Redis
- queue
- PACS integration
- document storage
- audit implementation
- testing structure
- Cursor coding rules.