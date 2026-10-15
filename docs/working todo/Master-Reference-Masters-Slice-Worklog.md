# Global Reference Masters Vertical Slice — Worklog

Updated: 2026-10-11

## Scope decision

The Backend Specification development order places Authentication, then Organization/Branch,
RBAC, Subscription and User before any master data. Per `docs/Project-Remaining-Work-Audit.md`
and `docs/P0-Owner-Approval-Packet.md`, those slices are **Blocked by owner decision**
(P0-1 … P0-6). The only area the audit classifies as **Pending implementation** (not
decision-blocked) is *Master catalogs*.

Within master catalogs, the only records with no tenant dependency are the two global
reference tables with no `organization_id`/`branch_id` columns:

- `gender_masters` (Document 02, Table 23)
- `blood_group_masters` (Document 02, Table 24)

They also carry no subscription-feature, branch-access or resource-ownership rule. This
slice therefore implements the first production vertical slice against exactly these two
tables. Patient/Hospital Billing, SaaS Billing, and all tenant-scoped masters (departments,
lab tests, radiology masters, service masters, diagnosis masters) remain out of scope.

## Implemented (entity → repository → DTO → mapper → service → controller)

Endpoints:

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/v1/gender-masters` | Paged list, optional `status` filter |
| GET | `/api/v1/gender-masters/{id}` | Read one |
| POST | `/api/v1/gender-masters` | Create |
| PUT | `/api/v1/gender-masters/{id}` | Update |
| GET | `/api/v1/blood-group-masters` | Paged list, optional `status` filter |
| GET | `/api/v1/blood-group-masters/{id}` | Read one |
| POST | `/api/v1/blood-group-masters` | Create |
| PUT | `/api/v1/blood-group-masters/{id}` | Update |

All responses use the standard success envelope (`ApiResponse`) with the request-scoped
`requestId`; errors use the standard error envelope. Pagination defaults to 20 and is
clamped to the documented maximum of 100.

## OPEN DECISIONS (recorded, not silently invented)

These items are not fully specified by the higher-authority documents. They were
implemented with the most conservative option and must be confirmed by the owner.

1. **Endpoint contract is not defined by Document 04.** Document 04 §13 lists department
   endpoints and §34/§41/§46 list diagnosis/lab/radiology master endpoints, but no gender
   or blood-group master endpoints. Paths follow the existing `*-masters` convention
   (`diagnosis-masters`). Open until Document 04 is extended.
2. **Field requiredness (D-02).** Document 02 marks no `Required` column for these tables,
   so database columns remain nullable. The API nonetheless requires `code` and `name`
   (Bean Validation) because a reference record without them is unusable. This is API-level
   validation, not a database nullability change.
3. **Code uniqueness (D-05) is unresolved.** Document 02 says gender `code` "should be
   unique"; the approved schema deliberately has **no** unique constraint, and
   `DatabaseFoundationIntegrationTests` asserts its absence. No uniqueness rule is enforced
   by this slice. Duplicate codes remain possible until D-05 is decided.
4. **Status vocabulary / lifecycle (D-06) is unresolved.** `status` is accepted as an
   optional free-form string (max 30 chars) with no state machine and no synthetic default.
5. **Write authorization (P0-4) is unresolved.** No master permission is defined in the
   permission catalogue, so writes currently require only authentication. A dedicated
   permission and role ceiling must be approved before production exposure.
6. **Audit (D-11) is unresolved.** Master create/update are not currently classified as
   high-risk audited operations. No audit record is written by this slice; append-only audit
   integration remains pending the audit/redaction decision.

## Files added

Common:

- `backend/src/main/java/com/hms/common/response/PageResponse.java`
- `backend/src/main/java/com/hms/common/exception/ResourceNotFoundException.java`
- updated `backend/src/main/java/com/hms/common/exception/GlobalExceptionHandler.java`
  (domain 404 with error code; 400 for malformed path/query parameter types)

Master module (`com.hms.master`):

- `GenderMasterRequest`, `GenderMasterResponse`, `GenderMasterMapper`, `GenderMasterService`,
  `GenderMasterController`
- `BloodGroupMasterRequest`, `BloodGroupMasterResponse`, `BloodGroupMasterMapper`,
  `BloodGroupMasterService`, `BloodGroupMasterController`
- updated `GenderMasterRepository`, `BloodGroupMasterRepository` (`findByStatus` paging query)

Tests:

- `backend/src/test/java/com/hms/master/GenderMasterServiceTest.java`
- `backend/src/test/java/com/hms/master/BloodGroupMasterServiceTest.java`
- `backend/src/test/java/com/hms/master/MasterControllerWebTest.java`
- updated `backend/src/test/java/com/hms/HmsSaasApplicationTests.java` (mocks the two
  repositories so the database-less foundation context still starts)

## Verification

Commands run from `backend`:

| Command | Result |
| --- | --- |
| `mvn -o -q test` | 50 tests run, 3 skipped (Testcontainers, Docker unavailable), 0 failures/errors. |
| `DatabaseFoundationIntegrationTests` | Skipped: no Docker in this environment, so it is not execution evidence. |

The `test` profile excludes DataSource/JPA/Flyway; the two new repositories are mocked there
so the real `GenderMasterService`/`BloodGroupMasterService` beans and controllers can still
be constructed. As more JPA-backed services are added, this context-loading strategy will
need revisiting (each new repository/service requires an override in the database-less
context).

## Definition of Done status for this slice

Satisfied: entity, repository, DTO, mapper, service, controller, validation, transactions,
pagination, exception handling, unit tests, web-layer tests, migration (none needed).

Deferred / open: authorization (P0-4), tenant isolation (N/A — global data), audit (D-11),
persistence/Testcontainers integration run, OpenAPI annotation polish.
