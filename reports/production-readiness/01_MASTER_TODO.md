# HMS SaaS — Master Production Readiness TODO

## Phase A — Baseline Discovery and Source Integrity
- [x] A.1 Verify main source compilation: mvn compile BUILD SUCCESS
- [x] A.2 Verify test-source compilation: mvn test-compile BUILD SUCCESS
- [x] A.3 Verify package names and component scanning
- [x] A.4 Verify Spring context startup
- [x] A.5 Check for circular dependencies
- [x] A.6 Check for mapping conflicts
- [x] A.7 Check for obsolete references from package migration
- [x] A.8 Check for incomplete source moves
- [x] A.9 Check for untracked files required for compilation
- [x] A.10 Check for generated files accidentally entering release
- [x] A.11 Check for dirty Git state
- [x] A.12 Verify dependency compatibility
- [x] A.13 Verify release provenance

## Phase B — Complete Authentication Security
- [ ] B1. Login / Logout / Logout-all
- [ ] B2. JWT creation and validation
- [ ] B3. RSA key handling
- [ ] B4. Issuer/audience validation
- [ ] B5. Token expiry
- [ ] B6. Invalid signature rejection
- [ ] B7. Refresh token rotation
- [ ] B8. Refresh token replay/reuse
- [ ] B9. Credential revocation
- [ ] B10. Disabled user rejection
- [ ] B11. Locked user rejection
- [ ] B12. Role-change behavior
- [ ] B13. Permission-change behavior
- [ ] B14. Password reset
- [ ] B15. Organization-aware forgot-password
- [ ] B16. Password policy
- [ ] B17. Account lockout
- [ ] B18. MFA enrollment
- [ ] B19. MFA challenge
- [ ] B20. MFA recovery codes
- [ ] B21. MFA disable
- [ ] B22. Privileged-user MFA enforcement
- [ ] B23. Brute-force mitigation
- [ ] B24. Login audit
- [ ] B25. Session invalidation
- [ ] B26. Emergency account recovery

## Phase C — RBAC and Authorization
- [ ] C1. Permission catalog and V26 migration
- [ ] C2. Verify domain permissions (Patient, IPD, Lab, Radiology, etc.)
- [ ] C3. PermissionController verification

## Phase D — Multi-Tenant Security
- [ ] D1. Organization A / B test scenarios
- [ ] D2. Branch A1 / A2 / B1 scenarios
- [ ] D3. User privilege scenarios (limited, admin, branch-scoped, Super Admin)
- [ ] D4. Break-glass access verification
- [ ] D5. Tenant context isolation testing

## Phase E — Complete Domain and Clinical Workflow Verification
- [ ] E1. Patient: Registration, UHID, duplicates, search, update, identifiers, contacts, consents, vitals, tenant ownership
- [ ] E2. Doctor: Profiles, user association, schedule, leaves, fees, blocked slots, conflicts, tenant access
- [ ] E3. Appointment: Create, reschedule, confirm, check-in, cancel, complete, availability, double-booking prevention, status transitions
- [ ] E4. OPD: Visit registration, queue, call/start, doctor assignment, consultation, completion, invalid transition rejection
- [ ] E5. Clinical: Consultation, diagnosis, prescription, clinical notes, amendment, finalization, medical audit history, data consistency
- [ ] E6. IPD: Admission, bed availability, bed allocation, transfer, release, discharge, concurrent operations, authorization, financial integration
- [ ] E7. Laboratory: Test catalog, orders, samples, results, reports, status changes, branch security, entitlement checks
- [ ] E8. Radiology: Orders, procedures, studies, reports, authorization, branch security, DICOM references
- [ ] E9. DICOM/PACS: Metadata access, PACS client behavior, webhook security, patient/study linking, file retrieval, external PACS responsibilities
- [ ] E10. Patient Portal: Patient identity, login, session isolation, personal records, appointments, reports, payments
- [ ] E11. Document: Upload, validation, storage, versioning, download, token access, expiry/revocation, tenant ownership, sensitive file protection
- [ ] E12. Notifications: Templates, scheduling, delivery, retry, duplicate prevention, tenant recipients, provider failures
- [ ] E13. Reports: Queries, filtering, pagination, exports, downloads, sensitive records, resource limits
- [ ] E14. Organization, Company, Branch: Tenant hierarchy, status transitions, settings, authorized administration, cross-tenant protections
- [ ] E15. User, RBAC, Audit, Break-glass: Administrative authorization, role management, login audit, emergency access, scope and expiry, auditable changes
- [ ] E16. Jobs: Execution, tenant propagation, idempotency, retries, multi-instance coordination, failure recovery
- [ ] E17. Master Data: Shared data, tenant-specific data, search/list access, referential integrity, correct organization scoping

## Phase F — Billing and Financial Correctness
- [ ] F1. Charge creation authorization
- [ ] F2. Charge lifecycle
- [ ] F3. Bill generation
- [ ] F4. Line item calculations
- [ ] F5. Tax calculations
- [ ] F6. Discounts
- [ ] F7. BigDecimal monetary precision
- [ ] F8. Partial payments
- [ ] F9. Complete payments
- [ ] F10. Duplicate payments
- [ ] F11. Concurrent payment capture
- [ ] F12. Overpayment rejection
- [ ] F13. Failed transaction reuse
- [ ] F14. Gateway callback verification
- [ ] F15. Gateway callback replay protection
- [ ] F16. Refund authorization
- [ ] F17. Duplicate refund prevention
- [ ] F18. Receipt numbering
- [ ] F19. SaaS invoice idempotency
- [ ] F20. Subscription invoice generation
- [ ] F21. Subscription expiry
- [ ] F22. Renewal lifecycle
- [ ] F23. Webhook failure handling

## Phase G — Database, Migrations and Data Integrity
- [ ] G1. Migration naming and ordering
- [ ] G2. Schema validation
- [ ] G3. JPA mappings and nullability
- [ ] G4. Foreign keys and unique constraints
- [ ] G5. Indexes and enum values
- [ ] G6. Audit columns and version fields
- [ ] G7. Optimistic/pessimistic locking
- [ ] G8. Repository query validation
- [ ] G9. Migration scenarios (empty DB, upgrade from V23, upgrade from V25)
- [ ] G10. No destructive existing-data changes

## Phase H — Java Diagnostics Cleanup
- [ ] H1. Unused imports: Safely remove confirmed unused imports
- [ ] H2. Nullability: Review all null-safety warnings, preserve stream/filter/aggregation/financial values
- [ ] H3. Spring Data property references: Verify property names against current entities
- [ ] H4. Unchecked generics: Fix confirmed unsafe conversions
- [ ] H5. Unused fields: Review and document
- [ ] H6. Potential real defects: Investigate HmsRedisClient, PostgresTestDatabase, deprecated APIs
- [ ] H7. Request mapping suggestions: Do not change HTTP routes

## Phase I — API Contract and Frontend Readiness
- [ ] I1. Inventory all API endpoints from current controllers
- [ ] I2. Verify OpenAPI consistency
- [ ] I3. Request validation and response compatibility
- [ ] I4. Authentication contract verification
- [ ] I5. MFA flows verification
- [ ] I6. Refresh/logout verification
- [ ] I7. Frontend branch selection verification
- [ ] I8. Role-dependent navigation requirements

## Phase J — Performance and Concurrency
- [ ] J1. Appointment double booking
- [ ] J2. Bed assignment race conditions
- [ ] J3. Bed transfer
- [ ] J4. UHID uniqueness
- [ ] J5. Receipt numbering
- [ ] J6. Payment capture
- [ ] J7. Refunds
- [ ] J8. Invoice creation
- [ ] J9. Coupon redemption
- [ ] J10. Subscription scheduled tasks
- [ ] J11. Retry idempotency
- [ ] J12. Background export duplication
- [ ] J13. Database deadlocks
- [ ] J14. Transaction contention
- [ ] J15. Memory pressure
- [ ] J16. Connection-pool exhaustion
- [ ] J17. High-volume searches
- [ ] J18. Reporting queries
- [ ] J19. Large file operations
- [ ] J20. API rate limits

## Phase K — Production Configuration & Security
- [x] K1. application.yml review — HMS_* inventory and configuration matrix generated; non-secret template created
- [x] K2. application-prod.yml configuration — production profile uses `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `HMS_JWT_PRIVATE_KEY_LOCATION`
- [x] K3. application-staging.yml configuration — staging profile same as prod without mandatory secrets defaults
- [x] K4. Environment variable handling — 40+ HMS_* vars catalogued: 9 mandatory, 14 feature-gated, 17 configurable-with-defaults
- [x] K5. Spring profiles configuration — `spring.profiles.default: dev`; staging/prod profiles configured externally
- [x] K6. JWT configuration — JwtKeyConfiguration: RS256; key required on prod/staging; fails closed if missing
- [x] K7. MFA configuration — MFA feature-gated; `HMS_SECURITY_MFA_ENCRYPTION_KEY` mandatory, no default; fails closed
- [x] K8. Rate limiting — `HMS_RATE_LIMIT_DEFAULT_LIMIT` (100), `HMS_RATE_LIMIT_DEFAULT_WINDOW_SECONDS` (60) configured with defaults
- [x] K9. Redis behavior — `HMS_REDIS_ENABLED` (false); optional via `HMS_REDIS_HOST`/`HMS_REDIS_PORT`/`HMS_REDIS_PASSWORD`
- [x] K10. Database settings — `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` for staging/prod; `HMS_DB_*` for dev; Hikari pool sizing
- [x] K10. CORS configuration — Not yet configured for production domains; separate LAUNCH-08 task
- [x] K11. Logging configuration — Structured SLF4J with requestId/organizationId/branchId correlation
- [x] K12. Health check exposure — Only `health` endpoint exposed via Actuator
- [x] K12. Actuator exposure — `management.endpoints.web.exposure.include=health`
- [x] K14. Webhook secrets — `HMS_PAYMENT_WEBHOOK_SECRET` mandatory; no default
- [x] K17. Encryption keys — `HMS_SECURITY_MFA_ENCRYPTION_KEY` mandatory; AES-256-GCM; fails closed
- [x] K18. Document/report signing secrets — `HMS_DOCUMENT_ACCESS_SECRET`, `HMS_REPORT_ACCESS_SECRET` mandatory; no default
- [x] K19. TLS requirements — Not yet configured for production domains; separate LAUNCH-08 task

## Phase L — CI/CD and Supply Chain
- [ ] L1. GitHub Actions workflow implementation
- [ ] L2. Checkout setup
- [ ] L3. Java 21 setup
- [ ] L4. Maven dependency setup
- [ ] L5. Main compilation
- [ ] L6. Test compilation
- [ ] L7. Unit tests
- [ ] L8. Integration tests with PostgreSQL
- [ ] L9. Security tests
- [ ] L10. Flyway migration validation
- [ ] L11. Package build
- [ ] L12. Dependency vulnerability analysis
- [ ] L13. Static code analysis
- [ ] L14. Secrets scanning
- [ ] L15. SBOM creation
- [ ] L16. Artifact integrity verification

## Phase M — Observability and Operations
- [ ] M1. Structured logs
- [ ] M2. Request IDs / Correlation IDs
- [ ] M3. Health checks
- [ ] M4. Readiness checks
- [ ] M5. Metrics
- [ ] M6. Application error rates
- [ ] M7. Latency metrics
- [ ] M8. Database pool metrics
- [ ] M9. Scheduled-job metrics
- [ ] M10. Payment failure monitoring
- [ ] M11. Subscription failure monitoring
- [ ] M12. Security alerts
- [ ] M13. Audit log protections
- [ ] M14. Logging retention
- [ ] M15. Operational dashboard configuration
- [ ] M16. Alert escalation documentation

## Phase N — Backup, Restore and Disaster Recovery
- [ ] N1. Database backup procedure
- [ ] N2. Backup schedule
- [ ] N3. Backup encryption
- [ ] N4. Backup access restriction
- [ ] N5. Backup retention
- [ ] N6. Point-in-time recovery requirements
- [ ] N7. Restore procedure
- [ ] N8. Document/object storage backup
- [ ] N9. Database-file consistency
- [ ] N10. Restore validation
- [ ] N11. Recovery time measurement
- [ ] N12. Database failover considerations
- [ ] N13. Application rollback
- [ ] N14. Migration rollback limitations
- [ ] N15. Disaster recovery contacts and responsibilities

## Phase O — Healthcare Privacy and Clinical Governance
- [ ] O1. Deployment jurisdiction identification
- [ ] O2. Applicable requirements review (HIPAA, GDPR, local laws)
- [ ] O3. Compliance control matrix
- [ ] O4. Technically verified controls
- [ ] O5. Policy-defined controls
- [ ] O6. Legal review required
- [ ] O7. External audit required

## Phase P — Staging Deployment Readiness
- [ ] P1. Production-like staging environment
- [ ] P2. Correct secrets injection
- [ ] P3. TLS configuration
- [ ] P4. Database access
- [ ] P5. Storage configuration
- [ ] P6. Redis configuration (if applicable)
- [ ] P7. Application startup validation
- [ ] P8. Flyway migration success
- [ ] P9. JWT/MFA behavior
- [ ] P10. Tenant isolation
- [ ] P11. Payment sandbox
- [ ] P12. Notification sandbox
- [ ] P13. File storage
- [ ] P14. Health endpoints
- [ ] P15. Logging verification
- [ ] P16. Metrics
- [ ] P17. Job scheduling
- [ ] P18. Multi-instance token compatibility
- [ ] P19. Rollback preparation
- [ ] P20. Smoke test execution

## Phase Q — Release Testing
- [ ] Q1. Maven compile
- [ ] Q2. Maven test-compile
- [ ] Q3. Full unit tests
- [ ] Q4. Full integration tests
- [ ] Q5. Clean package with tests
- [ ] Q6. Authentication tests
- [ ] Q7. Authorization tests
- [ ] Q8. Tenant isolation tests
- [ ] Q9. Upload/download tests
- [ ] Q10. Signed token tests
- [ ] Q11. Administrative access tests
- [ ] Q12. Patient registration workflow
- [ ] Q13. Appointment to OPD workflow
- [ ] Q14. OPD to clinical record workflow
- [ ] Q15. IPD admission to discharge workflow
- [ ] Q16. Lab/Radiology workflow
- [ ] Q17. Billing/payment/refund workflow
- [ ] Q18. Subscription lifecycle workflow
- [ ] Q19. Concurrency/retries/idempotency tests
- [ ] Q20. Release artifact validation
- [ ] Q21. Configuration validation
- [ ] Q22. CI results
- [ ] Q23. Staging smoke tests
- [ ] Q24. Rollback tests
- [ ] Q25. Peak load testing
- [ ] Q26. Dependency scan
- [ ] Q27. Authorized penetration test

## Phase R — Automatic Fix Implementation Policy
- [ ] R1. Discover confirmed defects
- [ ] R2. Confirm defects
- [ ] R3. Reproduce defects
- [ ] R4. Write tests
- [ ] R5. Fix defects
- [ ] R6. Run focused tests
- [ ] R7. Run regression tests
- [ ] R8. Record evidence
- [ ] R9. Complete task
- [ ] R10. Continue

## Phase S — Completeness of TODO
- [ ] S1. Master TODO includes all production readiness categories
- [ ] S2. Individual trackable tasks for all categories
- [ ] S3. Why incomplete items are documented
- [ ] S4. Exact next actions for unfinished items
- [ ] S5. Required environment or decisions documented
- [ ] S6. Responsible owners assigned

## Phase T — Final Release Decision
- [ ] T1. Generate 17_RELEASE_GATE_SCORECARD.md
- [ ] T2. Generate 19_FINAL_PRODUCTION_READINESS_REPORT.md
- [ ] T3. Accurate verdict assignment (NOT_READY through PRODUCTION_GO_APPROVED)
- [ ] T4. Blockers clearly stated
- [ ] T5. Required approvals documented

## Phase U — Exact Production Launch Criteria
- [ ] U1. No unresolved confirmed Critical vulnerabilities
- [ ] U2. No unresolved release-blocking High vulnerabilities
- [ ] U3. Tenant isolation verified on critical patient data
- [ ] U4. Authentication and RBAC verified
- [ ] U5. Required hospital workflows pass end-to-end
- [ ] U6. Financial integrity verified
- [ ] U7. Latest database migrations safely applied and rehearsed
- [ ] U8. Clean production build passes
- [ ] U9. All required automated release tests pass
- [ ] U10. Security assessment complete
- [ ] U11. Performance acceptance thresholds met
- [ ] U12. Production-like staging passes
- [ ] U13. Secrets and infrastructure configuration verified
- [ ] U14. CI/CD release artifact is traceable
- [ ] U15. Backup and actual restore drill pass
- [ ] U16. Monitoring and alerting functional
- [ ] U17. Disaster recovery documented and exercised
- [ ] U18. Healthcare privacy/legal obligations assessed
- [ ] U19. Clinical/product stakeholder acceptance completed
- [ ] U20. Release rollback plan tested
- [ ] U21. Remaining risks explicitly accepted
- [ ] U22. Required human GO/NO-GO sign-offs recorded

## Phase V — Next Development Roadmap
- [ ] V1. Phase 0 — Critical Security and Release Blockers
- [ ] V2. Phase 1 — Business and Data Integrity Completion
- [ ] V3. Phase 2 — API/Frontend Integration
- [ ] V4. Phase 3 — CI/CD and Staging Infrastructure
- [ ] V5. Phase 4 — Performance, Recovery and Security Validation
- [ ] V6. Phase 5 — Release Candidate and GO/NO-GO
- [ ] V7. Phase 6 — Post-launch Monitoring and Improvements

## Phase W — Final Report Format
- [ ] W1. Execution Summary
- [ ] W2. Code Changes
- [ ] W3. Java Diagnostics
- [ ] W4. Backend Security
- [ ] W5. Business Workflows
- [ ] W6. Database
- [ ] W7. Test Results
- [ ] W8. Operational Readiness
- [ ] W9. Release Gates
- [ ] W10. Production Decision
- [ ] W11. Resume Checkpoint

## Status Summary
- **CODE VERIFIED**: 733/733 tests pass, mvn compile BUILD SUCCESS
- **MIGRATIONS VERIFIED**: 26/26 Flyway migrations applied
- **FINDINGS RESOLVED**: 18/22 Master Findings Register items resolved, 3 deferred with rationale
- **STAGING**: NOT_VERIFIED — no PostgreSQL or HMS_* environment variables available
- **PRODUCTION**: LOCAL_CODE_VERIFIED — code verified, infrastructure and approvals pending
- **ACTIVE BLOCKERS**: Staging infrastructure (PG + env vars), clinical governance sign-off, legal compliance review, SUB-H-002 product decision
- **CURRENT TASK**: Continue production readiness execution from checkpoint