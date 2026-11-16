# Subscriptions and Hospital Admins integration notes

These two pages retain the existing Hospital Owner navigation styling and layout. All Branches was subsequently removed from the Owner navigation at the user request. Each page has one JSX file and one CSS file. Both use MUI, Lucide and TanStack Query; Admin invitations use the existing React Hook Form, Zod and toast dependencies. Axios adapters reference inspected Spring Boot routes only. The installed React Router 7 is preserved. Tailwind is not configured and was not introduced.

## Demo and authorization boundary

Both pages currently run in explicitly labelled Demo Mode using `ownerDemoContext` from `../../services/ownerPortalClient.js`. The frontend has no real authenticated principal or token acquisition flow. This context is a sample identity, not authentication. Production route protection must be wired to the actual authenticated HOSPITAL_OWNER session before API mode is enabled; Spring Boot ownership/RBAC checks remain mandatory. No backend source, authorization or migration is changed.

Subscriptions use a read-only illustrative catalog. Admins use four illustrative branches, persisted under `hms-owner-hospital-admins:v1:<encoded organization ID>`. Existing valid records are preserved, malformed records fail with a retryable error and are not overwritten, and mutations recheck current branch ownership and invitation eligibility. Demo invitations and resends do not send email, create real accounts or activate subscriptions. The Admin data is a four-branch sample, while the subscription catalog adds further lifecycle examples; these are not a unified live hospital registry.

The Admins-specific navy navigation override was removed at the user request. Sidebar styling is preserved and must not be redesigned. Eligible branches show an Admin Invitation button that opens the three-field form in a modal. The GitHub shortcut and topbar language flag were removed.

## Confirmed backend contracts

- `GET /api/v1/owner/subscriptions`: returns `ApiResponse<List<OwnerSubscriptionResponse>>`. Branch/plan IDs, status, visit allowance/consumption and period start/end are available. The service enforces HOSPITAL_OWNER and organization scope.
- `GET /api/v1/owner/onboarding/{onboardingId}/invitation`: exposes the invitation lock, saved admin email, invitation ID/status and timestamps.
- `POST /api/v1/owner/onboarding/{onboardingId}/invitation`: accepts only `{ email }`. The branch ID is resolved by the owned onboarding record. It must not be confused with an onboarding ID.
- `POST /api/v1/invitations/{invitationId}/resend`: uses the existing invitation ID, enforces pending status, a five-minute cooldown and account conflicts. The backend rotates/reissues the invitation and returns the authoritative new ID; a real client must use that returned ID thereafter. The local demo keeps one invitation record and increments its resend count, without creating another account.

### Gaps before enabling live mode

1. The subscription DTO does not supply Hospital Admin first-login/account details or an expiry-warning configuration. `PENDING` alone cannot prove that a subscription is ready and awaiting first login. The API mapper preserves it as `PENDING`; it does not fabricate `PENDING_ACTIVATION` or `PENDING_SETUP`. Those two codes are local demo display states only. Unknown first-login data is displayed as unavailable, not inferred from another event.
2. There is no complete Owner branch-admin projection combining names, account status, first-login timestamps and explicit invite/resend eligibility. Onboarding records and invitation status need an approved mapping with the branch/account source.
3. The invitation-create DTO does not accept an Admin Full Name. The demo validates and stores it locally; the API adapter sends only supported email data. The recipient's name is currently collected during backend invitation acceptance. A real implementation needs an approved persistence contract for an Owner-entered name.
4. No live requests are silently attempted, and no fake authentication/token is added. Construct an authenticated Axios client and replace the explicit demo service selection only after these gaps are resolved.

## Verification

Run from the frontend directory:

```sh
node --test --test-isolation=none src/roles/hospital-owner/services/ownerSubscriptionService.test.js src/roles/hospital-owner/services/hospitalOwnerAdminService.test.js
npm run build
```

The 17 focused tests cover derived counts, lifecycle separation, finite/unlimited/zero/missing limits, safe overage progress, date thresholds, combined filters, field validation, normalized emails, immutable branch association, duplicate accounts/invitations, ineligible/accepted/active states, resend cooldown and identity preservation, storage failures, tenant scoping and confirmed API route/response mapping.
