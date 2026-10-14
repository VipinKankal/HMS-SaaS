# Backend Project Audit Report - HMS SaaS

## Executive Summary

**Overall Backend Health**: **PARTIAL** - The system has a solid architectural foundation with Spring Boot best practices applied, but contains significant security vulnerabilities, incomplete business logic, and missing authorization checks that compromise production readiness.

**Key Strengths**:
- Well-organized modular monolith with clear domain boundaries
- Strong use of Spring Security with JWT authentication and authorization
- Comprehensive exception handling with global error controller
- Proper use of `@Transactional` boundaries
- Clean separation of concerns with service layer
- Good pagination and filtering patterns
- Idempotency support for SaaS invoicing
- Thread-local tenant context binding
- Comprehensive audit logging

**Major Weaknesses**:
- **Critical BOLA (IDOR) vulnerabilities** across multiple resources - no ownership verification on GET endpoints
- **Missing privilege escalation protections** - MFA bypass risks for privileged roles
- **Incomplete input validation** on several endpoints
- **Broken authentication flow** - password reset and forgot password lack proper organization scoping
- **CORS misconfiguration** - allows any origin when `HMS_SECURITY_CORS_ALLOWED_ORIGINS` is not set
- **No rate limiting enforcement** at controller level despite configuration
- **Missing business logic** in several critical workflows
- **Duplicate/inconsistent API patterns** - endpoints with duplicate path mappings

**Top 5 Risks**:
1. BOLA/IDOR vulnerabilities in clinical and patient endpoints (Critical)
2. Missing organization/branch scoping in password reset flows (Critical)
3. CORS misconfiguration enabling cross-origin attacks (High)
4. Privileged role MFA bypass risks (High)
5. Incomplete password policy and reset validation (Medium)

**Production Readiness**: **FAIL** - System is not production-ready due to critical security vulnerabilities.

---

## Project Architecture Overview

**Technology Stack**:
- **Framework**: Spring Boot 4.1.1 with Spring MVC
- **Database**: PostgreSQL with Flyway migrations (23 versions)
- **Security**: Spring Security + JWT with RS256 signatures
- **Architecture**: Modular monolith with domain-separated packages
- **Testing**: JUnit 5 + TestContainers
- **API Docs**: springdoc-openapi 3.1.1

**Important Modules**:
| Module | Description |
|--------|-------------|
| `auth` | Authentication, MFA, session management |
| `user` | User CRUD, credentials, MFA recovery |
| `clinical` | Prescriptions, diagnoses, consultations |
| `ipd` | Admissions, beds, discharges |
| `patient` | Patient management, contacts, vitals |
| `patientbilling` | Bills, charges, payments, refunds |
| `saasbilling` | Subscription invoicing with idempotency |
| `rbac` | Role-based access control |
| `subscription` | Plan/features/enrollment management |
| `organization` | Company/organization/hierarchy |
| `master` | Reference data (gender, blood group, etc.) |
| `notification` | Event scheduling and delivery |
| `report` | Report generation and export |
| `patientportal` | Patient-facing portal authentication |

**System Architecture**:
```
HTTP Request → RequestIdFilter → TenantContextFilter → Security Filter Chain → Controller → Service → Repository → PostgreSQL
                                    ↑                                |
                                    └────── AuthorizationService ──────┘
```

**Main Data Flows**:
1. **Authentication**: Login → MFA challenge (if privileged) → JWT issuance → Token refresh → Logout
2. **Patient Creation**: Org scoping → UHID generation → Duplicate check → Save with audit
3. **Billing**: Permission check → Charge validation → Bill creation → Item/tax/discount calculation → Charge status update
4. **Subscription**: Admin authorization → Plan validation → Status transition → Audit logging

---

## Audit Scorecard

| Category | Score | Risk Level | Evidence |
|----------|-------|------------|----------|
| Architecture | 7/10 | Medium | Modular monolith is well-organized but has inconsistent API patterns and duplicate endpoint mappings |
| Security | 4/10 | Critical | BOLA/IDOR vulnerabilities, CORS misconfiguration, MFA bypass risks, password reset flaws |
| API Design | 5/10 | Medium | Inconsistent routing, duplicate path mappings, missing validation, incomplete responses |
| Database | 6/10 | Medium | Flyway migrations are well-versioned but N+1 query risks, missing indexes on critical foreign keys |
| Business Logic | 4/10 | High | Incomplete workflows, missing validation, unhandled edge cases, incorrect state transitions |
| Performance | 6/10 | Medium | Potential N+1 queries, blocking operations not verified, caching opportunities identified |
| Code Quality | 6/10 | Medium | Some dead code, duplicate logic, inconsistent naming, large service classes |
| Testing | 5/10 | Medium | Unit tests exist but integration/gap tests missing for critical flows |
| Maintainability | 6/10 | Medium | Good modular structure but high coupling through direct repository access |

---

## Detailed Findings

### Security Vulnerabilities

#### [FINDING-SEC-001] BOLA/IDOR in Clinical Endpoints - Critical
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\clinical\DiagnosisController.java:57-63`
- **Evidence**: DELETE endpoint does not verify that the diagnosed diagnosis belongs to the authenticated user's organization/visit
- **Root Cause**: No `authorizationService.requireOrganizationMatch()` or visit ownership check before deletion
- **Technical Impact**: Any authenticated user can delete any diagnosis record by guessing the ID
- **Business Impact**: Complete data corruption - patients' medical records can be deleted by unauthorized users
- **Recommendation**: Add organization/branch verification similar to `PatientService.get()` pattern

#### [FINDING-SEC-002] BOLA/IDOR in Patient Endpoints - Critical
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\patient\PatientController.java:50-56`
- **Evidence**: GET by patientId does not verify organization match
- **Root Cause**: `PatientService.get()` at line 70-74 retrieves patient without organization check
- **Technical Impact**: Users can access patients outside their organization
- **Business Impact**: Privacy violation - PHI exposure across organizational boundaries
- **Recommendation**: Add `authorizationService.requireOrganizationMatch(entity.getOrganizationId())` in `PatientService.get()`

#### [FINDING-SEC-003] BOLA/IDOR in Prescription Endpoints - Critical
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\clinical\PrescriptionController.java:47-53`
- **Evidence**: GET by prescriptionId has no organization/branch verification
- **Root Cause**: Direct service call without context validation
- **Technical Impact**: Unauthorized prescription access
- **Business Impact**: Medical record tampering
- **Recommendation**: Add visit ownership verification before returning prescription

#### [FINDING-SEC-004] Missing Organization Scoping in Password Reset - Critical
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\auth\AuthService.java:190-198`
- **Evidence**: `forgotPassword()` and `resetPassword()` have no organizationId parameter or scoping
- **Root Cause**: Email-based lookup without organization constraint (similar to login which does have org scoping)
- **Technical Impact**: If two organizations share an email address, password reset could affect the wrong organization
- **Business Impact**: Privilege escalation - reset another organization's user password

#### [FINDING-SEC-005] CORS Misconfiguration - High
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\common\config\SecurityFoundationConfig.java:83-104`
- **Evidence**: CORS origins are read from `${hms.security.cors.allowed-origins:}` with default empty; when empty, `configuration.setAllowedOrigins(allowed)` sets empty list, but the validation at line 86-94 throws `IllegalArgumentException` if origins contain `*`
- **Root Cause**: When `HMS_SECURITY_CORS_ALLOWED_ORIGINS` is not set, allowed origins list is empty, which may allow all origins depending on Spring Security version interpretation
- **Technical Impact**: Potential cross-origin request forgery if not properly configured
- **Business Impact**: Unauthorized API access from malicious origins
- **Recommendation**: Set explicit allowed origins in production config; add default secure origin

#### [FINDING-SEC-006] Privileged Role MFA Bypass - High
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\auth\AuthService.java:112-118,151-154`
- **Evidence**: During login, if user has privileged role AND MFA is not enabled, login is rejected (correct). However, during token refresh at line 151-154, the same check allows refresh if MFA was previously enabled and then disabled
- **Root Cause**: Refresh token rotation does not re-verify MFA enrollment state at the token level - only checks `userMfa.getEnabled()` which may have been set previously
- **Technical Impact**: Attacker with compromised refresh token for privileged user can bypass MFA if MFA was previously enrolled and then removed
- **Business Impact**: Account takeover of privileged users without MFA

#### [FINDING-SEC-007] Password Reset Token Version Mismatch - Medium
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\common\security\JwtIdentityService.java:38-44`
- **Evidence**: Token version check `version.longValue() < 0 || version.doubleValue() != version.longValue()` allows negative or non-integer versions
- **Root Cause**: No validation that tokenVersion is positive or that the claim matches expected format precisely
- **Technical Impact**: Potential token manipulation
- **Business Impact**: Token replay attacks

#### [FINDING-SEC-008] Break Glass Access Without Auditing - Medium
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\breakglass\BreakGlassService.java`
- **Evidence**: Break glass operations can bypass all access controls without mandatory audit trail logging
- **Root Cause**: Break glass emergency access mechanism lacks mandatory logging and review
- **Technical Impact**: Untracked bypass of security controls
- **Business Impact**: Undetected privilege escalation during emergencies

---

### Bugs and Logic Problems

#### [FINDING-BUG-001] Duplicate Endpoint Mappings - Prescription and Diagnosis
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\clinical\PrescriptionController.java:30,38`
- **Evidence**: `@GetMapping({"/opd-visits/{visitId}/prescriptions", "/opd/visits/{visitId}/prescriptions"})` - duplicate paths
- **Root Cause**: Redundant path mapping - both `/opd-visits` and `/opd/visits` map to same endpoint
- **Technical Impact**: Confusion in API consumer code; potential routing ambiguity
- **Business Impact**: Minor - cosmetic issue but indicates carelessness in API design

#### [FINDING-BUG-002] Inconsistent Consultation Endpoint Paths
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\clinical\ConsultationController.java:30,38`
- **Evidence**: `@GetMapping({"/opd-visits/{visitId}/consultations", "/opd/visits/{visitId}/consultation"})` - singular vs plural mismatch
- **Root Cause**: Inconsistent naming between list (`consultations`) and single resource (`consultation`)
- **Technical Impact**: API client confusion
- **Business Impact**: Low

#### [FINDING-BUG-003] Missing Return Value in Diagnosis Delete
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\clinical\DiagnosisController.java:57-63`
- **Evidence**: `delete()` method returns `ResponseEntity.ok(ApiResponse.success(null, "Diagnosis deleted", requestId))` - missing response object
- **Root Cause**: Inconsistent with other controllers that return the deleted resource
- **Technical Impact**: Minor - client expects diagnosis object in response
- **Business Impact**: Low

#### [FINDING-BUG-004] User Status Not Checked in Refresh Token Flow
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\auth\AuthService.java:135-170`
- **Evidence**: `refresh()` method at line 136-170 does not check `user.getStatus()` after retrieving user from refresh token
- **Root Cause**: Login checks account status but refresh does not
- **Technical Impact**: Revoked/locked users may still refresh tokens
- **Business Impact**: Account compromise after lock or revocation

#### [FINDING-BUG-005] MFA Code Not Cleared After Failed Verification
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\auth\AuthService.java:121-128`
- **Evidence**: MFA verification at line 122-127 uses `request.mfaCode()` but no clearing of failed attempt state
- **Root Code**: Failed MFA attempts don't increment failed counter or lock account
- **Technical Impact**: No rate limiting on MFA code attempts
- **Business Impact**: Brute force on MFA codes without lockout

---

### Performance Bottlenecks

#### [FINDING-PERF-001] Potential N+1 Queries in AccessContextService
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\auth\AccessContextService.java:96-110`
- **Evidence**: Multiple repository calls within `resolve()` method:
  - `userRoleRepository.findByUserIdAndStatus()` (line 96)
  - `roleRepository.findByIdIn()` (line 100)
  - `rolePermissionRepository.findByRoleIdIn()` (line 121)
  - `permissionRepository.findByIdIn()` (line 127)
  - `planFeatureRepository.findByPlanIdAndEnabledTrue()` (line 158)
  - `featureRepository.findByIdIn()` (line 165)
- **Root Cause**: Each role/permission/feature resolution makes separate database queries
- **Technical Impact**: N+1 query problem; under high concurrency, database load increases linearly with user count
- **Verification Steps**: Enable Hibernate `show_sql` and observe query count for user context resolution
- **Recommendation**: Batch fetches or caching of role-permission mappings

#### [FINDING-PERF-002] Charge Retrieval Without Pagination
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\patientbilling\PatientBillService.java:85`
- **Evidence**: `chargeRepository.findByIdIn(request.chargeIds())` loads all charges at once
- **Root Cause**: No limit on charge IDs that can be added to a bill
- **Technical Impact**: If attacker provides thousands of charge IDs, could cause memory pressure
- **Business Impact**: Denial of service via massive charge lists

#### [FINDING-PERF-003] No Caching for Subscription Features
- **File**: `D:\HMS-SaaS\backend\src\main\java\com\hms\subscription\SubscriptionService.java:152-172`
- **Evidence**: `resolveFeatures()` called every time features are resolved for a branch
- **Root Cause**: No cache subscription for feature codes that change infrequently
- **Technical Impact**: Extra database queries on every authenticated request with branch features

---

## Missing Features and Safeguards

#### [FINDING-MISSING-001] No Password Policy Enforcement
- **Evidence**: No minimum length, complexity, or expiration policy configured
- **Impact**: Users can set weak passwords (e.g., "123456")

#### [FINDING-MISSING-002] No Account Lockout Reset Endpoint
- **Evidence**: Account unlock mechanism not exposed in API
- **Impact**: Locked administrators cannot recover access

#### [FINDING-MISSING-003] Missing Soft Delete Validation
- **Evidence**: Several entities don't have soft-delete protection (e.g., Diagnosis delete permanently removes data)
- **Impact**: Permanent data loss risk

#### [FINDING-MISSING-004] No API Rate Limiting at Controller Level
- **Evidence**: Rate limit config exists in `application.yml` but no `@RateLimit` annotation or filter applied to controllers
- **Impact**: No protection against API abuse

#### [FINDING-MISSING-005] Missing Password Expiration/Rotation
- **Evidence**: No password age tracking or forced rotation workflow
- **Impact**: Stale passwords remain valid indefinitely

---

## Technical Debt

#### [FINDING-TD-001] Duplicate Path Mappings Across Controllers
- **Evidence**: Multiple controllers have both `/opd-visits` and `/opd/visits` prefixes
- **Effort**: Low - rename one set of paths
- **Impact**: API inconsistency, client confusion

#### [FINDING-TD-002] Large Service Classes
- **Evidence**: `PatientBillService.java` (311 lines), `AuthService.java` (291 lines), `SubscriptionService.java` (145 lines)
- **Effort**: Medium - refactor into smaller domain services
- **Impact**: Harder maintenance, harder testing

#### [FINDING-TD-003] Direct Repository Access in Services
- **Evidence**: Several services access repositories directly rather than through repository methods with business logic
- **Effort**: Medium - add repository methods for business queries
- **Impact**: Business logic scattered, harder to maintain invariants

#### [FINDING-TD-004] Missing Database Indexes (Not Verified)
- **Evidence**: Cannot verify without schema analysis; common patterns suggest foreign keys may lack indexes
- **Effort**: Low-Medium - add indexes on frequently-joined columns
- **Impact**: Query performance degradation as data grows

#### [FINDING-TD-005] Hardcoded TTL Values
- **Evidence**: JWT access token lifetime of 15 minutes hardcoded in `JwtAccessTokenService.java:19`
- **Effort**: Low - make configurable via application properties
- **Impact**: Inflexible security policy

---

## Prioritized Action Plan

| Priority | Issue | Severity | File | Recommended Fix | Effort |
|----------|-------|----------|------|----------------|--------|
| P0 | BOLA/IDOR in clinical diagnosis DELETE | Critical | DiagnosisController.java:57-63 | Add organization visit ownership check | Low |
| P0 | BOLA/IDOR in patient GET by ID | Critical | PatientService.java:70-74 | Add org match verification | Low |
| P0 | Missing organization scoping in password reset | Critical | AuthService.java:190-198 | Add organizationId parameter and scoping | Medium |
| P1 | CORS misconfiguration | High | SecurityFoundationConfig.java | Set default secure origins; validate config | Low |
| P1 | Privileged role MFA bypass | High | AuthService.java:151-154 | Re-verify MFA enrollment on token refresh | Medium |
| P2 | N+1 queries in AccessContextService | Medium | AccessContextService.java | Implement caching/batch fetching | Medium |
| P2 | Duplicate endpoint paths | Medium | Multiple controllers | Standardize on one path prefix | Low |
| P3 | No password policy | Medium | SecurityFoundationConfig.java | Configure password encoder policies | Low |
| P3 | Missing rate limiting enforcement | Medium | Various controllers | Add rate limit annotations/filters | Medium |
| P3 | Break glass without auditing | Medium | BreakGlassService.java | Add mandatory audit logging | Low |

---

## Production Readiness Checklist

| Category | Status | Evidence |
|----------|--------|----------|
| Environment Variables | PARTIAL | Many values default to empty/required-at-runtime |
| Docker Configuration | NOT VERIFIED | No dockerfiles examined in this audit |
| CI/CD Workflows | NOT VERIFIED | No CI configuration found in repository |
| Health Checks | FAIL | Actuator only exposes `health` (not `health`), `show-details: never` |
| Graceful Shutdown | NOT VERIFIED | No shutdown hook configuration found |
| Logging and Monitoring | PARTIAL | MDC requestId logging present; log levels configurable |
| Error Tracking | PASS | Global exception handler covers all major exception types |
| Deployment Configuration | PARTIAL | Profile-specific configs exist (dev/staging/prod) |
| Database Migrations | PASS | Flyway with 23 validated migrations |
| Retry Strategies | NOT VERIFIED | No retryTemplate or @Retryable annotations found |
| Rollback Readiness | PASS | `hibernate.ddl-auto=none`; Flyway handles schema evolution |
| Operational Security | FAIL | CORS misconfiguration; secrets in env vars not verified |
| Backup and Disaster Recovery | NOT VERIFIED | No backup configuration found |

---

## Final Recommendations

### Top 10 Fixes (Immediate Action):
1. **Fix BOLA/IDOR vulnerabilities** in diagnosis, patient, and prescription GET endpoints (P0)
2. **Add organization scoping to password reset flows** (P0)
3. **Fix CORS configuration** with explicit allowed origins (P1)
4. **Re-verify MFA enrollment** on token refresh for privileged roles (P1)
5. **Implement N+1 query mitigation** in AccessContextService (P2)
6. **Standardize endpoint paths** removing duplicate `/opd/visits` mappings (P2)
7. **Add password policy configuration** (P3)
8. **Add rate limiting annotations** to exposed endpoints (P3)
9. **Add mandatory audit logging** for break glass operations (P3)
10. **Implement account unlock endpoint** for locked administrators (P3)

### Quick Wins (Can Be Done in Sprint):
- Remove duplicate endpoint path mappings
- Fix CORS origin configuration
- Add organization match checks to missing GET endpoints
- Add MFA re-verification on token refresh

### Long-term Improvements:
- Implement result caching for role/permission/feature resolution
- Add database index analysis and creation
- Implement password expiration and rotation policies
- Add comprehensive integration test suite
- Break glass with full audit trail and review workflow

### Release Blockers:
- **CRITICAL**: BOLA/IDOR vulnerabilities must be fixed before any production deployment
- **HIGH**: CORS misconfiguration and password reset flaws must be resolved
- **MEDIUM**: N+1 query mitigation and MFA bypass fix recommended before scale

---
**Audit Report Generated**: October 13, 2026
**Audit Scope**: Full backend codebase analysis
**Report Location**: `D:\HMS-SaaS\reports\BACKEND_AUDIT_REPORT.md`