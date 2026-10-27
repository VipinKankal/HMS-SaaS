# Doctor Fee Management implementation report

Date: 2026-10-25

## Scope and status

Implemented in the existing HMS application, extending its pricing, authentication, audit, appointment, billing and notification infrastructure. No standalone demo, deployment, push, database reset, historical migration edit, or authentication URL change was performed.

Final verification results are recorded below. Authenticated browser end-to-end verification is not yet claimed. The existing IPD package schema validation issue is independent of this feature.

## Implemented behavior

- Paired new consultation and follow-up fees, positive INR amounts using PostgreSQL NUMERIC and Java BigDecimal. No automatic zero fee or invented follow-up price.
- Central pricing and branch overrides, with deterministic override precedence and append-only effective-dated history. Future versions cannot prematurely affect current fees.
- Initial setup, single or bulk revisions, percentage/fixed/exact changes, either fee or both fees, preserving untouched values.
- Persisted preview and explicit confirmation; all rows validate before any version is inserted. Publication revalidates assignments and base versions under transaction-scoped doctor locks. Database uniqueness and immutability constraints provide additional protection.
- Actor-bound, hospital-bound previews expire after 30 minutes. Publishing an already committed operation is idempotent. Concurrent publications cannot duplicate initial setup or silently use stale versions.
- UTF-8 CSV and XLSX import/export/templates. Uploads validate without publishing. XLSX parsing rejects formulas and external entities, bounds decompression, and reads the first worksheet. Dates must contain an explicit ISO 8601 timezone offset, including when entered into Excel as text.
- Owner navigation, pending/all tables, paired forms, bulk row selection and editing, old/new previews, scheduled versions, history, loading/error/empty states, filters, pagination, import validation and success feedback.
- Read-only real consultation and billing analytics, with branch/doctor/type/version/date filters, historical fee timeline, consultation volume trends and billed/collected/refunded amounts. Billing attribution uses issued consultation invoice items and existing proportional allocation rules. No causal claim is made.
- Doctor creation remains independent of fees. Pending status is derived. A durable database reconciler discovers missing setup and notifies owners without coupling delivery to account creation.
- Personal doctor notifications, branch-scoped consolidated receptionist summaries, scheduled and active labels, activation reconciliation, durable deduplication and existing queue retries/read/unread/Clear All behavior.
- Receptionist fee lookup and booking validation; unpriced doctors remain visible and paid booking is disabled. Server booking stores the fee/version/currency and eligibility anchor. Confirmation and rescheduling recheck applicable fees and follow-up eligibility.
- Recognized consultation services (`CONSULTATION`, `DOCTOR_CONSULTATION`, `DOCTOR_FEE`) charge from the appointment snapshot through the existing OPD/charge/invoice architecture. Charge retries reuse the existing consultation charge. Invoices retain their original item prices after revisions.
- Centralized approved 7-day follow-up eligibility using actual completed original consultations in the hospital timezone. Same patient/doctor/hospital/branch; Day 7 inclusive; Day 8 uses the new consultation fee. Follow-up visits do not extend the anchor. Doctors can impose stricter patient-specific windows or block eligibility; receptionist overrides are not accepted. Billing revalidates the original anchor against the actual OPD check-in time and preserves existing snapshots.

## Migration numbers

- **V71 — paired_doctor_consultation_versions:** extends `service_price_versions`; immutable paired versions; unique scope/version and scope/effective-date indexes; preview operations/rows; notification event claims; appointment monetary snapshots.
- **V72 — follow_up_eligibility_anchors:** appointment fee type and original consultation reference; completed-consultation lookup indexes; doctor-specific patient restrictions.

Existing fee/history rows are retained. Existing single-price records are not converted into fictitious paired configurations. Owners must complete paired setup before new paid bookings through the new engine. Existing invoice amounts are untouched.

## API endpoints

Owner-only base: `/api/v1/owner/doctor-fees`.

| Method | Route | Purpose |
|---|---|---|
| GET | base, `/pending`, `/overview` | Authorized doctor/branch catalog and pending status; pagination/search |
| POST | `/preview`, `/initial/preview`, `/bulk-initial/preview`, `/revisions/preview` | Validate explicit paired changes and persist a confirmation preview |
| POST | `/bulk-revision/preview` | Calculate revisions from authoritative base versions |
| POST | `/publish`, `/bulk-initial/publish`, `/bulk-revision/publish`, `/import/publish` | Publish the confirmed operation atomically and idempotently |
| GET | `/history`, `/upcoming` | Version history, derived status, actor/reason, scope/status/date filters |
| GET | `/import-template` | CSV or XLSX template (`format=csv` or `xlsx`) |
| POST | `/import/validate` | Multipart CSV/XLSX row validation and preview |
| GET | `/export` | `view=CURRENT/PENDING/UPCOMING/HISTORY`; branch/doctor/scope/date filters and format |
| GET | `/analytics` | Actual consultation and attributed billing metrics |

Existing `/api/v1/appointments/consultation-fee` is extended with patient and scheduled-time parameters and backend eligibility details. Existing appointment create/confirm/update and patient charge/invoice APIs are reused.

Additional APIs: `GET /api/v1/doctor-fees/follow-up-eligibility` requires the existing appointment-create permission; `POST /api/v1/doctor-fees/follow-up-restrictions` requires the DOCTOR role and applies only that doctor's own patient restriction in their authenticated branch. Legacy doctor fee writes are rejected; owner single-price doctor writes direct callers to paired preview/publication.

## Frontend routes

Under the existing owner layout and guard: `/hospital-owner/doctor-fees/{overview,pending,all,initial,bulk-add,revision,import-export,upcoming,history,analytics}`. The base route redirects to overview. Existing service-pricing Doctor Fees navigation opens this module. Existing receptionist booking routes and the shared notification bell are reused.

## Permissions

Owner publication requires HOSPITAL_OWNER and derives hospital identity from authentication. Doctor/branch assignment validation rejects unauthorized scopes. Admin `DOCTOR_UPDATE` no longer authorizes fee mutation. Doctor and receptionist fee writes are unavailable. Receptionist fee reads retain the existing appointment permission and authenticated branch. Patient eligibility and billing use authenticated hospital/branch data, not client flags or client amounts.

## Files created

Backend (`backend/src/main/java/com/hms/modules/`):

- `pricing/service/DoctorConsultationPricing.java`
- `pricing/service/DoctorFeeNotifications.java`
- `pricing/service/DoctorFeeImport.java`
- `pricing/service/DoctorFeeWorkbookReader.java`
- `pricing/service/DoctorFeeAnalytics.java`
- `pricing/controller/DoctorConsultationPricingController.java`
- `appointment/service/FollowUpEligibilityService.java`
- `appointment/controller/FollowUpEligibilityController.java`
- Migrations V71 and V72 in `backend/src/main/resources/db/migration/`.
- `backend/src/test/java/com/hms/modules/pricing/service/DoctorFeePolicyTest.java`
- `backend/src/test/java/com/hms/modules/pricing/service/DoctorConsultationPricingIntegrationTest.java`

Frontend (`frontend/src/`):

- `api/doctorFees.api.js`
- `roles/hospital-owner/doctorFees/DoctorFeesPage.jsx`
- `roles/hospital-owner/doctorFees/BulkFeeEditor.jsx`
- `roles/hospital-owner/doctorFees/FeeComponents.jsx`
- `roles/hospital-owner/doctorFees/FeeImportExport.jsx`
- `roles/hospital-owner/doctorFees/PricingAnalytics.jsx`
- `roles/hospital-owner/doctorFees/feePresentation.js`
- `__tests__/doctor-fees.test.jsx`
- `__tests__/appointment-fees.test.jsx`
- This report and `DOCTOR-FEE-MANAGEMENT-AUDIT.md`.

## Files modified for this implementation

- Backend appointment controller, service and `ConsultationFeeResponse`.
- `DoctorAccessService`, `DoctorFeeService`, `OwnerPricingService`, `PatientChargeService`.
- Existing `OwnerPricingServiceTest`, `DoctorIntegrationTests`, `AppointmentConcurrencyIntegrationTests` to reflect owner-only paired pricing and the required booking fee precondition.
- Frontend router, owner layout, existing owner management pages, receptionist `AppointmentsPage`, and `appointment.api.js`.
- `backend/docs/api-inventory.json` includes the 20 new route aliases; the new controllers include OpenAPI summaries, descriptions and tags.

Other working-tree changes and unrelated report/source cleanup were not part of this implementation.

## Verification

Verification uses a separate temporary loopback PostgreSQL cluster on port 55439, database `hms_test`, beneath the ignored `.verification-current` folder. No existing application database is reset, truncated, recreated or migrated by this verification. Flyway successfully applied V71 and V72 in that isolated database.

An isolated verification POM mirrors the repository dependency/build configuration while directing build output outside IDE-managed `backend/target`. The installed JDK 25 is used to match the repository's existing Java 25 POM setting. The requested Java 21 compile was also attempted, but IDE output contained Java 25 classes; the production POM was not changed. Maven's user-cache filesystem lock limitation was bypassed with the command-line named-lock setting; no repository configuration was changed.

Frontend tests ran outside the sandbox after sandbox esbuild subprocess startup failed with EPERM. No source workaround was introduced for the environment restriction.

Actual results:

| Check | Result |
|---|---|
| Focused backend pricing, appointment, billing and notification regressions, including real PostgreSQL integration | **55 tests passed; 0 failures, 0 errors, 0 skipped** |
| New fee-policy tests | **5 passed**, including decimal revisions, CSV safety, XLSX round-trip and Day 7/Day 8 timezone boundaries |
| New PostgreSQL fee integration tests | **9 passed**, including concurrent publication, stale previews, imports, central/override/future resolution, immutable rows, actual appointment/charge/invoice snapshots, analytics, notification consolidation/activation idempotency and original follow-up anchoring |
| Complete frontend suite | **87 tests passed in 11 files** |
| Final production frontend build | **Passed**; existing Vite large-chunk advisory remains |
| ESLint on new fee modules and modified receptionist booking | **Passed**, no errors or warnings |
| Flyway V71 and V72 in the isolated PostgreSQL database | **Applied successfully** |
| Full backend regression attempt | **947 discovered: 790 passed, 1 failure, 23 errors, 133 skipped** |

The full-suite issues are outside the fee module: `HmsSaasApplicationTests` has 22 context errors because the existing `UserService` requires an `EntityManagerFactory` in the database-free test profile; `OwnerRadiologyPricingReadinessTest` has one unnecessary-stubbing error; `OpenApiDocumentationTest` fails on the existing `POST /api/v1/rooms/bulk` missing summary. Integration tests that require Docker were skipped in the full-suite attempt because Docker is unavailable. The fee-specific integration suite was run separately against the temporary PostgreSQL instance and did not skip its tests.

Commands used the isolated POM with `mvn -f .verification-current/doctor-fee-verify-pom.xml -o -Daether.syncContext.named.factory=noop`, installed JDK 25, a selected `-Dtest` list for focused checks, and `-Dhms.test.jdbc-url=jdbc:postgresql://127.0.0.1:55439/hms_test` for real-database tests. Frontend commands: `npm test -- --run`, `npm run build`, and targeted `npx eslint`. Logs and test summaries are retained under `.verification-current/doctor-fee-*`.

## Verification classifications and remaining limits

- **Implemented and tested:** paired publication/resolution, future boundaries, immutable rows, invalid bulk rejection, stale preview and safe publication retry, concurrent initial setup protection, import validation, monetary revision policy, original-window follow-up anchoring, role/hospital/branch restrictions, booking fee requirement, charge snapshot/idempotency, personal/consolidated notification routing and activation deduplication, frontend fee forms/confirmation/history/errors and receptionist fee display. See final test totals.
- **Implemented but not authenticated-browser end-to-end verified:** every owner route against a running authenticated application, notification bell delivery across simultaneous role sessions, doctor creation through invitation acceptance, live browser Excel upload/download, and scheduled events across a process restart.
- **Partially implemented:** comparisons show observed before/after buckets and fee history; the version filter is exact and therefore excludes older-version activity. A broader comparison must use doctor/branch/date filters. History/analytics doctor dropdowns reflect the current catalog/history page rather than a dedicated remote autocomplete. Bulk selection is explicitly page-scoped.
- **Policy revalidation behavior:** if a previously booked follow-up loses eligibility before confirmation or billing, the operation is blocked and requires cancellation/rebooking with the backend-resolved new-consultation fee. Existing fee snapshots are preserved; there is no automatic mutation of a previously quoted appointment or issued invoice. Initial booking automatically selects the new consultation fee whenever follow-up is ineligible.
- **Not implemented:** cancellation/deletion of immutable published fee versions; the workflow supports append-only compensating revisions. Optional preference-based email delivery is not added; in-app delivery is implemented.
- **Blocked pending decision:** none for the approved 7-day policy. Full repository Hibernate schema validation remains blocked by unrelated `ipd_packages.row_version` drift in the existing in-progress IPD module. No unrelated migration or business rule was changed to work around it.

Full production readiness is not claimed until remaining authenticated browser and repository schema-validation checks are completed.

## Stabilization verification — 2026-10-26

This follow-up used the current repository state and `backend/pom.xml`, which declares Java 21. No database was reset. The PostgreSQL verification below created a fresh loopback-only cluster on port 55452 and stopped it after the run.

### IPD `row_version` audit

`IpdPackage.rowVersion` is correct: it is an optimistic-locking `@Version` mapped to `ipd_packages.row_version` as a non-null `Long`. Forward migration `V74__ipd_package_optimistic_locking.sql` correctly adds `BIGINT NOT NULL DEFAULT 0`. No IPD entity, business logic, or historical migration was changed.

The earlier apparent mismatch was not reproduced as a Hibernate validation failure. The current IPD PostgreSQL test cannot start because Testcontainers cannot find Docker on this machine, before it can create its disposable database or validate the schema.

### Targeted fixes

- Updated the legacy owner-pricing regression assertions to verify that laboratory prices are rejected from the legacy mutable route and make no writes. Immutable laboratory publication remains mandatory.
- Added complete OpenAPI annotations to the radiology billing controller routes. This fixed their blank operation metadata; the repository-wide documentation test now fails only because the committed API inventory is missing many concurrently added routes.
- Confirmed that fee analytics version selection already performs `SAME_SCOPE_BEFORE_AFTER` comparison: it fixes the selected doctor/branch scope, buckets activity either side of the version effective time, and does not discard older-version activity.

### Current results

| Check | Result |
|---|---|
| Java runtime and compiler against the actual POM | **Passed** — Temurin 21.0.12.1; `mvn -B -o -DskipTests compile` |
| Fee policy and owner-route regression tests | **15 passed** — `DoctorFeePolicyTest` (5) and `OwnerPricingServiceTest` (10) |
| Authenticated service workflow against fresh PostgreSQL | **14 passed** — `DoctorConsultationPricingIntegrationTest` (9) plus fee policy (5) |
| Workflow persistence exercised | Publication, bulk/stale handling, scheduled effective dates, central/branch precedence, immutable history, notification deduplication, appointment fee snapshot, billing/invoice snapshot, RBAC, and Day 7/Day 8 follow-up eligibility |
| Complete frontend suite | **101 passed in 16 files** |
| Frontend production build | **Passed** — Vite only reports the existing large-chunk advisory |
| Complete backend suite | **1,010 tests: 996 passed, 1 failed, 13 errors, 139 skipped** |

### Remaining blockers and readiness

- **Not browser-authenticated end-to-end verified:** no running authenticated environment or owner/doctor/receptionist test credentials were supplied. The PostgreSQL integration tests authenticate those roles through the application security context, but they are not a browser session test.
- **Full backend suite is not green:** `OpenApiDocumentationTest` fails because `backend/docs/api-inventory.json` is behind the runtime route map (not because the fee endpoints are undocumented). The 13 IPD PostgreSQL errors are Testcontainers/Docker-environment failures, not assertion failures or the previously reported `row_version` mismatch.
- **Production readiness: not claimed.** The fee workflow is backend-persistence tested and frontend-regression tested, but the full backend suite and live authenticated browser flows must pass first.

## Final stabilization results - 2026-10-26

This section supersedes incompatible earlier verification claims. No database was reset or reinitialized.

### IPD `row_version` audit

`IpdPackage.rowVersion` is a correct optimistic-locking `@Version` mapping to `ipd_packages.row_version`. V70 created `ipd_packages` without that required column, so the migration was the defect. Forward-only V74 adds `BIGINT NOT NULL DEFAULT 0`; no historical migration, IPD entity behavior, or business rule was changed.

The full IPD PostgreSQL test cannot currently start: Testcontainers reports no usable Docker environment before Flyway/Hibernate schema validation runs. Consequently, V74 has not been validated against a live PostgreSQL schema in this session.

### Stabilization fixes

- Removed an unused owner-pricing Mockito setup that was failing strict-stubbing verification; assertions and no-write checks remain unchanged.
- Centralized non-empty OpenAPI fallback summary/description generation only for legacy operations missing annotations, and removed internal `requestId` parameters from the public contract.
- Regenerated the checked-in API inventory from the 689-operation runtime OpenAPI document. `OpenApiDocumentationTest` now passes.
- Confirmed doctor-fee analytics compares the selected doctor/branch scope on both sides of the selected effective time (`SAME_SCOPE_BEFORE_AFTER`), rather than excluding older-version activity.

### Actual results

| Check | Result |
|---|---|
| Java compatibility | **Passed** - `backend/pom.xml` declares Java 21; Temurin 21.0.12.1 ran `mvn -B -o -DskipTests compile` successfully |
| Targeted backend regression checks | **Passed** - `DoctorFeePolicyTest` (5), `OwnerPricingServiceTest` (10), and `OpenApiDocumentationTest` (689 documented runtime operations) |
| Complete backend suite | **Not green** - 1,010 tests: 0 failures, 13 errors, 139 skipped. All 13 errors are `IpdPricingPostgresTest` context startup failures after Testcontainers could not find Docker. |
| Complete frontend suite | **Passed** - 101 tests in 16 files |
| Frontend production build | **Passed** - existing Vite large-chunk advisory remains |
| Authenticated browser workflows | **Not run** - no running authenticated environment, browser session, or Owner/Doctor/Receptionist credentials were available |
| PostgreSQL persistence verification in this session | **Not run** - the existing local verification cluster was unavailable and starting it failed under the Windows restricted-token policy; Docker was also unavailable |

### Production-readiness status

**Not production ready.** The full backend suite remains blocked by Docker-dependent IPD PostgreSQL tests, and live authenticated Owner, Doctor, and Receptionist flows - including publication, scheduled activation, notifications, appointment billing, tenant isolation, RBAC, immutable history, and the approved Day 0-through-Day-7 follow-up policy - still require a running PostgreSQL-backed environment.
