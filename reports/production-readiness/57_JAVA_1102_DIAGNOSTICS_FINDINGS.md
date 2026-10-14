# HMS SaaS — Java 1102 Diagnostics FINDINGS

## Original Diagnostic Count: 1,102 messages

### Category Breakdown (from original diagnostic log)

| Category | Count | Status |
|---|---|:---|
| Missing imports/symbols, unresolved classes, cascading errors | 232 | P0 — Under investigation |
| Unused imports | 732 | P2 — Under investigation |
| Null safety / possible null dereference | 48 | P1 — Under investigation |
| Non-type-safe Spring Data property references | 60 | P3 — Under investigation |
| Unchecked generic type conversions | 11 | P1 — Under investigation |
| Unused fields and local variables | 9 | P1/E — Under investigation |
| Deprecated API usage | 3 | P3 — Under investigation |
| Controller mapping style suggestions | 5 | P3/E — Under investigation |
| Resource leak | 1 | P1 — Under investigation |
| Unnecessary `@Repository` | 1 | P3/E — Under investigation |
| **TOTAL** | **1,102** | |

### P0 — Missing Symbols / Unresolved Classes (232 messages)

**Root cause:** 26-domain package reorganization moved many classes into subpackages
(e.g., `com.hms.document.Document` → `com.hms.document.entity.Document`),
with corresponding import updates needed in affected files.

**Key affected classes:**
- `com.hms.document.Document` → moved to `com.hms.document.entity.Document`
- `com.hms.document.DocumentVersion` → moved to `com.hms.document.entity.DocumentVersion`
- `com.hms.document.DocumentRepository` → moved to `com.hms.document.repository.DocumentRepository`
- `com.hms.document.DocumentType` → moved to `com.hms.document.entity.DocumentType`
- `com.hms.document.DocumentVersionRepository` → moved to `com.hms.document.repository.DocumentVersionRepository`
- `com.hms.document.LocalDocumentStorage` → moved to `com.hms.document.service.LocalDocumentStorage`
- `com.hms.document.StorageKeyFactory` → moved to `com.hms.document.util.StorageKeyFactory`
- `com.hms.common.exception.UnauthorizedException`, `AuthorizationException`, `BusinessValidationException`, `ResourceNotFoundException`, `ExternalServiceException`
- `com.hms.common.security.AuthorizationService`, `AuthenticatedUser`, `AuditService`
- `com.hms.patient.Patient`, `PatientRepository`, `Branch`, RBAC types
- `com.hms.document.DocumentService`, `LocalDocumentStorage`, `DocumentServiceTest`

**Cascading errors from missing primary types:**
- `BeanUtils.instantiateClass` failures when DTO/base classes couldn't be resolved
- Mockito `any(Class<T>)` failures when mock types were unresolved
- `setOrganizationId` on Object failures when entity classes weren't visible
- Missing DTO method reference cascades

**Current status:** Code compiles successfully (mvn compile BUILD SUCCESS) with package reorganization completed. Verify each originally unresolved symbol is either:
(a) Demonstratively resolved by the package reorganization, or
(b) Documented with file:line/evidence as still unresolved.

### P1 — Null Safety / Possible Null Dereference (48 messages)

**Key areas to inspect:**
- HmsRedisClient or the actual site where `failure` may be null
- Method references (Function<T,R>, BiFunction, Comparator)
- Spring Data's nullness annotations
- Potential nullable inputs and output contracts

### P1 — Unchecked Generic Type Conversions (11 messages)

**Key sites:**
- Raw `Map` usage
- Mockito `ArgumentCaptor<List<PatientBillItem>>`
- Mockito `ArgumentCaptor<List<PatientTaxRecord>>`
- Mockito `ArgumentCaptor<List<SaasTaxRecord>>`
- Mockito `ArgumentCaptor<Iterable<RecoveryCode>>`

### P2 — Unused Imports (732 messages)

**Strategy:**
1. Remove genuinely unused Java imports in `src/main/java` and `src/test/java`
2. Preserve imports needed by annotations, static assertions, Mockito matchers, generated code, package-info, reflection or conditional compilation
3. Prefer IntelliJ/VS Code language-aware organize imports or a narrowly scoped parser-safe tool over regex-only deletion
4. Batch by module; compile/test-compile after each batch
5. Investigate if unused-import reports are false positives due to unresolved classes before deleting them

### P3 — Non-type-safe Spring Data Property References (60 messages)

**Strategy:**
- Inspect actual entities and repositories
- Validate Spring Data method names, Sort.by/PageRequest field names and @Query paths against real properties
- String property names can be legitimate; do not mass-refactor them to satisfy an advisory tool or change API sorting/filtering behavior
- For each property warning, verify it is either valid/approved by tests or fix an actual invalid property
- Categorize SAFE_TO_RETAIN separately from FIXED

### P3 — Controller Mapping Style Suggestions (5 messages)

**Suggestions:** `/{doctorId}/blocked-slots`, `/fees`, `/leaves`, `/schedules`, and `/{reportId}`

**Approach:** These are style suggestions, not necessarily defects. Avoid changing controller-level `@RequestMapping` if it would affect routes, security matchers, OpenAPI paths or test behavior. Only refactor when verified route-identical with regression tests. Otherwise document `INFORMATIONAL_SAFE_TO_RETAIN`.

### P3 — @Repository Suggestion (1 message)

**Approach:** Confirm bean registration and exception translation behavior before removing. Do not alter persistence wiring solely to suppress an IDE hint.

### P1 — Unused Fields and Local Variables (9 messages)

**Key reviewed fields:**
- `AppointmentService.availabilityService`
- `AdmissionDoctorService.authorizationService`
- `LabReportService.orderRepository`
- `ORDER_NOT_FOUND_CODE`
- `OccupancyReportProvider` repositories
- `MfaService.accessContextService`
- Unused locals: `study`, `id`

### P1 — Resource Leak (1 message)

**Site:** `PostgresTestDatabase` and container/test infrastructure
**Approach:** Use try-with-resources, JUnit lifecycle teardown or an appropriate managed lifetime. Do not close a shared resource prematurely; confirm Testcontainers integration continues working.

### P3 — Deprecated API Usage (3 messages)

**Sites:** `HttpStatus.UNPROCESSABLE_ENTITY` and `StatusResultMatchers.isUnprocessableEntity()` in Spring Framework/Spring Boot 4.x compatibility context
**Approach:** Choose supported replacements where semantics (HTTP status 422) remain identical. If a replacement cannot be established or would change behavior, leave a justified documented exception rather than changing status codes.