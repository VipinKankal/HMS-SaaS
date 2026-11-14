# HMS SaaS Backend/Database Phase 00 Implementation Readiness

Status: `SCHEMA VERSION VERIFIED`, baseline migration verification completed.

Reviewed: 2026-11-12

## Safety boundary

The schema audit was read-only until the reviewed V111 data update was explicitly
applied. The current implementation slice adds filters to the existing audit query;
it does not add tables or change the canonical data model. Existing staged and
unstaged worktree changes were preserved.

## Existing canonical model

The proposed design must map to the existing model before any new table is considered:

| Proposed concept | Existing canonical source | Initial decision |
| --- | --- | --- |
| Hospital | `organizations` | Reuse |
| Hospital code | `organizations.code`, `hospital_code_seq` | Reuse |
| Hospital URL identity | `organizations.slug` | Reuse, verify lifecycle fields |
| Branch | `branches` | Reuse |
| Branch setup request | `branch_onboarding` | Reuse and validate state machine |
| Account | `users`, `user_credentials` | Reuse |
| Role and branch scope | `user_roles`, `user_branches` | Reuse |
| Owner invitation | `hospital_owner_invitations` | Reuse |
| Admin/staff invitation | `staff_invitations` and existing invitation services | Verify before extending |
| Subscription | `subscriptions`, `plans` | Reuse |
| Audit | `audit_logs`, `login_audit_logs` | Reuse |
| Notifications/email delivery | `notifications`, `notification_logs`, `notification_templates` | Reuse first |
| Idempotency | `idempotency_records` | Reuse |

## Existing API evidence

Confirmed controllers include:

- `POST /api/v1/super-admin/hospital-registrations`
- `POST /api/v1/super-admin/branch-registrations`
- `/api/v1/owner/onboarding/**`
- `/api/v1/invitations/**`
- `/api/v1/notifications/**`
- `/api/v1/subscriptions/**`
- `/api/v1/organizations/**`

The proposed API paths must be treated as contract candidates. Add aliases or new
endpoints only after comparing request DTOs, response envelopes, authorization,
status codes, and frontend callers.

## Required implementation gates

1. Obtain a read-only PostgreSQL schema inspection using `pg_catalog`.
2. Run `flyway info` and `flyway validate` against the target database.
3. Compare the actual schema with the 111 repository migrations.
4. Confirm whether `notifications` is sufficient as the email outbox or whether a
   dedicated outbox is required for provider events and delivery attempts.
5. Confirm whether `audit_logs` contains enough immutable business context for all
   timeline queries.
6. Confirm URL status/history requirements before adding URL columns or a history
   table.
7. Freeze the API/DTO/security contract before implementation.

## Database verification evidence

- Database: PostgreSQL `18.6`.
- Applied schema version: `111`.
- Applied migrations: `1` through `111`, all successful.
- Repository migration `V111__owner_setup_complete_email_template.sql`: applied successfully.
- `flyway info` confirms migration `111 - owner setup complete email` is installed and successful.
- Flyway validation completed without an error after migration; the CLI reported 110
  validated migrations while `info` confirmed the current schema version is 111.

Migration `111` was applied only after reviewing its SQL: it updates the existing
owner invitation email template and does not create/drop/rename schema objects.

## Previous environment blocker

The Flyway CLI is now installed and working. Maven remains affected by its local
repository lock, but Maven is no longer required for the read-only Flyway status and
validation checks.

## Next implementation boundary

After schema verification, continue implementation in this order:

1. Shared tenant, branch, RBAC, correlation ID, audit, and idempotency checks.
2. Hospital registration completion using `organizations`.
3. Branch setup state machine using `branch_onboarding` and `branches`.
4. URL reservation, activation, locking, and history.
5. Owner/admin invitation and durable delayed email dispatch.
6. Approval state transitions and first authorized admin login activation.
7. Timeline and unified audit query APIs. The existing audit API now accepts optional
   `branchId`, `actorId`, `action`, `from`, `to`, and `correlationId` filters.
8. Frontend route-by-route contract integration.
9. Security, persistence, retry, duplicate-request, and negative API tests.

No new table should be created until a row above is proven missing in the actual
database and cannot be represented safely by the existing canonical model.
