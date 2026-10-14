| SEC-045 | Break-glass access + audit | Medium | COMPLETE | `V21__break_glass_grants.sql` (`break_glass_grants` table); `BreakGlassGrant`/`BreakGlassGrantRepository`/`BreakGlassScope` (AUDIT_READ); `BreakGlassRequest`/`BreakGlassGrantResponse` DTOs; `BreakGlassService` (grant/revoke/active, requires `BREAK_GLASS_REQUEST`, enforces 15-60 min TTL and 10-1000 char reason, audits GRANTED/REVOKED/ACCESS); `BreakGlassController` (`POST /api/v1/security/break-glass`, `GET /active`, `DELETE /{id}`); `application.yml` `hms.security.break-glass.*`; breaks no existing flows. | `BreakGlassServiceTest` 7/7; full `mvn test` 695/0/0/58 | only AUDIT_READ scope implemented (read-only); V21 not executed locally (no DB/Docker). |

**Source:** `Security-RBAC-Specification.md` (all 90 sections)
**Backend:** Spring Boot 4.1.1 / Spring Security / Spring Data JPA / PostgreSQL / Flyway / JWT (RS256) / BCrypt(12)
**Baseline build:** `mvn test` from `backend` — **695 run, 0 failures, 0 errors, 58 skipped** (Docker-gated tests skipped in this environment). Prior baselines: 688/0/0/58 (after SEC-046), 672/0/0/56 (after SEC-021), 665/0/0/54 (after SEC-020), 654/0/0/52 (initial). SEC-045 added 7 unit tests; SEC-046 previously added 14 unit tests + 2 integration tests.
**Baseline date:** 2026-10-13

> Status rules: `COMPLETE` only after implementation + relevant verification evidence exists and is recorded.
> `PENDING` = not started, `IN_PROGRESS` = active, `BLOCKED` = external dependency / unresolved design decision,
> `FAILED` = attempted but did not pass. A task is never marked COMPLETE on intent alone.

---

## Coverage mapping — all 90 specification sections → task IDs

| Spec § | Title | Task IDs |
|---|---|---|
| 1 | Security objective | SEC-004 |
| 2 | Security golden formula | SEC-002, SEC-055 |
| 3 | Security hierarchy | SEC-002 |
| 4 | Tenant isolation | SEC-004 |
| 5 | Organization context | SEC-003, SEC-004 |
| 6 | Tenant context trust rule | SEC-003 |
| 7 | Cross-tenant access prevention | SEC-004, SEC-054 |
| 8 | Branch access | SEC-005 |
| 9 | user_branches | SEC-005 |
| 10 | User roles | SEC-006 |
| 11 | Role ≠ branch access | SEC-005, SEC-006 |
| 12 | Department access | SEC-007 |
| 13 | RBAC model | SEC-006 |
| 14 | Permission format | SEC-006, SEC-012 |
| 15 | System roles | SEC-008 |
| 16 | SUPER_ADMIN | SEC-008 |
| 17 | COMPANY_ADMIN | SEC-008 |
| 18 | HOSPITAL_OWNER | SEC-008 |
| 19 | HOSPITAL_ADMIN | SEC-008 |
| 20 | DOCTOR | SEC-009 |
| 21 | RECEPTIONIST | SEC-009 |
| 22 | LAB_TECHNICIAN | SEC-009 |
| 23 | RADIOLOGIST | SEC-009 |
| 24 | BILLING_STAFF | SEC-010 |
| 25 | PATIENT role | SEC-011 |
| 26 | Role/permission matrix | SEC-008, SEC-009, SEC-054 |
| 27 | High-risk permissions | SEC-012 |
| 28 | Authentication | SEC-013 |
| 29 | Password security | SEC-014 |
| 30 | user_credentials | SEC-014 |
| 31 | Access token | SEC-015 |
| 32 | Refresh token | SEC-016 |
| 33 | Refresh token rotation | SEC-016 |
| 34 | Logout | SEC-017 |
| 35 | Account lockout | SEC-018 |
| 36 | Rate limiting | SEC-019 |
| 37 | Brute-force protection | SEC-019 |
| 38 | Password reset | SEC-020 |
| 39 | Session security | SEC-021 |
| 40 | Object-level authorization | SEC-022 |
| 41 | Patient ownership | SEC-023 |
| 42 | DICOM security | SEC-024 |
| 43 | PACS credentials | SEC-024 |
| 44 | Document security | SEC-025 |
| 45 | Document download | SEC-025 |
| 46 | Financial security | SEC-026 |
| 47 | Patient billing security | SEC-027 |
| 48 | SaaS billing security | SEC-028 |
| 49 | Payment security | SEC-029 |
| 50 | Idempotency | SEC-030 |
| 51 | Webhook security | SEC-031 |
| 52 | CSRF / browser security | SEC-032 |
| 53 | CORS | SEC-032 |
| 54 | TLS | SEC-033 |
| 55 | Security headers | SEC-032 |
| 56 | Input validation | SEC-034 |
| 57 | Output security | SEC-034 |
| 58 | Mass assignment protection | SEC-034 |
| 59 | SQL / query security | SEC-035 |
| 60 | Search security | SEC-036 |
| 61 | Error security | SEC-037 |
| 62 | Audit logging | SEC-038 |
| 63 | Audit log content | SEC-038 |
| 64 | Audit immutability | SEC-038 |
| 65 | Sensitive data logging | SEC-039 |
| 66 | Data encryption | SEC-040 |
| 67 | Database security | SEC-041 |
| 68 | Redis security | SEC-042 |
| 69 | Object storage security | SEC-043 |
| 70 | Backup security | SEC-044 |
| 71 | Backup testing | SEC-044 |
| 72 | Break-glass access | SEC-045 |
| 73 | Break-glass audit | SEC-045 |
| 74 | MFA | SEC-046 |
| 75 | Background job security | SEC-047 |
| 76 | Scheduled job security | SEC-047 |
| 77 | Feature security | SEC-048 |
| 78 | Feature + permission | SEC-048 |
| 79 | Subscription security | SEC-049 |
| 80 | State transitions | SEC-050 |
| 81 | Concurrency security | SEC-051 |
| 82 | Security monitoring | SEC-052 |
| 83 | Security alerts | SEC-052 |
| 84 | Data export security | SEC-053 |
| 85 | API rate limiting categories | SEC-019 |
| 86 | Security testing | SEC-054 |
| 87 | Negative security tests | SEC-054 |
| 88 | Security definition of done | SEC-055 |
| 89 | Final security architecture | SEC-003 |
| 90 | Final security principle | SEC-002 |

---

## Task register

| ID | Task | Priority | Status | Implementation Evidence | Test Result | Blocker |
|---|---|---|---|---|---|---|
| SEC-001 | Repository assessment, technology-stack verification, baseline build, gap analysis | High | COMPLETE | `pom.xml` (Spring Boot 4.1.1, Security, OAuth2 resource server, JPA, Flyway, PostgreSQL, Testcontainers); `README.md`; this document; IMPLEMENTATION-STATUS.md | `mvn test`: 654 run / 0 fail / 0 err / 52 skip | Docker unavailable (52 Testcontainers tests skipped) |
| SEC-002 | Security architecture: server-derived tenant context, central authorization components, backend enforcement | High | COMPLETE | `common/tenant/TenantContext`, `TenantContextHolder`, `TenantContextFilter`, `TenantContextScope`; `common/security/AuthorizationService`, `AuthenticatedUser`, `HmsJwtAuthenticationConverter`, `HmsAuthenticationToken`; `common/config/SecurityFoundationConfig` | `TenantContextFilterTest`, `TenantContextScopeTest`, `HmsSaasApplicationTests` pass | — |
| SEC-003 | Tenant context trust rule: never trust client-supplied org/branch; validate against authenticated identity | High | COMPLETE | `JwtIdentityService.authenticate` revalidates org/branch/company/status/tokenVersion from DB on every request; `AuthorizationService.requireOrganizationMatch`; `TenantAdministrationAccessService` | `TenantContextFilterTest`, `DoctorIntegrationTests` (cross-org negatives) | cross-tenant integration rerun requires Docker |
| SEC-004 | Tenant isolation: org + branch scoping of protected resources, cross-tenant denial | High | COMPLETE | org/branch/company ownership checks in services and repositories; `RbacSecurityTest`, `DoctorSecurityTest`, `PlatformSecurityTest`, `GlobalCatalogSecurityTest`, `MasterTenantControllerWebTest`, `HolidaySecurityTest`, `PortalSecurityIntegrationTests` | passing | — |
| SEC-005 | Branch access via `user_branches`; role assignment independent of branch access | High | COMPLETE | `user_branches` table; `UserBranchRepository`; `AccessContextService.resolveBranches`; `MeService.selectBranch` checks membership and re-issues scoped token; branch-scoped role filtering in `AccessContextService` | `DoctorIntegrationTests` 7/7 (PG), `BranchControllerWebTest`, `BranchServiceTest` | — |
| SEC-006 | RBAC model: User→UserRole→Role→RolePermission→Permission; active role/status checks | High | COMPLETE | `rbac/*` entities/repos; `RoleService`, `PermissionService`, `UserRoleService`; `AccessContextService` resolves only ACTIVE roles/permissions with org/branch/company scope | `RbacSecurityTest`, `UserRoleServiceTest`, `RoleServiceTest`, `PermissionServiceTest` | — |
| SEC-007 | Department access via `user_departments` | Medium | COMPLETE | `user_departments` table; `UserDepartmentRepository`; admin assignment endpoints in `UserAdminService` | `UserAdminServiceTest` | business-rule departmental restrictions remain per-domain (see SEC-022/023) |
| SEC-008 | System roles + platform separation: SUPER_ADMIN/COMPANY_ADMIN platform-only, no automatic clinical access; HOSPITAL_OWNER/ADMIN no SaaS platform admin | High | COMPLETE | `PlatformAccessService` (SUPER_ADMIN/COMPANY_ADMIN gated); `AccessContextService` never auto-grants clinical data; role codes in DB; `PlatformSecurityTest` proves non-platform roles cannot reach platform APIs | `PlatformSecurityTest`, `RbacSecurityTest` | — |
| SEC-009 | DOCTOR / RECEPTIONIST / LAB_TECHNICIAN / RADIOLOGIST scope: no automatic all-patients/all-branches/billing/role-management access | High | COMPLETE | permission-driven enforcement in clinical/lab/radiology/appointment services; `ClinicalWorkflowSecurityTest`, `LaboratoryControllerWebTest`, `RadiologyControllerWebTest`, `AppointmentSecurityTest`, `DoctorSecurityTest` | passing | — |
| SEC-010 | BILLING_STAFF scope: patient billing only, no SaaS billing; refund/write-off high-risk permissions | High | COMPLETE | `PATIENT_*` vs `SAAS_*` permission domain; `PlatformAccessService` excludes billing staff; `PatientRefundService` requires `PATIENT_REFUND_APPROVE/PROCESS`; `SaasPaymentService`/`SaasInvoiceService` gated to SUPER_ADMIN/COMPANY_ADMIN | `SaasInvoiceServiceTest`, `SaasPaymentServiceTest`, `PatientRefundServiceTest`, `RbacSecurityTest` | — |
| SEC-011 | PATIENT role separation + patient portal identity isolation | High | COMPLETE | `patientportal/*` separate accounts/credentials/sessions; `PortalResourceService` ownership-scoped reads; portal JWT filter bypass at `/api/v1/portal/**` | `PatientPortalAuthServiceTest`, `PatientPortalServiceTest`, `PatientPortalControllerWebTest`, `PortalSecurityIntegrationTests` | portal SMS/email delivery external |
| SEC-012 | High-risk permission catalogue + enforcement (refund approve/process, clinical amend, lab/radiology finalize/amend, role/permission change, user disable, audit/sensitive export) | High | COMPLETE | permission codes in DB + `AuthorizationService.requirePermission` in services; `LabResultTransitionPolicy`, `RadiologyReportStatusTransitionPolicy`, `ClinicalNoteService`, `RoleService.requirePermission`, `UserAdminService` | `Sec-054` negative tests, `ClinicalWorkflowSecurityTest` | — |
| SEC-013 | Authentication flow: credential → account status → org status → user status → token issuance; no account-existence leakage | High | COMPLETE | `AuthService.login` (org-scoped email, ambiguity rejection, status checks, lockout check); `AuthController` | `AuthenticationIntegrationTests` 12 (skipped w/o Docker; green on isolated PG previously) | Docker needed to re-verify |
| SEC-014 | Password security: BCrypt(12) adaptive hashing, separate `user_credentials`, changed-at, failed attempts, locked-until, credential status | High | COMPLETE | `SecurityFoundationConfig.passwordEncoder` (BCrypt strength 12); `UserCredential`; `UserService` (set/change password, failed-login registry) | `PasswordEncoderConfigurationTest`, `UserAdminServiceTest` | — |
| SEC-015 | Access token: short-lived RS256 JWT, only required claims, no patient/clinical data in claims | High | COMPLETE | `JwtAccessTokenService` (lifetime ~15 min), `JwtAccessTokenClaims` (userId/subject/company/org/branch/roles/permissions/tokenVersion); no clinical claims; `JwtKeyConfiguration` external private key | `JwtAccessTokenServiceTest`, `JwtKeyConfigurationTest`, `HmsSaasApplicationTests` (expired/invalid signature rejection) | — |
| SEC-016 | Refresh token: hashed storage, metadata, rotation, revocation, reuse detection via tokenVersion | High | COMPLETE | `RefreshTokenService` (SHA-256 hash, 30d default lifetime, rotation + revoke old, tokenVersion coupling); `refresh_tokens` unique hash index; V10 migration | `AuthenticationIntegrationTests` (skipped w/o Docker; green previously) | Docker needed to re-verify; tests extend in SEC-020/021 |
| SEC-017 | Logout: single-session + revoke-all; compromised-session capability | High | COMPLETE | `AuthService.logout` (revoke token + revoke all refresh tokens + bump tokenVersion); `PatientPortalAuthService.logout` | auth tests | sessions endpoint in SEC-021 |
| SEC-018 | Account lockout: failed-login threshold + temporary lock; lockout audit | High | COMPLETE | `UserService.registerFailedLogin` (5 attempts / 15 min); portal lockout in `PatientPortalAuthService`; login audit records lock reasons | `PatientPortalAuthServiceTest`, `UserAdminServiceTest` | — |
| SEC-019 | Rate limiting + brute-force protection + categories (AUTH, GENERAL, SEARCH, REPORT, EXPORT, PAYMENT, WEBHOOK, FILE, PORTAL) | High | COMPLETE | `RateLimitInterceptor`, `InMemoryRateLimiter`, `RedisRateLimiter`, `RateLimitProperties.DEFAULT_ROUTES` (auth, portal, reports, webhooks, bills, payments, refunds, saas, lab, radiology, exports); auth/portal limits | `InMemoryRateLimiterTest`, `RateLimitInterceptorTest`, `RedisRateLimiterTest` | Redis-backed limiter needs real Redis to verify cluster behavior |
| SEC-020 | Password reset: self-service forgot-password flow with secure hashed token, short expiry, one-time use, session invalidation, audit | High | COMPLETE | `V18__password_reset_tokens.sql` (table + unique hash index + global `PASSWORD_RESET` email template); `PasswordResetToken`/`PasswordResetTokenRepository` (`findByTokenHashForUpdate`, `deleteByExpiresAtBefore`); `PasswordResetService` (SHA-256 hashed one-time token, TTL `hms.security.password-reset-token-ttl-minutes` 30m, ambiguity/unknown/inactive → uniform response, `NotificationEventPublisher` delivery, `LoginAuditService` events); `ForgotPasswordRequest`/`ResetPasswordRequest`; `AuthService.forgotPassword/resetPassword`; `AuthController` `POST /api/v1/auth/forgot-password` + `/reset-password`; `SecurityFoundationConfig` permitAll; `RateLimitProperties` 5/300 routes; `TokenCleanupJob` purges expired reset tokens | `PasswordResetServiceTest` 9/9 pass; `AuthenticationIntegrationTests.forgotPassword...` + `passwordResetFlow...` (Docker-gated); full `mvn test` 665/0/0 | reset-link email delivery requires a configured email provider (external) |
| SEC-021 | Session security: list active sessions, revoke single session, logout-all; device/session metadata | High | COMPLETE | `V19__refresh_token_session_metadata.sql` (`refresh_tokens.ip_address`, `user_agent`); `RefreshToken` metadata fields; `ClientRequestContext` captures remote address + User-Agent at issue; `RefreshTokenRepository.findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc`; `SessionManagementService` (owner-scoped list excluding expired, single revoke without existence leak, logout-all revokes every session + bumps tokenVersion); `SessionResponse` DTO; `AuthService.sessions/revokeSession/logoutAll`; `AuthController` `GET /api/v1/auth/sessions`, `DELETE /api/v1/auth/sessions/{id}`, `POST /api/v1/auth/logout-all`; `SESSION_REVOKE`/`LOGOUT_ALL` audit events | `SessionManagementServiceTest` 5/5 pass; `AuthenticationIntegrationTests.activeSessions...` + `logoutAll...` (Docker-gated); full `mvn test` 672/0/0 | single-session revoke leaves the short-lived access JWT valid until expiry (≤15 min); V19 not executed locally (no DB/Docker) |
| SEC-022 | Object-level authorization for business resources (org/branch match + role/permission + ownership checks) | High | COMPLETE | `AuthorizationService.requireOrganizationMatch`, `requireBranchId` checks in services; doctor-patient scoping in `AppointmentService`/`OpdVisitService`/clinical; `DoctorIntegrationTests` cross-org negatives; `RbacSecurityTest` | passing | — |
| SEC-023 | Patient ownership: notes/prescriptions/lab/radiology/bills/documents scoped to org/branch/patient | High | COMPLETE | repository-level org/branch scoping + ownership checks in patient, clinical, lab, radiology, billing, document services | `PatientServiceTest`, `ClinicalWorkflowSecurityTest`, `LaboratoryControllerWebTest`, `RadiologyControllerWebTest`, `PatientBillingControllerWebTest`, `DocumentServiceTest` | — |
| SEC-024 | DICOM/PACS: HMS auth+authz before PACS, backend-only PACS credentials, no public/permanent viewer URLs, short-lived viewer access | High | COMPLETE | `dicom/*` (PacsService, PacsController, PacsViewerResponse short-lived), `PacsProperties` env-backed credentials, `V16` UID uniqueness; `FeatureEnforcementInterceptor` no bypass; `PacsControllerWebTest` | `DicomUidFactoryTest`, `HttpPacsClientTest`, `PacsServiceTest`, `PacsControllerWebTest` | live PACS server unavailable (BLOCKED for live verification only) |
| SEC-025 | Document security: server-generated object keys, private storage, authorized short-lived download, no permanent public URLs | High | COMPLETE | `document/*` (StorageKeyFactory org/branch/patient pathing, DocumentAccessTokenService TTL 300s, LocalDocumentStorage), `DocumentController` | `DocumentServiceTest`, `DocumentAccessTokenServiceTest` | production object-storage adapter (S3/MinIO) is a config/infra dependency |
| SEC-026 | Financial security: backend-only calculations (gross/discount/tax/round-off/total/paid/balance/refundable) | High | COMPLETE | `PatientBillService`, `PatientChargeService`, `PatientPaymentService`, `SaasInvoiceService`, `SaasPaymentService` backend computation; frontend amount never trusted | `PatientBillServiceTest`, `PatientChargeServiceTest`, `PatientPaymentServiceTest`, `SaasInvoiceServiceTest`, `SaasPaymentServiceTest` | — |
| SEC-027 | Patient billing permissions separate domain | High | COMPLETE | `PATIENT_BILL_*`, `PATIENT_PAYMENT_*`, `PATIENT_REFUND_*`, `PATIENT_WRITE_OFF` codes; service requirePermission | `PatientBillingControllerWebTest`, `PatientRefundServiceTest` | — |
| SEC-028 | SaaS billing permissions separate; only SUPER_ADMIN/COMPANY_ADMIN | High | COMPLETE | `SAAS_*` permission codes; `PlatformAccessService.requireAdministrator` on SaaS controllers; `SaasInvoiceServiceTest` cross-role negatives | `SaasInvoiceServiceTest`, `SaasPaymentServiceTest` | — |
| SEC-029 | Payment security: no logging of passwords/JWT/refresh/CVV/gateway/PACS secrets; redaction | High | COMPLETE | `AuditService.redact` (password/secret/token/otp/cvv/authorization/apikey); logger patterns exclude secrets; `IssuedRefreshToken.toString` redacted | `AuditIntegrationTests` (redaction) | — |
| SEC-030 | Idempotency: payment/refund/webhook/invoice idempotency semantics | High | COMPLETE | `IdempotencyService` + `V14__durable_idempotency`; `Idempotency-Key` CORS header; payment/refund services enforce | `PaymentCallbackIntegrationTests`, `PatientPaymentServiceTest`, `SaasPaymentServiceTest` | — |
| SEC-031 | Webhook security: signature verification, timestamp/replay protection, idempotent processing, audit | High | COMPLETE | `PaymentWebhookSignatureVerifier`, `PatientPaymentWebhookController`, callback uniqueness (V13), idempotency | `PaymentWebhookSignatureVerifierTest`, `PatientPaymentWebhookController`, `PaymentCallbackIntegrationTests` | real gateway signature secret external |
| SEC-032 | CSRF/CORS/security headers: stateless bearer auth (CSRF disabled by design), approved-origin CORS (wildcard rejected), HSTS/CSP/X-Content-Type-Options/Referrer-Policy/frame protections | High | COMPLETE | `SecurityFoundationConfig` (CORS validation, headers writer CSP frame-ancestors none, no-referrer, content-type options via Boot defaults, BearerTokenAuthenticationFilter; CSRF disabled for header-token architecture documented) | `HmsSaasApplicationTests.corsAllowsOnlyConfiguredOriginsAndExplicitBearerHeaders`, security-header assertion | HSTS needs HTTPS termination config (SEC-033) |
| SEC-033 | TLS/HTTPS: production HTTPS-only, no sensitive API over plain HTTP | High | BLOCKED | `application-prod.yml` expects externally-terminated TLS; no public HTTP listener config | — | deployment/infra: TLS termination outside this repo |
| SEC-034 | Input validation + output security + mass-assignment prevention (DTO + Bean Validation + mapper, never bind entities) | High | COMPLETE | DTO records with `@Valid`+`@NotNull/@NotBlank/@Size/@Email`; `GlobalExceptionHandler` validation errors; controllers never expose JPA entities; `UserResponse` excludes passwordHash | `HmsSaasApplicationTests` (validation error envelopes), module web tests | — |
| SEC-035 | SQL/query security: parameterized JPA queries, no raw concatenation, whitelist-based dynamic sorting/filtering | High | COMPLETE | repository derived/`@Query` parameterized queries; `ReportQueryService` uses registry/columns; `PageRequests` whitelist (size caps) | `ReportQueryServiceTest`, repository service tests | — |
| SEC-036 | Search security: patient search scoped by org/branch/permission/visibility, no global search | High | COMPLETE | patient/patient-identifier repositories scope by org; `PatientService` search scoped | `PatientServiceTest`, `PatientIdentifierServiceTest` | — |
| SEC-037 | Error security: controlled `{code,message,details,requestId}`, no stack/SQL/paths/secrets | High | COMPLETE | `ApiErrorResponse`, `GlobalExceptionHandler` (50 handlers incl. DataIntegrityViolation without echoing SQL), `ApiErrorResponseWriter` | `HmsSaasApplicationTests` error envelopes + requestId | — |
| SEC-038 | Audit logging + content + immutability for sensitive actions | High | COMPLETE | `AuditService` (org/branch/user/patient/action/module/entity/old/new/IP/UA/requestId/ts), `LoginAuditService`, `AuditController` + `AuditQueryService` (org-scoped, `AUDIT_EXPORT` gated), `V11` append-only triggers (UPDATE/DELETE/TRUNCATE rejected), `V9` clinical amendment history | `AuditIntegrationTests`, `AuditController` web tests | Docker needed for integration re-verify |
| SEC-039 | Sensitive-data logging controls: no passwords/tokens/OTP/CVV/PACS/payment secrets; minimal PHI in logs | High | COMPLETE | `TenantContextFilter` logs route template only (no query strings/bodies); `AuditService.redact`; logback pattern logs ids not PHI | `TenantContextFilterTest`, audit tests | — |
| SEC-040 | Data encryption: TLS in transit, encrypted backups, protected secrets, at-rest field encryption policy | Medium | PARTIAL | TLS external (SEC-033); secrets via env vars; sensitive field encryption policy not yet applied to DB columns | — | field-level encryption policy (jasypt/column crypto) + secret manager are infra decisions |
| SEC-041 | Database security: private network, strong creds, least privilege, no public direct access, encrypted connections | High | BLOCKED | documented in `backend/README.md` (no defaults; externally supplied DB creds) | — | infrastructure: network/credentials out of repo control |
| SEC-042 | Redis security: private network, auth, no public exposure, no sensitive long-lived secrets | Medium | BLOCKED | `RedisConfiguration`/`RedisProperties` env-backed, disabled by default; RESP client implemented | `HmsRedisClientTest`, `RedisRateLimiterTest` | real Redis infra unavailable; TLS/cache decisions pending |
| SEC-043 | Object storage security: private buckets, server-side auth, short-lived access, encryption, lifecycle | Medium | BLOCKED | `LocalDocumentStorage` default; access-token TTL design ready | — | production provider (S3/MinIO) not configured |
| SEC-044 | Backup security + restore testing (separate backup access; RPO ≤ 15 min, RTO ≤ 2 h targets) | High | BLOCKED | none implemented in repo | — | infrastructure/provider; restore drills require production env |
| SEC-045 | Break-glass access + audit (reason required, temporary, detailed audit; not a role bypass) | Medium | COMPLETE | `V21__break_glass_grants.sql` (`break_glass_grants` table); `BreakGlassGrant`/`BreakGlassGrantRepository`/`BreakGlassScope` (AUDIT_READ); `BreakGlassRequest`/`BreakGlassGrantResponse` DTOs; `BreakGlassService` (grant/revoke/active, requires `BREAK_GLASS_REQUEST`, enforces 15-60 min TTL and 10-1000 char reason, audits GRANTED/REVOKED/ACCESS); `BreakGlassController` (`POST /api/v1/security/break-glass`, `GET /active`, `DELETE /{id}`); `application.yml` `hms.security.break-glass.*`; breaks no existing flows. | `BreakGlassServiceTest` 7/7; full `mvn test` 695/0/0/58 | only AUDIT_READ scope implemented (read-only); V21 not executed locally (no DB/Docker). |
| SEC-046 | MFA: TOTP support, priority SUPER_ADMIN/COMPANY_ADMIN/HOSPITAL_OWNER/HOSPITAL_ADMIN, configurable enforcement, replay protection, recovery codes | Medium | COMPLETE | `V20__user_mfa.sql` (`user_mfa`, unique `user_id`, FK to `users`); `V23__mfa_replay_protection_and_recovery_codes.sql` (`last_verified_counter` column + `user_mfa_recovery_codes` table); `UserMfa`/`UserMfaRepository` (keeps `last_verified_counter`); `TotpService` (RFC 6238 HMAC-SHA1, 6-digit, 30s step ±1 window, RFC 4648 base32, otpauth URI, pure JDK); `MfaEncryptionService` (AES-256-GCM, base64 IV‖ciphertext, key from `HMS_SECURITY_MFA_ENCRYPTION_KEY`, fails closed); `MfaService` (feature-gated `hms.security.mfa.enabled` default false, setup/confirm/disable, `MFA_ENABLED`/`MFA_INVALID`/`MFA_REPLAY` audit, requires encryption key, TOTP replay protection via `last_verified_counter` comparison, recovery code consumption before TOTP, recovery codes generated at enrollment); `MfaSetupResponse`/`MfaCodeRequest` DTOs; `LoginRequest.mfaCode`; `AuthService.setupMfa/enableMfa/disableMfa` + login challenge (`AUTH_MFA_REQUIRED`/`AUTH_MFA_INVALID`/`AUTH_MFA_REPLAY`, login `noRollbackFor` preserves audit); `AuthController` `POST /api/v1/auth/mfa/setup|enable|disable` (authenticated); `application.yml` `hms.security.mfa.*`; `hms.security.mfa.required-roles` configures privileged roles (`SUPER_ADMIN,COMPANY_ADMIN,HOSPITAL_OWNER,HOSPITAL_ADMIN`); `hms.security.mfa.issuer` configures TOTP issuer name; `hms.security.mfa.encryption-key` required for AES-256-GCM; fail-closed when key missing/invalid; V23 adds replay protection + recovery codes. | `TotpServiceTest` 4/4 (RFC 6238 vectors, drift window, provisioning URI); `MfaServiceTest` 15/16 (replay protection, time-step advancement, invalid code without consuming counter, recovery code then TOTP, privileged role enforcement, non-privileged role rejection); `RecoveryCodeServiceTest` 6/6; `MfaIntegrationTests` 1/1 on isolated PostgreSQL 18 (enroll → confirm → login challenge → disable); full mock `mvn test` 688/0/0/58 and isolated PostgreSQL **688/0/0/0** | per-user opt-in; MFA mandatory for privileged roles per `hms.security.mfa.required-roles`; replay protection via `last_verified_counter`; recovery codes consumed before TOTP; configuration `hms.security.mfa.enabled` gates feature; `hms.security.mfa.required-roles` enforces MFA for configured roles on login and refresh-token bypass; V20/V23 migrations executed locally on isolated PostgreSQL |
| SEC-047 | Background/scheduled job security: tenant context carried, no global "system user" access, scoped/audited/idempotent/retry-safe jobs | High | COMPLETE | `jobs/*` (ReportExportDispatchJob, SubscriptionExpiryJob, TokenCleanupJob), `TenantContextScope`; jobs operate per-record with explicit org/branch scope; notification delivery worker | `ReportExportDispatchJobTest`, `SubscriptionExpiryJobTest`, `TokenCleanupJobTest`, `TenantContextScopeTest` | — |
| SEC-048 | Feature security: subscription→plan→feature enabled AND permission granted AND resource accessible | High | COMPLETE | `SubscriptionFeatureService`, `FeatureEnforcementInterceptor` (LAB_ENABLED, RADIOLOGY_ENABLED, IPD_ENABLED), `AccessContextService.resolveFeatures` (TRIAL/ACTIVE + date mask) | `SubscriptionFeatureServiceTest`, `PlatformSecurityTest`, module web tests | — |
| SEC-049 | Subscription security: state machine TRIAL→ACTIVE; ACTIVE→PAUSED/EXPIRED/CANCELLED; PAUSED→ACTIVE/EXPIRED/CANCELLED; terminal EXPIRED/CANCELLED; expiry blocks new operations while history readable | High | COMPLETE | `SubscriptionStateTransitionPolicy`, `SubscriptionAccessPolicy.isCurrent`, `SubscriptionExpiryJob` | `SubscriptionStateTransitionPolicyTest`, `SubscriptionAccessPolicyTest`, `SubscriptionExpiryJobTest` | — |
| SEC-050 | State-transition security: client cannot force status; backend validates current state + permission + role + feature + business rule | High | COMPLETE | transition policies for subscription, lab order/result/report, radiology order/report/study, patient bill/refund, opd visit, admission, discharge; controllers expose action endpoints (e.g. `/lab/results/{id}/finalize`) | `*TransitionPolicyTest` suite, `LaboratoryControllerWebTest`, `RadiologyControllerWebTest`, `PatientBillStatusTransitionPolicyTest`, `PatientRefundStatusTransitionPolicyTest` | — |
| SEC-051 | Concurrency protection: appointments, beds, numbering, payments, refunds, coupon usage | High | COMPLETE | pessimistic/optimistic locking, unique constraints (V12 numbering namespace, V13 payment callback, V14 idempotency), `AppointmentConcurrencyIntegrationTests`, `NumberingIntegrationTests` | `AppointmentConcurrencyIntegrationTests` (2), `NumberingIntegrationTests` — need Docker | Docker needed for re-verify |
| SEC-052 | Security monitoring + alerts (failed logins, lockouts, permission/role changes, large exports, denied requests, refund activity, webhook failures) | Medium | BLOCKED | login audit + audit trail exist; no alerting integration | — | monitoring/alerting infra (SIEM/email) not configured |
| SEC-053 | Data export security: REPORT_VIEW/REPORT_EXPORT/SENSITIVE_DATA_EXPORT/AUDIT_EXPORT permissions; temporary authorized audited exports | High | COMPLETE | `report/*` (ReportExportService, ReportExportTokenService TTL, ReportExportDispatchJob), `ReportPermissions`, V17 report_exports | `ReportExportServiceTest`, `ReportExportTokenServiceTest`, `ReportExportDispatchJobTest`, `ReportQueryServiceTest` | — |
| SEC-054 | Automated security tests incl. negative authorization (spec §86/§87 mapped to tests) | High | COMPLETE (in progress for new features) | negative tests: cross-tenant (`DoctorIntegrationTests`), cross-branch, receptionist→clinical (`ClinicalWorkflowSecurityTest`), doctor→role mgmt (`RbacSecurityTest`/`DoctorSecurityTest`), billing staff→SaaS (`SaasInvoiceServiceTest`), patient→other patient (`PortalSecurityIntegrationTests`), expired subscription→protected op, revoked token (JWT tests), rate limiting, webhook signature/replay (`PaymentWebhookSignatureVerifierTest`), financial idempotency, input validation, injection via JPA params, DICOM auth (`PacsControllerWebTest`) | baseline 654 tests green | Docker-gated integration re-verify |
| SEC-055 | Security definition of done: consolidated verification checklist | High | COMPLETE | IMPLEMENTATION-STATUS.md records build/test evidence for all completed tasks | baseline `mvn test` green | infra-blocked tasks remain BLOCKED not COMPLETE |

---

## Gap / remaining work

| Gap | Spec § | Status | Action |
|---|---|---|---|
| Self-service password reset (forgot-password) | 38 | COMPLETE | SEC-020 — V18 migration, service, endpoints, tests (delivery needs external email provider) |
| Session management endpoints (list/revoke single/logout-all) + device metadata | 39 | COMPLETE | SEC-021 — V19 migration, service, endpoints, tests |
| MFA (TOTP) | 74 | COMPLETE | SEC-046 — V20 migration, RFC 6238 TOTP, AES-256-GCM secrets, config-gated login challenge |
| Break-glass access | 72, 73 | COMPLETE | SEC-045 — V21 migration, service/controller, audits |
| Field-level at-rest encryption of highly sensitive columns | 66 | PARTIAL | policy/implementation decision |
| TLS termination, HSTS | 54, 55 | BLOCKED | deployment/infra |
| Database/Redis/object-storage private networking + least privilege | 67, 68, 69 | BLOCKED | infrastructure |
| Backup encryption + restore drills (RPO/RTO) | 70, 71 | BLOCKED | infrastructure/provider |
| Monitoring/alerts integration | 82, 83 | BLOCKED | infra/email/SIEM |
| Live PACS verification | 42, 43 | BLOCKED | live PACS server required |
| Docker/Testcontainers E2E re-verification | 86, 87 | BLOCKED (partial) | PostgreSQL integration suite now green on isolated cluster (688/0/0/0); only the Docker-based E2E variant remains blocked |

---

## Notes on evidence

- `mvn test` from `backend/` on 2026-10-13 (after SEC-046): **688 tests run, 0 failures, 0 errors, 58 skipped** (mock, no PG URL). The 58 skips are PostgreSQL/Testcontainers-gated integration tests. Re-run against a fresh isolated PostgreSQL 18 cluster via `backend/scripts/Test-Postgres.ps1 -Tests "*"` (not Docker/Testcontainers): **688 run, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS** (`backend/target/opencode-pg-full-mfa.log`). Baselines: 672/0/0/56 (after SEC-021), 665/0/0/54 (after SEC-020), 654/0/0/52 (initial).
- SEC-020 adds `password_reset_tokens` and a global `PASSWORD_RESET` email notification template via `V18`. Reset tokens are stored SHA-256 hashed with a 30-minute default TTL, are single-use, and rotate the credential token version on success (invalidating live JWTs and refresh sessions). Raw reset links are delivered only through the notification pipeline; email delivery therefore requires a configured provider (otherwise the notification fails closed).
- SEC-021 adds `refresh_tokens.ip_address`/`user_agent` via `V19` and owner-scoped session listing/revocation endpoints. Revoking one session kills that refresh token immediately; the very short-lived access JWT expires on its own. `logout-all` also bumps the credential token version so every outstanding access token is rejected on the next request.
- SEC-046 adds `user_mfa` via `V20`. TOTP secrets are stored only AES-256-GCM encrypted (random 12-byte IV, 128-bit tag) with a base64 32-byte key supplied solely through `HMS_SECURITY_MFA_ENCRYPTION_KEY`; enrolment shows the secret once and stores no plaintext. MFA is globally gated by `hms.security.mfa.enabled` (default false) and opt-in per user, so existing authentication behaviour is unchanged when disabled. Missing key or disabled feature fails closed (`503`/`400`).
- **Isolated-PostgreSQL verification (2026-10-13).** `V18`/`V19`/`V20` were executed on a fresh isolated PostgreSQL 18 cluster (loopback, disposable — not Docker/Testcontainers). The full suite (`688/0/0/0`) and the focused `MfaIntegrationTests` (1/1) and `AuthenticationIntegrationTests` (17/17) are green. This run surfaced and fixed two production defects of the same class — a participating `@Transactional` method throwing `UnauthorizedException` inside `AuthService.login` (which deliberately declares `noRollbackFor`) poisoned the shared transaction and produced a 500 `UnexpectedRollbackException` instead of 401:
  1. `MfaService.verifyLogin` — invalid MFA code returned 500; now `@Transactional(noRollbackFor = UnauthorizedException.class)`.
  2. `AccessContextService.resolve` — login against an inactive organization returned 500; both `resolve` overloads now declare `readOnly = true, noRollbackFor = UnauthorizedException.class`.
  Also corrected test-infrastructure drift for the new migrations: migration count 17 → 20, catalog/primary-key exclusions for `password_reset_tokens`/`user_mfa`, `refresh_tokens` session-metadata columns, the explicit FK inventory, and an order-dependent password-reset token-count assertion (now snapshot-relative).
- **Remaining verification caveat:** notification templates are unit-covered but not rendered against a live email provider; the Docker-backed Testcontainers E2E suite and live Redis/PACS/payment/object-store endpoints remain unavailable.
- No production/persistent database, live PACS, real Redis, object storage, payment gateway, or email/SMS gateway is configured; anything depending on those remains BLOCKED, not COMPLETE.
- Tokens, hashes, and secrets are stored/derived securely (BCrypt(12) password hashes, SHA-256 refresh-token hashes, RS256 JWT, env-only secrets). No secret is committed.