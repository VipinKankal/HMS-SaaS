# HMS SaaS — Java 1102 Diagnostics TODO

## Phase H — Java Diagnostics Cleanup (From 1,102 Messages)

### H1. Unused imports: Safely remove confirmed unused imports
- [ ] Batch-by-batch removal by module, compile/test-compile after each batch
- [ ] Verify unused-import reports are not false positives due to unresolved classes
- [ ] Preserve imports needed by annotations, static assertions, Mockito matchers, generated code, package-info, reflection or conditional compilation
- [ ] Target: Remove all genuinely unused imports in `src/main/java` and `src/test/java`

### H2. Nullability: Review all null-safety warnings, preserve stream/filter/aggregation/financial values
- [ ] Inspect all method references (Function<T,R>, BiFunction, Comparator, Spring Data's nullness annotations, ThrowingExtractor)
- [ ] Look especially at HmsRedisClient or the actual site where `failure` may be null
- [ ] Correct null handling where business semantics are clear
- [ ] Add validation/defaults/guard clauses where justified, test null/empty/exception paths
- [ ] Preserve API contracts; do not blindly add Objects.requireNonNull() or @SuppressWarnings("null") simply to silence a warning
- [ ] Avoid nullable-to-nonnull casts without proof

### H3. Spring Data property references: Verify property names against current entities
- [ ] Validate Spring Data method names, Sort.by/PageRequest field names and @Query paths against real properties
- [ ] Prefer type-safe metamodel or constants when already adopted by the project and practical
- [ ] String property names can be legitimate; do not mass-refactor them to satisfy an advisory tool or change API sorting/filtering behavior
- [ ] For each property warning, verify it is either valid/approved by tests or fix an actual invalid property
- [ ] Categorize SAFE_TO_RETAIN separately from FIXED

### H4. Unchecked generics: Fix confirmed unsafe conversions
- [ ] Check raw Map and Mockito ArgumentCaptor<List<PatientBillItem>>, ArgumentCaptor<List<PatientTaxRecord>>, ArgumentCaptor<List<SaasTaxRecord>>, ArgumentCaptor<Iterable<RecoveryCode>>
- [ ] Prefer typed signatures or narrowly checked helpers
- [ ] An unavoidable type-erasure boundary may have a justified localized suppression with a regression test and explicit documentation, never broad file/class-level suppression

### H5. Unused fields: Review and document
- [ ] Review: AppointmentService.availabilityService, AdmissionDoctorService.authorizationService, LabReportService.orderRepository and ORDER_NOT_FOUND_CODE
- [ ] Review: OccupancyReportProvider repositories, MfaService.accessContextService, unused locals study and id
- [ ] Check whether a field is an intended security, validation, availability or billing dependency
- [ ] Remove only truly unused state and repair constructor injection/tests
- [ ] If its absence indicates a missing check, restore intended behavior instead of deleting the dependency
- [ ] Test relevant workflows

### H6. Potential real defects: Investigate HmsRedisClient, PostgresTestDatabase, deprecated APIs
- [ ] HmsRedisClient null-safety
- [ ] PostgresTestDatabase resource leak
- [ ] deprecated API usage (HttpStatus.UNPROCESSABLE_ENTITY, StatusResultMatchers.isUnprocessableEntity())

### H7. Request mapping suggestions: Do not change HTTP routes
- [ ] Do not change controller-level @RequestMapping if it would affect routes, security matchers, OpenAPI paths or test behavior
- [ ] Only refactor when verified route-identical with regression tests
- [ ] Otherwise document INFORMATIONAL_SAFE_TO_RETAIN

## Phase U — Production Launch Criteria Checklist Items Related to Java Diagnostics
- [ ] U8. Clean production build passes
- [ ] U9. All required automated release tests pass
- [ ] Verify no production data touched, security weakened, API paths changed unexpectedly or Flyway migration checksums rewritten