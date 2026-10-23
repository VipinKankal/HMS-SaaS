# Add New Branch Workflow — Final Report

**Date:** 2026-10-22  
**Scope:** Hospital Owner branch onboarding, conditional site verification, Super Admin review, manual payment review, branch-specific admin invitations, and first-login subscription start.

## 1. Existing Backend Audit

The repository already had a branch onboarding module, a separate invitation service, SaaS invoices/payments, owner alerts/dashboard APIs, subscription access checks, and an Admin login path. The prior onboarding flow created an inactive branch and pending subscription, but it assumed site verification/payment activation too broadly and started subscription periods on payment callbacks. Invitation creation also needed a stricter payment/visit eligibility gate.

## 2. Existing Frontend Audit

The owner Add Branch form, owner Alerts & Notifications page, Super Admin Branch Management page, invitation API, and TanStack Query integration were already present. Branch Management previously had no complete manual verification workflow. Owner notifications now refresh onboarding data from the backend and render lifecycle updates from the stored onboarding/payment/invitation state; no demo notification rows were added.

## 3. Implemented Features

- Owner branch submission saves the branch, subscription, and onboarding record under the authenticated organization.
- Site visit is conditional: a SPECIAL/COMPLEX setup or declared capacity above a selected plan’s configured bedCapacity, maxBeds, or capacity limit requires verification. Normal setups without a detected mismatch can proceed without a visit.
- Super Admin can schedule a required visit, assign a verifier, record verified capacity/report/recommended plan, and approve the branch for payment.
- Owner submits transaction and receipt references; Super Admin manually approves or rejects the payment.
- Gateway success callbacks cannot bypass manual verification for onboarding invoices.
- A verified payment sets subscription status to ACTIVE_PENDING_START; start_at remains null.
- An eligible owner can invite a Hospital Admin for that branch after manual payment verification and any required visit.
- The invitation service prevents a second pending/accepted Hospital Admin invitation on a branch.
- The first successful Hospital Admin login starts only subscriptions for that user’s assigned branches. The subscription end date follows the plan billing cycle. Subsequent logins preserve the original start date.
- A Super Admin can mark a client as not interested with a required reason. The onboarding becomes INCOMPLETE, and the branch is made inactive to prevent invitation through legacy invitation routes. Payment and invoice records are retained.
- Owner Alerts & Notifications lists visit, payment, invitation, first-login, subscription-start, and incomplete-onboarding updates sourced from backend state.

## 4. API Audit and Integration

| Feature | Actual backend mapping | Frontend integration | Status |
|---|---|---|---|
| Add New Branch | POST /api/v1/owner/onboarding | Owner Add Branch form | Integrated |
| Owner onboarding data | GET /api/v1/owner/onboarding | Alerts and branch setup state | Integrated |
| Super Admin branch queue | GET /api/v1/owner/onboarding/management | Branch Management | Integrated |
| Branch details | GET /api/v1/owner/onboarding/management/{id} | Management details | Existing endpoint |
| Visit scheduling | POST /api/v1/owner/onboarding/{id}/schedule-visit | Schedule Visit dialog | Integrated |
| Visit verification/report | POST /api/v1/owner/onboarding/{id}/complete-visit | Submit Visit Report dialog | Integrated |
| Approval for payment | POST /api/v1/owner/onboarding/{id}/activate and /approve | Approve for Payment action | Integrated; does not start subscription |
| Payment initiation | POST /api/v1/owner/onboarding/{id}/payment | Owner payment flow | Integrated |
| Owner payment proof | POST /api/v1/owner/onboarding/{id}/submit-payment | Transaction ID and receipt form | Added and integrated |
| Manual payment decision | POST /api/v1/owner/onboarding/management/{id}/verify-payment | Super Admin Verify Payment dialog | Added and integrated |
| Client interest | POST /api/v1/owner/onboarding/management/{id}/client-interest | Super Admin Client Interest dialog | Added and integrated |
| Hospital Admin invitation | POST /api/v1/owner/onboarding/{id}/invitation | Owner notification details | Existing endpoint, eligibility enforced |
| Invitation management/resend | Existing /api/v1/invitations endpoints | Owner Alerts & Notifications details | Reused |
| First-login activation | Existing POST /api/v1/auth/login success path calls the subscription activation service | Hospital Admin authentication | Integrated |
| Owner alerts | Existing GET /api/v1/owner/alerts; onboarding lifecycle details from GET /api/v1/owner/onboarding | Owner Alerts & Notifications | Integrated; avoids the generic notifications endpoint that returned 403 in the reported owner session |

## 5. Database Changes

Added Flyway migration V52__branch_onboarding_verification_and_first_login.sql. It is additive and does not reset or delete data.

- branch_onboarding: visit requirement/verifier, verified capacity/report, recommended plan, payment submission and verification metadata, client interest/reason, and onboarding status.
- saas_payments: receipt reference, submission timestamp, verification timestamp/user/notes.
- subscriptions.start_at: nullable until the first eligible Hospital Admin login.
- Added an index for visit-required workflow lookups.

## 6. Files Changed for This Workflow

**Backend:** BranchOnboardingController, onboarding request/response DTOs, BranchOnboarding, BranchOnboardingRepository, BranchOnboardingService, SaasPayment, SaasPaymentService, SaasPaymentTransactionRepository, Subscription, SubscriptionActivationRequestService, HospitalOwnerInvitationRepository, and HospitalOwnerInvitationService. Migration: V52__branch_onboarding_verification_and_first_login.sql.

**Frontend:** owner.api.js, OwnerBranches.jsx, OwnerBranchManagement.jsx, OwnerManagementPages.jsx, Super Admin BranchManagementPage.jsx, BranchCard.jsx, BranchActionDialogs.jsx, and the existing subscription view integration.

**Regression tests:** Flow03HospitalOwnerBackendIntegrationTests and Flow01Flow02EndToEndIntegrationTests.

## 7. Super Admin Branch Management

Branch Management reads management records from the backend and presents hospital/branch, selected plan, declared and verified capacity, visit requirement/status, assigned verifier, payment proof/status, and client-interest status. Actions persist visit scheduling, visit reports, payment decisions, and client-interest decisions through the mapped APIs.

## 8. Hospital Owner Alerts & Notifications

Alerts refresh the owner’s onboarding state every 15 seconds and on window focus. Entries are built from the persisted branch onboarding/payment/invitation state and include visit request/schedule/report, payment pending/verified, invitation available/sent, first admin login, subscription start, and incomplete onboarding. Detail views show branch and lifecycle/payment information; the invite action appears only when the backend response marks the onboarding eligible.

## 9. Manual Payment Verification

Payment submission stores the transaction ID and receipt reference without marking the payment successful. Super Admin verification stores the decision, verifier, timestamp, and notes, and updates the payment/invoice/transaction records. Rejected payments remain locked from invitation; owners can start a retry through the existing payment initiation flow. A successful decision unlocks the invitation while keeping the subscription start date empty.

## 10. Subscription First-Login Activation

The successful Hospital Admin login path calls SubscriptionActivationRequestService. It uses the authenticated user’s organization and assigned branch IDs, locks eligible subscription rows, and starts only matching ACTIVE_PENDING_START subscriptions whose payment was verified and invitation exists. Start/end dates are recorded once. Hospital Owner login and failed login do not start subscriptions.

## 11. Client Not Interested

A Super Admin decision requires a reason and stores NOT_INTERESTED plus INCOMPLETE. Incomplete onboarding blocks payment verification and invitation. Existing invoices, payments, and onboarding history are preserved.

## 12. Test Results

- Backend focused PostgreSQL integration/regression suite: **23 tests passed, 0 failures, 0 errors**. It covered branch onboarding, owner invitation, conditional visit verification, manual payment, first Admin login activation/idempotency, client-not-interested blocking, SaaS payment, and subscription access.
- Test command used backend/scripts/Test-Postgres.ps1 with a new temporary loopback PostgreSQL cluster; the existing database was not used or modified.
- Frontend npm run build: **passed**. Vite reports the existing bundle-size advisory (main JavaScript bundle is about 908 kB minified).

## 13. Remaining Limitations

- Notification cards are derived from current persisted onboarding/payment/invitation state; there is no separate append-only onboarding event-history table. Read/unread overrides for these derived cards remain in browser local storage, while existing backend notification records keep their existing read behavior.
- The capacity mismatch evaluator recognizes configured numeric bedCapacity, maxBeds, or capacity limits in enabled plan feature limitsJson. Plans without such configured limits use the explicit special-verification flag.
- Recommended plan selection currently persists the selected plan UUID from the Super Admin report dialog; a plan-name picker can be added if the product wants a curated recommendation UI.
- Verification is manual by design. This implementation does not connect to a live payment gateway or attempt automatic payment proof validation.

