# HMS SaaS Hospital Admin Onboarding Blocker

Reviewed: 2026-11-11

## Expected

Hospital Admin invitation, replacement, and emergency-recovery onboarding must
use a backend-owned contract that validates invitation identity, organization,
branch, role, workflow state, account activation, and JWT issuance. A frontend
page must not grant access by writing a local object without a token.

## Confirmed root cause

The previous
[OnboardingAdminInvitationPage.jsx](../../frontend/src/roles/hospital-admin/pages/OnboardingAdminInvitationPage.jsx)
called these routes, but no matching backend controller mappings were found:

- `GET /api/v1/hospital-admin/invitations/{invitationId}`
- `POST /api/v1/hospital-admin/invitations/{invitationId}/accept`
- `POST /api/v1/hospital-admin/replacements/{replacementId}/accept`
- `POST /api/v1/hospital-admin/emergency-recovery/{emergencyRecoveryId}/accept`

The previous page also wrote `hms-hospital-admin-auth` without an access token
and navigated to the protected workspace. Replacement and emergency-recovery
logic exists only in frontend demo/test services; it is not a verified backend
contract.

## Applied safe fix

The unsupported receiver route is now fail-closed. It renders an explicit
unavailable state and performs no API call, local-auth write, simulated login,
or protected-workspace navigation. Owner links and demo services were not
deleted or changed, and no backend endpoint was invented.

The Hospital Owner emergency replacement component is also fail-closed. Its
previous `/api/v1/super-admin/onboarding/{hospitalId}/emergency-*` mutations
were removed because no verified backend mapping exists for an Owner-scoped
emergency workflow. The component now reports that the capability is
unavailable instead of invoking a Super Admin endpoint from an Owner screen.

Hospital Admin notification actions were also aligned: the UI no longer offers
`Mark Unread`, because the backend exposes no matching unread endpoint. The
supported read, read-all, clear, and clear-all actions remain available.

## Verification evidence

- Targeted ESLint for the page: pass, zero errors and zero warnings.
- Targeted ESLint for the Owner emergency replacement component: pass.
- Targeted ESLint for the Hospital Admin notification list: pass with no new
  errors; two pre-existing unused-variable warnings remain in that component.
- Frontend production build: pass.
- Frontend `npm test`: Node tests `141/141` passed and 9 Vitest files with
  `16/16` assertions passed. The previously observed `window is not defined`
  teardown error from `NotificationsCenterPage.test.jsx` was not reproduced in
  the latest targeted or full run.
- Database data, Flyway migrations, backend controllers, and GitHub workflows:
  unchanged.

## Remaining decision

The real workflow remains blocked until an approved backend contract is defined
and implemented. That contract must include JWT/account activation plus tests
for identity mismatch, expiry, replay, cross-organization, cross-branch,
wrong-role, and missing-token cases. The page must not be re-enabled before
those checks pass.

## Q31 status

`FAIL-CLOSED / BLOCKED`: unauthenticated access is prevented genuinely, but
the actual onboarding workflow is not yet available.
