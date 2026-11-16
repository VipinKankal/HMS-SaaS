# HMS SaaS Backend API Static Audit

Status: `STATIC AUDIT COMPLETE`, database-dependent implementation remains gated by
Flyway/schema verification.

Reviewed: 2026-11-12

## Confirmed existing workflow endpoints

| Workflow | Existing controller surface | Main evidence |
| --- | --- | --- |
| Hospital registration | `POST /api/v1/super-admin/hospital-registrations` | `HospitalRegistrationController` |
| Hospital management | `/api/v1/organizations/**` | `OrganizationController` |
| Branch registration | `POST /api/v1/super-admin/branch-registrations` | `BranchRegistrationController` |
| Owner branch onboarding | `/api/v1/owner/onboarding/**` | `BranchOnboardingController` |
| Super Admin branch onboarding | `/api/v1/super-admin/onboarding/**` | `SuperAdminOnboardingController` |
| Owner invitations | `/api/v1/invitations/**` | `HospitalOwnerInvitationController` |
| Notifications | `/api/v1/notifications/**` | `NotificationController` |
| Subscriptions | `/api/v1/subscriptions/**` | `SubscriptionController` |
| Audit queries | audit controller/service family | `AuditQueryService` and audit repositories |

## Proposed-to-existing endpoint mapping

| Proposed endpoint | Static result | Action after DB verification |
| --- | --- | --- |
| `POST /super-admin/hospital-registrations` | Existing | Preserve and verify five-step semantics |
| `GET /super-admin/hospitals` | Existing surface must be confirmed | Reuse existing list endpoint or add compatible route |
| `GET/PUT /super-admin/hospitals/{id}` | Organization management exists | Confirm Super Admin authorization and response shape |
| `POST /super-admin/branch-setup` | Existing surfaces use branch registration/onboarding names | Add alias only if frontend contract requires it |
| `GET /super-admin/hospitals/{id}/branches` | Branch/organization APIs exist | Confirm tenant-scoped query and pagination |
| `GET/PUT /super-admin/hospitals/{id}/url` | No confirmed dedicated URL controller | Implement only after `organizations.slug` schema check |
| `POST /auth/owner/setup-password` | Invitation acceptance exists under `/invitations` | Preserve existing token flow or add compatibility route |
| `POST /owner/branches/{id}/admin-invitations` | Existing invitation families exist | Confirm branch-scoped admin contract before adding route |
| `POST /super-admin/branches/{id}/authorize` | Existing onboarding authorization action exists | Confirm exact path and state guard |
| `POST /subscriptions/{id}/activate` | Existing subscription activation exists | Verify first-authorized-admin-login idempotency |
| `GET /super-admin/hospitals/{id}/timelines` | No confirmed timeline controller | Build read service from existing audit/workflow records |
| `GET /super-admin/emails` | Notification logs exist | Confirm whether they provide email outbox semantics |

## Confirmed contract gaps

1. `OnboardingAdminInvitationPage.jsx` previously referenced Hospital Admin
   invitation/replacement routes with no matching backend mappings. The page is
   currently fail-closed; it must not be re-enabled until a backend-owned JWT,
   identity, branch, role, expiry and replay contract exists.
2. The earlier audit identified direct bearer-header callers in
   `PendingTasksReviewPage.jsx` and `BranchOperationsPage.jsx`. The current
   worktree version now uses the shared `apiFetch` transport; targeted regression
   tests are still required before this can count as runtime security evidence.
3. The earlier audit identified a separate Axios owner transport. The current
   `ownerPortalClient.js` now delegates to shared `apiFetch`; the remaining work is
   contract/error-path test coverage.
4. The proposed URL lifecycle has no confirmed dedicated URL controller or URL
   history model. Do not create URL tables until the actual schema and audit
   requirements are verified.
5. Timeline endpoints are not confirmed as a complete API family. Start with
   query/read services over existing records; introduce event storage only when
   state history cannot be reconstructed safely.

## Security contract to preserve

Every protected mutation must enforce all applicable checks server-side:

- JWT is present, valid and unexpired.
- Role is permitted for the operation.
- `organizationId` belongs to the authenticated actor.
- `branchId` is assigned to the actor when branch scope applies.
- Current workflow state allows the transition.
- Idempotency key prevents duplicate business effects.
- Audit record contains actor, scope, action, outcome and correlation ID.

## Static implementation boundary

Safe to continue before database verification:

- API path and DTO contract comparison.
- Frontend caller migration to shared API transport.
- Controller authorization review.
- Error/status-code contract tests.
- Route-to-endpoint documentation.
- Timeline response contract design.

Not safe to implement before database verification:

- New Flyway migrations.
- New tables or indexes.
- Column renames or removals.
- URL state persistence changes.
- Invitation/outbox persistence redesign.

## Verification evidence required before closing this audit

- Flyway `info` output from the target database.
- Flyway `validate` succeeds.
- Actual table/column/constraint metadata export.
- Endpoint contract tests for registration, branch setup, invitation, approval and
  activation.
- Negative tests for wrong role, wrong tenant, wrong branch, expired token and
  duplicate request.
