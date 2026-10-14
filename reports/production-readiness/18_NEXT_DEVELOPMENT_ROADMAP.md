# HMS SaaS — Next Development Roadmap

## Phase 0 — Critical Security and Release Blockers
| ID | Domain | Priority | Reason | Dependencies | Files | Proposed Implementation | Acceptance Criteria | Effort | Owner | External Approvals |
|----|--------|----------|--------|-------------|-------|----------------------|-------------------|--------|-------|-------------------|
| R-001 | Security/Infrastructure | P0 | Staging infrastructure not provisioned — no PostgreSQL, no HMS_* env vars | None | 21_STAGING_EXECUTION_PLAN.md | Provision PostgreSQL v14+; set all 40+ HMS_* env vars; configure spring.profiles.active=staging; deploy artifact; run validation checklist | Staging deployment passes all 8 release gates; all live checks either VERIFIED or marked NOT_VERIFIED with rationale | 1 day | DevOps | — |
| R-002 | Clinical governance | P0 | Clinical governance approval not obtained | R-001 | — | Submit clinical workflow validation report to governance board; obtain formal sign-off | Clinical governance board signs off on live patient data processing | 1-2 weeks | Clinical Lead | Clinical Governance Board |
| R-003 | Legal compliance | P0 | Legal/compliance review not completed | R-001 | — | Legal review of data handling, privacy policy, consent mechanisms; provide compliance sign-off | Legal counsel provides written compliance sign-off for PHI processing | 1-2 weeks | Legal Counsel | Legal |
| R-004 | Product pricing | P0 | SUB-H-002 renewal workflow deferred | R-001 | — | Product team defines: renewal pricing, grace periods, trial extension rules, payment gateway integration, invoice generation rules | Automatic renewal workflow enabled; SUB-H-002 status changed from DEFERRED to IN_PROGRESS | 1-2 weeks | Product Management | Product |

## Phase 1 — Business and Data Integrity Completion
| ID | Domain | Priority | Reason | Dependencies | Files | Proposed Implementation | Acceptance Criteria | Effort | Owner | External Approvals |
|----|--------|----------|--------|-------------|-------|----------------------|-------------------|--------|-------|-------------------|
| B-001 | Subscription | P1 | Renewal workflow incomplete — no automatic renewal | R-004 | SubscriptionController.java, SubscriptionService.java | Implement automatic renewal: invoicing, grace period handling, trial extension, payment gateway integration | Subscription expiry job generates renewal invoices; grace period logic active; trial extension behavior defined; payment gateway integrated | 2-3 days | Product Management | R-004 |
| B-002 | Billing | P1 | Invoice idempotency key — verify infrastructure coverage | R-001 | PatientCharge service, SaaSInvoice controller | Verify IdempotencyService coverage; test duplicate invoice prevention; test idempotent re-runs with V26 seed data | Duplicate invoice prevention confirmed; idempotent re-runs safe via ON CONFLICT pattern | 2 days | Billing Lead | — |
| B-003 | Laboratory | P1 | Branch isolation in LabResultService.getByOrderItem() — verify coverage | R-001 | LabResultService.java, LabOrderService.java | Verify branch isolation: currentUser().branch() vs order.getBranchId(); test cross-branch denial | Cross-branch access denied; within-branch access allowed; organization scoping verified | 2 days | IPD Lab Lead | — |
| B-004 | IPD | P1 | Bed assignment authorization — verify all checks covered | R-001 | AdmissionService.java, BedAssignmentService.java | Verify requirePermission checks: IPD_ADMISSION_CREATE, IPD_ADMISSION_UPDATE, IPD_BED_ASSIGN, IPD_BED_TRANSFER, IPD_BED_RELEASE all have matching V26 seed data | All 5 IPD permission checks pass with seeded roles; no cross-tenant bed assignments | 2 days | IPD Lead | — |
| B-005 | DICOM/PACS | P1 | PACS permission codes added to V26 — verify coverage | R-001 | PacsService.java, V26__seed_permission_catalog.sql | Verify 4 PACS permission codes (PACS_STUDY_CREATE, PACS_STUDY_SYNC, PACS_VIEW, PACS_HEALTH_VIEW) seeded and effective | All 4 PACS permission codes seeded; view permission effective; create/sync require appropriate roles | 2 days | Radiology Lead | — |

## Phase 2 — API/Frontend Integration
| ID | Domain | Priority | Reason | Dependencies | Files | Proposed Implementation | Acceptance Criteria | Effort | Owner | External Approvals |
|----|--------|----------|--------|-------------|-------|----------------------|-------------------|--------|-------|-------------------|
| F-001 | API contract | P2 | OpenAPI/Swagger exposure — review for production | R-001 | application.yml, springdoc config | Review OpenAPI/Swagger exposure; disable debug endpoints for production; configure explicit CORS | Production CORS explicit (no wildcards); debug endpoints disabled; /actuator/api-docs accessible; /swagger-ui restricted | 2 days | Security/DevOps | — |
| F-002 | User onboarding | P2 | Portal session configuration — verify defaults | R-001 | application.yml, portal config | Verify portal session TTL (3600s), max failed attempts (5), lock duration (15m) align with requirements | Portal session behavior matches documented requirements; lockout after 5 failed attempts | 1 day | Product | — |
| F-003 | Role-dependent navigation | P2 | Frontend branch selection — verify backend supports | R-001 | TenantContextFilter.java, organization/branch services | Verify backend returns correct organization/branch context per user; TenantContextFilter propagates correctly | TenantContextFilter sets correct organizationId/branchId in request context; API returns data within correct scope | 2 days | Frontend/Backend | — |

## Phase 3 — CI/CD and Staging Infrastructure
| ID | Domain | Priority | Reason | Dependencies | Files | Proposed Implementation | Acceptance Criteria | Effort | Owner | External Approvals |
|----|--------|----------|--------|-------------|-------|----------------------|-------------------|--------|-------|-------------------|
| C-001 | CI/CD | P1 | GitHub Actions pipeline — full implementation | R-001 | .github/workflows/backend-ci.yml | Implement full pipeline: checkout, Java 21, Maven, compile, test-compile, unit tests, integration tests (PostgreSQL), security tests, Flyway validation, package build, dependency vulnerability analysis, static code analysis, secrets scanning, SBOM, artifact retention | Pipeline executes successfully in GitHub Actions; all 8 release gates verifiable from pipeline results; artifact integrity verified | 3-5 days | DevOps | — |
| C-002 | Staging infra | P1 | Staging environment setup scripts | R-001 | 21_STAGING_EXECUTION_PLAN.md | Create reusable scripts for staging PostgreSQL deployment, HMS_* env var setup, application configuration, smoke test execution | Scripts provision staging environment; smoke tests pass; environment matches production-like configuration | 2-3 days | DevOps | — |
| C-003 | Dependency security | P2 | Review and update library versions | R-001 | pom.xml | Review dependency security findings for exploitability and compatibility before upgrading; generate SBOM | No critical/high exploitable vulnerabilities in dependency tree; SBOM generated and validated | 2-3 days | DevOps/Legal | — |

## Phase 4 — Performance, Recovery and Security Validation
| ID | Domain | Priority | Reason | Dependencies | Files | Proposed Implementation | Acceptance Criteria | Effort | Owner | External Approvals |
|----|--------|----------|--------|-------------|-------|----------------------|-------------------|--------|-------|-------------------|
| P-001 | Concurrency | P2 | Bed assignment race conditions — verify test coverage | R-001 | BedAssignmentServiceTest.java, BedAssignmentService.java | Write concurrency tests for bed assignment/transfer; verify no race conditions under concurrent access | No data corruption under concurrent bed operations; test coverage >80% for bed assignment code paths | 3-4 days | QA Engineering | — |
| P-002 | Performance | P2 | API response latency — establish baseline | R-001 | Various controller tests | Establish performance baselines with synthetic healthcare data; measure peak load; identify bottlenecks | Response latency thresholds documented; no critical bottlenecks identified | 3-5 days | Performance Engineer | — |
| P-003 | Backup | P2 | Backup and restore drill — schedule and perform | R-001 | — | Schedule database backup; perform restore drill with synthetic/test data; measure RPO/RTO | RPO and RTO documented; restore drill completed successfully; recovery procedures documented | 3-5 days | DevOps | — |
| P-004 | Security | P2 | Penetration test — authorized | R-001 | — | Authorized penetration test; findings remediation | No Critical findings; High findings remediated or accepted as risk | 1-2 weeks | Security contractor | Authorized |

## Phase 5 — Release Candidate and GO/NO-GO
| ID | Domain | Priority | Reason | Dependencies | Files | Proposed Implementation | Acceptance Criteria | Effort | Owner | External Approvals |
|----|--------|----------|--------|-------------|-------|----------------------|-------------------|--------|-------|-------------------|
| R-005 | Release | P0 | All release gates pass in staging | C-001, C-002, R-002, R-003, R-004 | 17_RELEASE_GATE_SCORECARD.md, 21_STAGING_EXECUTION_PLAN.md | Verify all 8 release gates pass in staging; compile production GO case | ALL 8 gates PASS in staging; production release candidate verified; all 22 findings resolved | 1 week | Release Manager | RA-001 through RA-008 all approved |
| R-006 | GO/NO-GO | P0 | Final go/no-go decision | R-005 | 19_FINAL_PRODUCTION_READINESS_REPORT.md | Formal GO/NO-GO assessment; record verdict and blockers | PRODUCTION_GO_APPROVED verdict with all 22 criteria met; or NO-GO with documented blockers | 1 day | Release Manager + Clinical Lead + Legal Counsel + Product | All 8 approvals |

## Phase 6 — Post-launch Monitoring and Improvements
| ID | Domain | Priority | Reason | Dependencies | Files | Proposed Implementation | Acceptance Criteria | Effort | Owner | External Approvals |
|----|--------|----------|--------|-------------|-------|----------------------|-------------------|--------|-------|-------------------|
| L-001 | Monitoring | P1 | Monitoring and alerting — configure production dashboards | R-005 | — | Configure Prometheus/Grafana dashboards; set up alert escalation; define operational metrics | Dashboards live; alerts functioning; on-call rotation defined | 3-5 days | Operations | — |
| L-002 | Observability | P1 | Structured logging — verify correlation end-to-end | R-005 | application.yml, logging config | Verify requestId/organizationId/branchId correlation through full request flow | Correlation IDs traceable from API request to audit log; no patient data in logs | 2-3 days | Development | — |
| L-003 | Recovery | P2 | Disaster recovery exercise — annual | R-003 | docs/operations/disaster-recovery.md | Conduct DR exercise; validate RPO/RTO; update contacts and responsibilities | DR exercise completed; RPO/RTO validated; contacts updated | 2-3 days | Operations/DevOps | — |

## Overall Roadmap Summary

**Critical Path (P0 — Must Complete Before Production):**
1. R-001: Staging infrastructure provisioning (infrastructure)
2. R-002: Clinical governance approval (human decision — Clinical Lead)
3. R-003: Legal compliance review (human decision — Legal Counsel)
4. R-004: Product pricing & renewal rules (human decision — Product Management)
5. R-005: Release candidate verification (after above are complete)

**Secondary Path (P1 — Important but not release-blocking):**
1. B-001: Subscription renewal completion (product feature)
2. B-002: Invoice idempotency verification (billing integrity)
3. B-003: Laboratory branch isolation verification (security)
4. B-004: IPD bed assignment authorization (security)
5. B-005: PACS permission coverage verification (radiology)
6. F-001: API contract review (production configuration)
7. F-002: Portal session configuration (usability)
8. F-003: Role-dependent navigation verification (usability)
9. C-001: CI/CD full pipeline implementation (devops)
10. C-002: Staging infrastructure scripts (devops)
11. P-001: Concurrency test coverage (quality)
12. P-002: Performance baseline establishment (quality)
13. P-003: Backup and restore drill (operations)
14. P-004: Authorized penetration test (security)

**Deferred (requires product/architectural decisions):**
- PACS image binary storage (metadata-only model confirmed scope)
- Notification delivery retry policies (best-effort in dev; configurable for production)
- Observability dashboard wiring (requires production Prometheus/Grafana)
- Kubernetes/OpenShift deployment (optional — modular monolith JAR)
- Java 21 diagnostic messages (883 original; manual review completed; no action needed for release)

**Roadmap Owner:** Backend Team Lead
**Roadmap Date:** 2026-10-14
**Next Review:** After staging deployment and governance approvals