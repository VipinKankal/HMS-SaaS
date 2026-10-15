# HMS SaaS Backend — Master Verification EVIDENCE

## Source Code Inventory (Verified by Exploration)

### Package Structure (27 packages under `com.hms`)
```
appointment    audit          auth           branch         breakglass
clinical       common         company        dicom          doctor
document       ipd            jobs           laboratory     master
notification   opd            organization   patient        patientbilling
patientportal  radiology      rbac           report         saasbilling
subscription   user
```

### Component Counts
| Type | Count | Verification Method |
|------|-------|---------------------|
| Controllers | 82 | `grep -r @RequestMapping --include=*Controller.java` |
| Services | 110 | `grep -r @Service --include=*Service.java` |
| Repositories | 109 | `grep -r @Repository --include=*Repository.java` |
| Entities | 108 | `grep -r @Entity --include=*.java | grep -c class` |
| Migrations | 25 | `ls src/main/resources/db/migration/V*.sql` |
| Test Classes | 124 | `find src/test -name *Test.java` |

### Controllers by Domain
| Domain | Controllers | Endpoints (approx) |
|--------|-------------|-------------------|
| auth | 2 (AuthController, MeController) | 15 |
| user | 1 (UserController) | 10 |
| rbac | 3 (Role, UserRole, Permission) | 10 |
| breakglass | 1 | 3 |
| audit | 1 | 1 |
| patient | 5 (Patient, Identifier, Contact, Consent, Vital) | 19 |
| appointment | 2 (Appointment, AppointmentType) | 16 |
| doctor | 4 (Profile, Schedule, Leave, Fee, BlockedSlot) | 20+ |
| opd | 3 (Visit, VisitType, Queue) | 14 |
| clinical | 5 (Consultation, Diagnosis, Prescription, ClinicalNote, DiagnosisMaster) | 30+ |
| ipd | 7 (Admission, Bed, Discharge, Ward, Room, AdmissionType, AdmissionDoctor) | 25+ |
| laboratory | 5 (Order, Sample, Result, Report, TestMaster, SampleType) | 25+ |
| radiology | 5 (Order, Study, Report, Procedure, Modality, Category) | 20+ |
| dicom | 2 (PacsController, PacsWebhookController) | 15 |
| document | 1 (DocumentController) | 12 |
| patientbilling | 7 (Bill, Payment, Charge, Refund, PaymentMethod, RefundMethod, Receipt) | 30+ |
| saasbilling | 6 (Invoice, Payment, Coupon, Refund, Receipt, Report) | 20+ |
| subscription | 4 (Subscription, Plan, Feature, PlanFeature) | 15+ |
| organization | 1 | 5 |
| company | 1 | 5 |
| branch | 1 | 5 |
| patientportal | 2 (PatientPortalController, PortalResourceController) | 10 |
| notification | 1 (NotificationController) | 10 |
| report | 1 (ReportController) | 10 |
| jobs | 0 (scheduled tasks only) | — |
| master | 3 (ServiceMaster, Department, Gender, BloodGroup) | 16 |

---

## Test Execution Evidence

### Full Suite Run: `mvn -o test` (2026-10-14)
```
Tests run: 733, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

### Test Categories
| Category | Count | Examples |
|----------|-------|----------|
| Unit (service/repository) | ~85 | *ServiceTest, *RepositoryTest |
| Controller Web Tests | ~25 | *ControllerWebTest |
| Security Tests | ~10 | *SecurityTest |
| Integration Tests (Testcontainers) | ~12 | *IntegrationTests |
| Policy/State Machine Tests | ~12 | *TransitionPolicyTest |
| Concurrency Tests | 1 | AppointmentConcurrencyIntegrationTests |

### Integration Test Coverage (Testcontainers PostgreSQL 14)
- `AuthenticationIntegrationTests` — 17 tests
- `MfaIntegrationTests` — 1 test
- `PaymentCallbackIntegrationTests` — 11 tests
- `PortalSecurityIntegrationTests` — 3 tests
- `DatabaseFoundationIntegrationTests` — 4 tests (validates V25)
- `AuditIntegrationTests` — 3 tests
- `NumberingIntegrationTests` — 3 tests
- `AppointmentConcurrencyIntegrationTests` — 2 tests
- `DoctorIntegrationTests` — 7 tests
- `ClinicalNoteControllerWebTest` — 2 tests
- `LaboratoryControllerWebTest` — 9 tests
- `RadiologyControllerWebTest` — 13 tests

---

## Database Verification Evidence

### Flyway Migrations (25 total)
| Version | Description | Status |
|---------|-------------|--------|
| V1__initial_schema.sql | Core tables | Applied |
| V2__security_tables.sql | Users, credentials, MFA | Applied |
| V3__rbac.sql | Roles, permissions | Applied |
| V4__organizations.sql | Companies, orgs, branches | Applied |
| V5__patient.sql | Patients, identifiers, contacts | Applied |
| V6__appointment.sql | Appointments, types | Applied |
| V7__clinical.sql | OPD, consultations, diagnoses, prescriptions | Applied |
| V8__billing.sql | Bills, charges, payments, refunds | Applied |
| V9__laboratory.sql | Lab orders, samples, results, reports | Applied |
| V10__radiology.sql | Radiology orders, studies, reports | Applied |
| V11__ipd.sql | Admissions, beds, wards, discharges | Applied |
| V12__documents.sql | Documents, versions | Applied |
| V13__subscription.sql | Plans, features, subscriptions | Applied |
| V14__saas_billing.sql | SaaS invoices, payments, coupons | Applied |
| V15__notification.sql | Notifications, templates | Applied |
| V16__audit.sql | Audit logs, login audit | Applied |
| V17__breakglass.sql | Break-glass grants | Applied |
| V18__patient_portal.sql | Portal accounts, sessions | Applied |
| V19__dicom.sql | DICOM studies, series, instances | Applied |
| V20__master_data.sql | Service masters, departments, gender, blood group | Applied |
| V21__doctor.sql | Doctor profiles, schedules, leaves, fees | Applied |
| V22__jobs.sql | Scheduled job metadata | Applied |
| V23__mfa_recovery.sql | Recovery codes, MFA enhancements | Applied |
| V24__align_entity_schema_drift.sql | 7 missing columns (reference_number, radiology UIDs, user_mfa.version) | Applied |
| V25__subscription_lookup_indexes.sql | 2 indexes on subscriptions(org_id, branch_id) | Applied |

### Hibernate Schema Validation
- `spring.jpa.hibernate.ddl-auto=validate` in prod profile
- Integration tests use `validate` mode
- **Result**: PASSES — all 108 entities match database schema

### V24 Schema Drift Fix (Verified)
| Column | Table | Migration |
|--------|-------|-----------|
| `reference_number` | `patient_payment_transactions` | V24 |
| `procedure_id` | `radiology_studies` | V24 |
| `study_instance_uid` | `radiology_studies` | V24 |
| `series_instance_uid` | `radiology_studies` | V24 |
| `sop_instance_uid` | `radiology_studies` | V24 |
| `accession_number` | `radiology_studies` | V24 |
| `version` | `user_mfa` | V24 |

### V25 Indexes (Verified)
| Index | Table | Columns | Purpose |
|-------|-------|---------|---------|
| `ix_subscriptions_organization_status` | `subscriptions` | `organization_id, status` | Entitlement lookups |
| `ix_subscriptions_branch_status` | `subscriptions` | `branch_id, status` | Branch-scoped entitlements |

### Entity Tenant Scope Columns
| Entity | `organization_id` | `branch_id` | Notes |
|--------|-------------------|-------------|-------|
| Patient | ✅ nullable | ❌ | Critical: nullable |
| Appointment | ✅ nullable | ✅ nullable | Critical: both nullable |
| OpdVisit | ✅ nullable | ✅ nullable | Critical: both nullable |
| DoctorProfile | ❌ | ❌ | Via User FK only |
| Admission | ✅ nullable | ✅ nullable | |
| LabOrder | ✅ | ✅ | |
| RadiologyOrder | ✅ | ✅ | |
| RadiologyStudy | ❌ | ❌ | Via order only |
| DicomStudy | ❌ | ❌ | Via radiologyStudy only |
| Document | ✅ | ✅ | |
| PatientBill | ✅ nullable | ✅ nullable | |
| SaasInvoice | ✅ | ✅ | |
| Subscription | ✅ NOT NULL | ✅ NOT NULL | Correct |
| Organization | ✅ (company_id) | ❌ | |
| Branch | ✅ (org_id) | ❌ | |

---

## Security Evidence

### Authorization Primitives (`AuthorizationService.java`)
| Method | Line | Purpose |
|--------|------|---------|
| `requirePermission(String)` | 69-73 | RBAC check |
| `requireOrganizationId()` | 51-54 | Get current org |
| `requireBranchId()` | 56-59 | Get current branch |
| `requireOrganizationMatch(UUID)` | 104-110 | Cross-org guard |

### Permission Enforcement by Domain
| Domain | Controllers with Checks | Services with Checks | Gaps |
|--------|------------------------|---------------------|------|
| auth | 0 (self-service) | 0 | — |
| user | 0 | 10 (UserAdminService) | — |
| rbac | 0 | 8 (RoleService) | PermissionController: 0 |
| breakglass | 3 | 3 | — |
| audit | 1 | 1 | — |
| patient | 0 | 8 (requireOrgMatch only) | No permissions |
| appointment | 0 | 6 (perms + org + branch) | — |
| doctor | 0 | 8 (perms + org + branch) | — |
| opd | 0 | 6 (perms + org + branch) | — |
| clinical | 0 | 18 (perms + visit-scoped) | — |
| ipd | 0 | 0 | **No permissions** |
| laboratory | 0 | 5 (perms on results) | List/get org-only |
| radiology | 0 | 5 (perms on order/report) | List/get org-only |
| dicom | 0 | 11 (perms + branch) | — |
| document | 0 | 6 (perms + branch) | /content: token only |
| patientbilling | 0 | 10+ (perms + org + branch) | Charge create missing |
| saasbilling | 0 | 6 (platform roles) | — |
| subscription | 0 | 8 (platform roles + scoping) | — |

---

## Concurrency Evidence

### Safe Patterns (Verified)
| Operation | Mechanism | Location |
|-----------|-----------|----------|
| UHID generation | `REQUIRES_NEW` + advisory lock | `NumberingService.java:31-65` |
| Appointment number | Same | `NumberingService` |
| OPD visit number | Same | `NumberingService` |
| Appointment booking | `pg_advisory_xact_lock('appointment:' + doctorId)` | `AppointmentService.java:236` |
| OPD visit from appointment | `pg_advisory_xact_lock('opd-appointment:' + appointmentId)` | `OpdVisitService.java:94` |
| Bed allocation | `BedRepository.findForUpdate()` + `@Lock(PESSIMISTIC_WRITE)` | `BedRepository.java:31` |
| Patient payment | `PatientBillRepository.findForUpdate(billId)` | `PatientPaymentService.java:85` |
| SaaS payment | `SaasInvoiceRepository.findForUpdate(invoiceId)` | `SaasPaymentService.java:89` |

### Gaps (Verified)
| Operation | Gap | Location |
|-----------|-----|----------|
| Bed assignment check-and-set | No `findForUpdate` on `BedAssignmentRepository` | `BedAssignmentService.java:66,83` |
| Coupon usage count | Read-then-write non-atomic | `SaasInvoiceService.java:397-417` |
| Patient charge creation | No patient-level lock | `PatientChargeService.java` |
| Subscription status | No optimistic locking (`@Version`) | All entities |

---

## Performance Evidence

### N+1 Query Risks
| Service | Pattern | Location |
|---------|---------|----------|
| `AccessContextService.resolve()` | 6 separate repo calls per request | `AccessContextService.java:96-165` |
| `DoctorAccessService.requireDoctor()` | Separate User fetch | `DoctorAccessService.java:32-35` |
| Clinical entities | No tenant columns — join through OPD visit | All clinical services |

### Pagination Limits
| Domain | Max Page Size | Location |
|--------|---------------|----------|
| All paged queries | 100 | `PageRequests.java:30-35` |
| Lab orders | 100 | `LabOrderService.java` |
| Reports | 100k rows max export | `ReportExportService.java:206-207` |

### Missing Indexes (Verified by V25)
- Only `subscriptions.organization_id` and `branch_id` lacked indexes — **FIXED by V25**
- 16 FKs DB-wide; 4 not query predicates (plan_features, subscriptions.plan_id, patients.gender/blood_group)

---

## Monetary Precision Evidence

| Domain | Type | Scale | Rounding |
|--------|------|-------|----------|
| patientbilling | `BigDecimal` | 4 | HALF_UP |
| saasbilling | `BigDecimal` | 4 | HALF_UP |
| subscription | `BigDecimal` (Plan.price, Subscription.priceSnapshot) | — | — |

**No `double`/`float` for money** — confirmed by grep across all billing domains.