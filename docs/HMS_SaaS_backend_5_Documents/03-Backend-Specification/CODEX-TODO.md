# Codex task tracking

Owner: **Codex** (implementation + independent verification agent).
Master register: `IMPLEMENTATION-TODO.md`. OpenCode's work: `OPENCODE-TODO.md`.

Legend:
- `[ ]` Codex Pending
- `[x]` Codex Completed
- `[ ]` Verification Pending
- `[x]` Verification Passed

Codex pending counts never include OpenCode-assigned tasks.

| Task ID | Requirement | Codex Impl | Verification | Notes / Files |
| --- | --- | --- | --- | --- |
| V-01 | Fix OpenCode regressions blocking the baseline suite | [x] | [x] | `RepositoryMockRegistrar` (mock `JdbcTemplate`), catalog PK exclusion for `idempotency_records`; 26/26 targeted tests pass |
| V-02 | Independently verify clinical-note persistence & amendment (CL-02) | [x] | [x] | `ClinicalNoteServiceTest` 8/8 + `ClinicalNoteControllerWebTest` 2/2; DRAFT→FINAL→AMENDED, linked version preserves original content/finalization, tenant/branch + permission guards, `findForUpdate` lock |
| V-03 | Independently verify patient billing/refund concurrency (PB-01) | [x] | [x] | `PaymentCallbackIntegrationTests` 11/11 (6-thread callback race, concurrent refund approvals bound, overpay rollback, idempotent replay) + refund/bill/payment unit tests; 67/67 targeted PostgreSQL pass |
| SB-01 | SaaS billing (§38) | [x] | [ ] | See independent 2026-10-12 record; historical completion superseded where acceptance is incomplete |
| N-01 | Notifications (§39) | Partial | [ ] | See independent 2026-10-12 record; historical completion superseded where acceptance is incomplete |
| DOC-01 | Documents / file storage (§40, 58) | [ ] | [ ] | Implemented by OpenCode (12 unit tests) — metadata/versions, `LocalDocumentStorage`, signed access; awaits independent verification |
| P-02 | Patient portal identity + endpoints (§41) | [ ] | [ ] | Implemented by OpenCode (21 unit/web tests) — separate accounts/credentials/sessions + ownership-scoped reads; awaits independent verification |
| PACS-01 | DICOM/PACS client (§33, 34) | [x] | [ ] | `PacsClient` + `HttpPacsClient` (configurable adapter + bearer auth), `PacsService`, `/api/v1/pacs`, `DicomUidFactory`, `V16` UID constraints; 34 unit/web tests pass; PostgreSQL/full-suite verification pending |
| REP-01 | Reporting / exports (§42, 56) | [ ] | [ ] | Implemented by OpenCode (15 unit tests) — providers, durable `report_exports` (V17), signed download; awaits independent verification |
| C-14 | Durable tenant-preserving background jobs (§56) | [ ] | [ ] | Implemented by OpenCode (8 unit tests) — `TenantContextScope`, report dispatch / subscription expiry / token cleanup; awaits independent verification |
| C-15 | Redis integration (§57) | Partial | [ ] | See independent 2026-10-12 record; historical completion superseded where acceptance is incomplete |
| C-16 | Rate limiting for sensitive endpoints (§62) | [x] | [ ] | `RateLimiter` (in-memory fixed-window, Clock), `RateLimitInterceptor` (429 + `Retry-After`), `RateLimitWebConfiguration`, `hms.rate-limit`; 10 tests pass; Redis-backed store + PostgreSQL suite pending |
| TEST-01 | PostgreSQL + integration hardening (§63, 64) | Partial | [ ] | See independent 2026-10-12 record; historical completion superseded where acceptance is incomplete |

## Codex execution log

### Current corrective implementation, 2026-10-12

Original OpenCode ownership is preserved. These are Codex corrective subtasks, not additional unique specification requirements. Detailed files, tests and remaining acceptance work are recorded in [independent verification](CODEX-VERIFICATION-2026-10-12.md).

| Correction | Stable requirements | Implementation | Verification |
| --- | --- | --- | --- |
| Tenant/platform administration and settings scope; appointment/visit catalogs | C-04, I-05, I-07 | Implemented | Full PostgreSQL run 622/0/0/0 |
| Doctor scope and schedule/fee/leave/block validation | D-01 | Implemented corrections; module partial | Full PostgreSQL run 622/0/0/0 |
| Appointment locking, schedule/holiday validation and lifecycle | AP-01, C-11 | Implemented corrections | Real concurrent booking regression and full suite pass |
| OPD isolation, serialized check-in and reference validation | OPD-01 | Implemented corrections; module partial | Full PostgreSQL run 626/0/0/0 |
| Consultation amendment, diagnosis snapshots and prescription lifecycle | CL-01, CL-03, CL-04 | Implemented corrections | Clinical security tests and full suite pass |
| Document ownership/version locking; portal auth isolation and missing read categories | DOC-01, P-02 | Implemented corrections; modules partial | Real HTTP portal and login-persistence tests; full suite pass |
| Rate-limit spoof prevention and Redis atomic windows | C-15, C-16 | Implemented corrections; Redis partial | Protocol/regression suite pass; real Redis pending |
| Export branch scope, safe CSV, worker locking and audit scope | REP-01, C-14 | Implemented corrections; job coverage partial | Unit/PostgreSQL suite pass |
| Existing-role grant escalation, inactive assignment, global clinical catalog writes | I-04, I-05 | Implemented | Latest verification pending |
| Atomic notification queue insertion and schedule/backoff claim enforcement | N-01 | Implemented; delivery recovery remains partial | Latest verification pending |

The historical execution entries below remain as history. Their broader completion claims are superseded by the current independent record and master register.

- **2026-10-12** — Ran full baseline via `backend/scripts/Test-Postgres.ps1` (isolated PostgreSQL 18).
  Result: 442 tests, 1 failure, 22 errors (pre-fix). Root-caused both regressions to OpenCode's
  latest uncommitted change. Fixed and re-verified: `DatabaseFoundationIntegrationTests` 4/4,
  `HmsSaasApplicationTests` 22/22.
- **2026-10-12** — Implemented **SB-01 SaaS billing (§38)** end-to-end: invoice creation with
  server-computed subtotal/discount/tax/round-off, coupon validation + usage tracking, DRAFT→ISSUED→
  (PARTIALLY_PAID)→PAID/CANCELLED transitions, payment capture against the locked invoice outstanding
  balance, automatic receipt issuance, and coupon catalogue. All endpoints restricted to
  `SUPER_ADMIN`/`COMPANY_ADMIN` with company-scoped access checks; patient/hospital roles denied.
  Full suite via `backend/scripts/Test-Postgres.ps1 -Tests "*" -LogName "codex-saas.log"`:
  **454 tests, 0 failures, 0 errors** (was 442). Next: **N-01 Notifications (§39)**.
- **2026-10-12** — Implemented **N-01 Notifications (§39)** end-to-end and fixed the broken
  notification module that was causing the post-baseline suite to fail (58 errors):
  - Root cause: a stale/incorrectly-packaged `NotificationController` (`package com.hms.notification`
    while located under `controller/`) plus a syntactically invalid `NotificationMapper`
    (`public package …`), leaving stale classes that produced `NoClassDefFoundError:
    NotificationLogRepository`. Fixed by a full module rework and `mvn clean`.
  - Durable queue: business services publish `NotificationEvent`; `NotificationEventListener`
    (`@TransactionalEventListener` AFTER_COMMIT, `fallbackExecution = true`) persists a `PENDING`
    row via `NotificationService.enqueue` and triggers an immediate best-effort dispatch. Rollback
    drops the event (`AFTER_ROLLBACK`).
  - Delivery: atomic claim `PENDING → SENDING` (`NotificationRepository.claimForDelivery`), provider
    call outside any DB lock, then finalize in `NotificationDeliveryStore` (`markSent`/`markFailed`)
    with bounded retries (`max_attempts` 3, 60s×attempt backoff) and a `notification_logs` row per
    attempt. Statuses `PENDING/SENDING/SENT/FAILED/CANCELLED`; provider failure never rolls back the
    originating business transaction.
  - Provider abstraction: `NotificationProvider` + `NotificationProviderRegistry` (channel →
    provider, unsupported channel fails closed) and a `LoggingNotificationProvider` development
    default (EMAIL/SMS/IN_APP/PUSH; no payload/PHI logging).
  - Templates: `NotificationTemplateRepository.findActive` (org-specific overrides org-null),
    `NotificationTemplateRenderer` (`{{key}}` substitution), unknown placeholders preserved.
  - Tenant/authorization: organization always server-derived; `requireOrganizationMatch` on
    single-resource reads/cancel/dispatch; scoped paginated listing via `PageRequests` (20/100).
  - Worker: `NotificationDispatchJob` (`@Scheduled`, `@ConditionalOnProperty
    hms.notification.worker.enabled`) and `NotificationSchedulingConfig` (`@EnableScheduling`);
    disabled in `application-test.yml`.
  - Schema: `V15__notification_delivery.sql` adds `recipient`, `attempt_count`, `max_attempts`,
    `next_attempt_at`, `last_error` and dispatch/tenant/log indexes; registered as an approved
    backend extension in `DatabaseFoundationIntegrationTests` (columns + index allow-list; migration
    count 14→15).
  - Tests: `NotificationServiceTest` (8), `NotificationDeliveryServiceTest` (5),
    `NotificationProviderRegistryTest` (3), `NotificationTemplateRendererTest` (2),
    `NotificationIntegrationTests` (6, PostgreSQL: after-commit durability, rollback drop, provider
    success + log, retry-then-FAIL, idempotent re-dispatch, tenant scoping, schedule gating).
  - Full isolated-PostgreSQL suite: **478 tests, 0 failures, 0 errors**
    (`backend/target/codex-n01-full4.log`), up from the 454 pre-N-01 baseline. Next: **DOC-01**,
    then `V-02`/`V-03` independent verification.
- **2026-10-12** — Completed **V-02** and **V-03** independent verification against isolated
  PostgreSQL (`backend/target/codex-v02-v03.log`): **67 tests, 0 failures, 0 errors**.
  - V-02 (CL-02 clinical notes §25): confirmed DRAFT→FINAL→AMENDED with immutable finalized content,
    linked amendment version preserving the original content and finalization timestamp, server-derived
    author/patient/visit, and tenant/branch + permission guards on reads and mutations (`OPD_VIEW`,
    `CONSULTATION_CREATE/COMPLETE/AMEND`); pessimistic `findForUpdate` lock.
  - V-03 (PB-01 patient billing/refund §35–37): confirmed authenticated signed webhook dedup,
    exactly-once receipt/balance/audit under a 6-thread callback race, overpayment rollback, failed
    attempts not reusable, refund REQUESTED→APPROVED→PROCESSED with the paid-minus-refunded bound
    re-checked under a concurrent approval race, unpaid-payment rejection, foreign-branch/read
    rejection, and idempotent payment replay. **DOC-01 is next**, then `P-02`, `PACS-01`, `REP-01`.
- **2026-10-12** — Implemented **PACS-01 DICOM/PACS client (§33,34)**:
  - `PacsClient` interface + `HttpPacsClient` (RestClient-backed, configurable base-URL/token bearer
    auth, connect/read timeouts, JSON mapping, `PACS_NOT_CONFIGURED` fail-closed when disabled) behind
    `PacsClientConfiguration`; `PacsProperties` under `hms.pacs` (env-overridable, `application.yml`).
  - `PacsService` (with permission guards `PACS_STUDY_CREATE`/`PACS_STUDY_SYNC`/`PACS_VIEW`/
    `PACS_HEALTH_VIEW` + `RADIOLOGY_ENABLED` feature, tenant/branch/org server-derived) and
    `PacsController` at `/api/v1/pacs`: study register (server-generated DICOM UIDs per §34,
    accession from `RadiologyOrder` never mixed with UIDs), sync study, instance fetch with short-lived
    viewer URL, PACS health; audit actions for register/sync/fetch/viewer.
  - Storage: `DicomStudy`/`DicomSeries`/`DicomInstance` metadata/references only (binaries stay in
    PACS); `V16__pacs_uid_uniqueness.sql` adds 4 unique constraints; repo finders for
    register/sync/fetch. Migration count in `DatabaseFoundationIntegrationTests` 15→16.
  - Tests (offline): `DicomUidFactoryTest` (5), `HttpPacsClientTest` (12, incl. bearer header +
    fail-closed + error mapping), `PacsServiceTest` (9, incl. status transitions + audit), 
    `PacsControllerWebTest` (8, incl. 403 without permission + `PACS_NOT_CONFIGURED`).
    **Full-suite/PostgreSQL integration verification and PACS connectivity remain blocked**
    (no Docker/PostgreSQL/PACS endpoint in this environment). Next: **DOC-01** or **C-16**.
- **2026-10-12** — Implemented **C-16 rate limiting (§62)**:
  - `RateLimiter` abstraction + `InMemoryRateLimiter` (thread-safe fixed-window, injectable `Clock`,
    opportunistic cleanup, non-positive-limit/window normalization). Redis-backed store deferred to
    `C-15`; PostgreSQL remains the system of record.
  - `RateLimitInterceptor` guards only sensitive routes and writes a **429**
    `RATE_LIMIT_EXCEEDED` envelope with a `Retry-After` header via `ApiErrorResponseWriter`;
    disabled mode and non-matching/handled requests pass through. Client key = nearest
    `X-Forwarded-For` hop else remote addr, scoped per route pattern.
  - `RateLimitWebConfiguration` (additive `WebMvcConfigurer`) registers defaults for
    auth (20/min), password reset (5/15min), portal, webhooks (300/min), patient/saas
    payments and lab/radiology reports; `hms.rate-limit.enabled`/`default-*`/`routes` configurable
    via `RateLimitProperties` (`application.yml`), disabled in `application-test.yml`.
  - Tests: `InMemoryRateLimiterTest` (5) + `RateLimitInterceptorTest` (5: limit boundary, 429 +
    Retry-After range, per-route independence, disabled passthrough, X-Forwarded-For isolation).
  - Full offline suite: **522 tests, 0 failures, 0 errors** (39 skipped = live-service
    integration; was 512 before C-16). Redis-backed/production verification pending `C-15` +
    PostgreSQL/Testcontainers. Next: **DOC-01** (or `C-14` when queue/worker available).

## 2026-10-12 independent review correction

Current status and corrective work: [Codex independent record](CODEX-VERIFICATION-2026-10-12.md).
Historical checked implementation claims remain attributed to OpenCode; known incomplete requirements are Partial in the master register. Failed verification means known acceptance defects remain. PostgreSQL is available, and the current fresh-database suite revalidates V9; Docker and real external services remain unavailable. This note supersedes stale infrastructure blockers and broad completion claims above.
