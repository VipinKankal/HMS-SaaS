# HMS SaaS Backend — Master Verification TODO

## Task Registry

| ID | Category | Priority | Objective | Status |
|----|----------|----------|-----------|--------|
| ARCH-001 | Architecture | HIGH | Verify Spring component scanning & module structure | COMPLETED |
| ARCH-002 | Architecture | HIGH | Verify domain boundaries & dependency rules | COMPLETED |
| SEC-001 | Security | CRITICAL | Verify authentication (JWT, MFA, refresh, reset) | COMPLETED |
| SEC-002 | Security | CRITICAL | Verify authorization (RBAC, permissions, IDOR/BOLA) | COMPLETED |
| SEC-003 | Security | CRITICAL | Verify tenant isolation (org/branch scoping) | COMPLETED |
| SEC-004 | Security | HIGH | Verify break-glass, audit logging, CORS, secrets | COMPLETED |
| API-001 | API Contract | HIGH | Inventory all endpoints from controllers | COMPLETED |
| API-002 | API Contract | HIGH | Verify authN/authZ on every endpoint | COMPLETED |
| API-003 | API Contract | MEDIUM | Validate request/response DTOs & error codes | IN PROGRESS |
| BIZ-001 | Business Logic | HIGH | Patient: UHID, registration, sub-resources | COMPLETED |
| BIZ-002 | Business Logic | HIGH | Appointment: scheduling, conflicts, state machine | COMPLETED |
| BIZ-003 | Business Logic | HIGH | Doctor: profiles, schedules, leaves, fees | COMPLETED |
| BIZ-004 | Business Logic | HIGH | OPD: visits, queue, status transitions | COMPLETED |
| BIZ-005 | Business Logic | HIGH | Clinical: consultations, diagnoses, prescriptions, notes | COMPLETED |
| BIZ-006 | Business Logic | HIGH | IPD: admissions, beds, transfers, discharges | COMPLETED |
| BIZ-007 | Business Logic | HIGH | Laboratory: orders, samples, results, reports | COMPLETED |
| BIZ-008 | Business Logic | HIGH | Radiology: orders, studies, reports | COMPLETED |
| BIZ-009 | Business Logic | HIGH | DICOM: PACS integration, metadata, webhooks | COMPLETED |
| BIZ-010 | Business Logic | HIGH | Document: upload, download, tokens, validation | COMPLETED |
| BIZ-011 | Business Logic | HIGH | Patient Billing: bills, charges, payments, refunds | COMPLETED |
| BIZ-012 | Business Logic | HIGH | SaaS Billing: invoices, payments, coupons | COMPLETED |
| BIZ-013 | Business Logic | HIGH | Subscription: plans, features, enrollment, expiry | COMPLETED |
| BIZ-014 | Business Logic | HIGH | Organization/Company/Branch: hierarchy, scoping | COMPLETED |
| BIZ-015 | Business Logic | MEDIUM | Patient Portal: auth, cross-patient isolation | COMPLETED |
| BIZ-016 | Business Logic | MEDIUM | Notification: scheduling, delivery, retry | COMPLETED |
| BIZ-017 | Business Logic | MEDIUM | Report: queries, exports, download tokens | COMPLETED |
| BIZ-018 | Business Logic | MEDIUM | Jobs: dispatch, expiry, cleanup | COMPLETED |
| BIZ-019 | Business Logic | MEDIUM | Master Data: shared vs tenant scope | COMPLETED |
| DB-001 | Database | HIGH | Verify all 25 Flyway migrations | COMPLETED |
| DB-002 | Database | HIGH | Verify Hibernate schema validation passes | COMPLETED |
| DB-003 | Database | HIGH | Verify entity-tenant scope columns (org/branch) | COMPLETED |
| DB-004 | Database | HIGH | Verify FK constraints & indexes (V24/V25) | COMPLETED |
| DB-005 | Database | HIGH | Verify migration paths (empty→V25, V23→V25) | IN PROGRESS |
| CONC-001 | Concurrency | HIGH | Verify UHID generation concurrency safety | COMPLETED |
| CONC-002 | Concurrency | HIGH | Verify appointment double-booking prevention | COMPLETED |
| CONC-003 | Concurrency | HIGH | Verify bed allocation concurrency safety | COMPLETED |
| CONC-004 | Concurrency | HIGH | Verify payment/invoice concurrency | COMPLETED |
| PERF-001 | Performance | MEDIUM | Identify N+1 queries, missing indexes | COMPLETED |
| PERF-002 | Performance | MEDIUM | Verify pagination limits, unbounded queries | COMPLETED |
| TEST-001 | Testing | HIGH | Run full test suite, record counts | COMPLETED |
| TEST-002 | Testing | HIGH | Analyze coverage gaps (unit/integration/security) | COMPLETED |
| TEST-003 | Testing | MEDIUM | Verify multi-tenant test coverage | COMPLETED |
| OPS-001 | Operations | HIGH | Verify prod config, secrets, health checks | IN PROGRESS |
| OPS-002 | Operations | MEDIUM | Verify logging, metrics, graceful shutdown | PENDING |
| GAP-001 | Gap Analysis | HIGH | Produce BACKEND_FEATURE_GAP_ANALYSIS.md | PENDING |
| GAP-002 | Gap Analysis | HIGH | Produce FRONTEND_INTEGRATION_READINESS.md | PENDING |
| ROAD-001 | Roadmap | HIGH | Produce NEXT_DEVELOPMENT_ROADMAP.md | PENDING |
| REPORT-001 | Reporting | HIGH | Produce FINAL_BACKEND_MASTER_REPORT.md | PENDING |

## Status Definitions
- **PENDING**: Not started
- **IN PROGRESS**: Actively working
- **COMPLETED**: Verified with evidence
- **BLOCKED**: Cannot proceed, document blocker
- **DEFERRED**: Accepted risk, documented