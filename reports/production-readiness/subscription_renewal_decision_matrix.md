# HMS SaaS — Subscription Renewal Product Rules Decision Matrix

## Priority: P0 — Product decision
## Source: RA-005_PRODUCT_RULES_APPROVAL.md, SUB-H-002

## Current State
- **SUB-H-002**: Deferred — No approved product business rules for renewal pricing, invoice generation, or payment gateway integration
- **Existing code**: Manual transition endpoints (activate/pause/resume/cancel) in SubscriptionController
- **Existing state machine**: SubscriptionStateTransitionPolicy allows: TRIAL→ACTIVE, ACTIVE↔PAUSED↔EXPIRED↔CANCELLED
- **SubscriptionExpiryJob**: @Scheduled with tenant-context, audit

## Decision Matrix — All Options

| Decision | Options | Existing Implementation | Recommended Technical Approach | Risk | Owner | Approval Status | Required Code Changes | Acceptance Tests |
|----------|---------|------------------------|--------------------------------|------|-------|-----------------|----------------------|-------------------|
| **Pricing** | Monthly, Annual, Flat, Per-user/Per-bed | None (no pricing defined) | Define price types in Plan entity; implement tiered pricing per hospital bed/bed count; support both models | Medium | Product Management | BLOCKED_PRODUCT_DECISION | Add price model field to Plan; implement pricing calculation logic | Test both monthly and annual pricing calculations; verify per-user/per-bed billing |
| **Trial Duration** | Fixed days (7/14/30/90), Indefinite, Custom per plan | trialEndAt calculated from plan.trialDays (already in code) | Keep existing trial calculation; document default of 30 days per plan | Low | Product Management | — | Already implemented via plan.getTrialDays() | Test trial end date calculation with various trialDays values |
| **Trial Extension** | Allowed, Not allowed, Conditional | No mechanism currently | Add trial extension endpoint/service method; define max extensions per policy | Medium | Product Management | BLOCKED_PRODUCT_DECISION | Add extension method to SubscriptionService; update transitionPolicy | Test trial extension flow; verify audit logging |
| **Grace Period** | None, Fixed days (3/7/14/30), Trial-period grace | No grace period code exists | Add grace period field to Subscription; implement status transition window after expiry | Medium | Product Management | BLOCKED_PRODUCT_DECISION | Add gracePeriodEnd to Subscription; modify transitionPolicy for grace period window | Test expiry + grace period; verify access continues during grace period |
| **Invoice Creation** | Auto, Manual, On-demand | Manual transition endpoints exist; no auto-invoice | Implement auto-invoice generation on status transition to ACTIVE; add on-demand invoice endpoint | Medium | Billing Lead | — | Add invoice creation on ACTIVATE transition; add /invoices/generate endpoint | Test auto-invoice on ACTIVATE; test on-demand invoice generation |
| **Payment Retry** | Automatic, Manual, Disabled | No retry mechanism exists | Implement automatic payment retry with configurable intervals; add retry count tracking | High | Billing Lead | BLOCKED_PRODUCT_DECISION | Add retry mechanism; integrate with payment gateway; add payment attempt tracking | Test failed payment retry flow; verify idempotent re-runs |
| **Payment Gateway Selection** | Stripe, Mollay, Razorpay, Manual Integration | No gateway integrated | Select one gateway; configure secret in Secret Manager (HMS_PAYMENT_WEBHOOK_SECRET); implement signature verification | High | Product Management | BLOCKED — no gateway selected | Integrate chosen gateway; add webhook signature verifier; configure Secret Manager | Test signed webhook callbacks from chosen gateway; verify replay rejection |
| **Failed Renewal** | Mark expired, Suspend, Cancel, Notification only | Subscription can be set to EXPIRED/CANCELLED | Define behavior: (1) Mark expired, (2) Suspend after grace period, (3) Notify hospital access loss | Medium | Product Management | BLOCKED_PRODUCT_DECISION | Implement suspension behavior; notify hospital access loss; add notification job | Test expiry → suspension transition; verify tenant access affected |
| **Suspension Behavior** | Hospital access limited, Read-only, Blocked | No suspension logic exists | Implement suspension: revoke full access; allow read-only view of records; restore on ACTIVE | Medium | Product Management | BLOCKED_PRODUCT_DECISION | Add suspension flag; modify access control for suspended subscriptions | Test suspension → access denial; test restoration → access resumption |
| **Hospital Access After Expiry** | Denied, Limited, Full | Current code allows transitions to EXPIRED/CANCELLED | Define: after expiry, access revoked or limited per policy; implement access control check per API | High | Product Management | BLOCKED_PRODUCT_DECISION | Add access control for expired subscriptions; modify DocumentService/ReportExportTokenService | Test expired tenant access denial; verify cross-tenant isolation preserved |
| **Notification Reminders** | Email/SMS, In-app, None | Notification worker exists (initial-delay, batch) | Add renewal reminder notifications (30/7/1 days before expiry); add expiry notification | Medium | Ops | — | Add scheduled job for renewal reminders; integrate with notification gateway if enabled | Test reminder notifications at 30/7/1 day marks; verify template rendering |
| **Refunds** | Allowed, Partial, Not allowed | No refund mechanism exists | Define refund policy; implement refund authorization; correlate with payment transaction | High | Billing Lead | BLOCKED_PRODUCT_DECISION | Add refund endpoint; integrate with payment gateway; audit refund logging | Test refund authorization; verify idempotent re-runs; audit log verification |
| **Discounts** | Percentage, Fixed amount, Promo codes, None | No discount infrastructure exists | Add discount field to Plan; implement discount calculation; support promo codes | Medium | Product Management | BLOCKED_PRODUCT_DECISION | Add discount to Plan/entity; implement discount calculation in billing | Test discount application; verify proration with discount |
| **Proration** | Full, Partial, None | No proration code exists | Define proration rule for plan upgrades/downgrades mid-cycle; implement in billing cycle | Medium | Product Management | BLOCKED_PRODUCT_DECISION | Add proration logic mid-cycle; integrate with invoice generation | Test mid-cycle plan change; verify proration calculation |
| **Tax Implications** | Tax-inclusive, Tax-excluded, Regionale | No tax calculation exists | Integrate tax engine (optional); document that tax treatment is jurisdiction-dependent | High | Legal Counsel | BLOCKED_HUMAN_APPROVAL | If required: integrate tax service; add tax fields to invoice | Test tax calculation if engine available; document jurisdiction decisions |
| **Manual Override** | Allowed, Not allowed | Administrator endpoints exist (activate/pause/resume/cancel) | Keep existing manual override endpoints; document that they are supported | Low | Product Management | — | Maintain existing controller endpoints | Test manual transition endpoints; verify audit logging |
| **Billing Audit** | Required, Optional, Not required | AuditService records status changes | Implement audit entries for all status transitions; ensure immutability | Low | Security | — | Add audit entries for all renewal-related transitions | Test audit entries for all status changes; verify tamper-evidence |
| **Data Protection After Expiry** | Retain, Delete, Anonymize | No policy defined | Define data retention policy for subscription data after expiry; implement automatic cleanup or anonymization | High | Legal Counsel | BLOCKED_HUMAN_APPROVAL | Define and implement per jurisdiction requirements | Test data retention/deletion after expiry; verify compliance with jurisdiction |

## Product Decision Required

The following **must be decided by Product Management** before implementation:

1. **Pricing model**: Monthly vs Annual vs Per-user/Per-bed — define in Plan entity
2. **Grace period**: If yes, duration and behavior (suspend, deny access, retain data)
3. **Payment gateway**: Select one (Stripe, Mollay, Razorpay, manual integration); affects webhook configuration
4. **Renewal behavior**: Automatic renewal enabled or manual only
5. **Suspension**: What happens when subscription expires — access revoked, limited, or read-only
6. **Refund policy**: Whether refunds are allowed and under what conditions
7. **Tax handling**: Whether tax calculation is required and which jurisdiction rules apply
8. **Discount and proration**: Whether mid-cycle plan changes support proration and discounts
9. **Notification reminders**: Type and timing of renewal/expiry notifications
10. **Data protection after expiry**: Retain, delete, or anonymize subscription data after expiry

## Reduced-Scope Acceptance Criteria (If Approved: Manual Renewal Only)

If the product owner decides on **manual renewal for the initial release**, the acceptance criteria are:

| Criterion | Description |
|-----------|-------------|
| Manual activate endpoint | `@PostMapping("/{id}/activate")` returns 200 with ACTIVE status; requires administrator; transitions via state policy |
| Manual pause endpoint | `@PostMapping("/{id}/pause")` returns 200 with PAUSED status; requires administrator; valid from ACTIVE or TRIAL |
| Manual resume endpoint | `@PostMapping("/{id}/resume")` returns 200 with ACTIVE status; requires administrator; valid from PAUSED |
| Manual cancel endpoint | `@PostMapping("/{id}/cancel")` returns 200 with CANCELLED status; sets cancelledAt timestamp |
| SubscriptionExpiryJob | @Scheduled job runs with tenant-context and audit; validates status transitions per policy |
| Idempotency | Re-running transitionStatus with same status is safe; V26 ON CONFLICT DO NOTHING for seed data |
| Invoice generation | Manual invoice generation endpoint available; correlates with subscription ID and amount |
| Notification | Renewal expiry notifications sent via notification worker (if enabled) |
| Audit logging | All status transitions audited via AuditService with subscription ID, organization, and branch |

## Acceptance Criteria (Full Implementation — Not Yet Approved)

These require product owner decision before implementation:

| Milestone | Required Work | Acceptance Evidence |
|-----------|--------------|---------------------|
| **READY_FOR_APPROVAL** | All business options and implications documented in decision matrix | Matrix complete; all options assessed; risks documented |
| **APPROVED** | Real product-owner decision documented for all items | Owner sign-off on all decisions; approval in RA-005 |
| **IMPLEMENTED** | Approved rules reflected in tested code | Code changes pass tests; all acceptance criteria met |
| **STAGING_VERIFIED** | Authorized sandbox renewal flow passes | Sandbox environment delivers genuine renewal flow; callback verification |

## Current Implementation Status

| Component | Status | Notes |
|-----------|--------|-------|
| **Activation** | IMPLEMENTED | `@PostMapping("/{id}/activate")` exists; transitions to ACTIVE via state policy |
| **Pause** | IMPLEMENTED | `@PostMapping("/{id}/pause")` exists; transitions to PAUSED |
| **Resume** | IMPLEMENTED | `@PostMapping("/{id}/resume")` exists; transitions to ACTIVE from PAUSED |
| **Cancel** | IMPLEMENTED | `@PostMapping("/{id}/cancel")` exists; sets cancelledAt; transitions to CANCELLED |
| **Expiry Handling** | PARTIAL | SubscriptionExpiryJob implemented; state transitions: EXPIRED/CANCELLED |
| **Invoice Generation** | NOT IMPLEMENTED | No auto-invoice; manual generation required |
| **Payment Retry** | NOT IMPLEMENTED | No retry mechanism; depends on gateway integration |
| **Gateway Selection** | BLOCKED | No provider selected; need Secret Manager config for HMS_PAYMENT_WEBHOOK_SECRET |
| **Grace Period** | NOT IMPLEMENTED | No grace period code; depends on product decision |
| **Suspension** | NOT IMPLEMENTED | No suspension logic; depends on product decision |
| **Branch/Ownership** | VERIFIED | Organization/branch scoping verified via 733 tests; all requirePermission + requireOrganizationMatch |

## Approval Status

- **RA-005**: READY_FOR_REVIEW — Product decision document complete; approval pending Product Manager
- **SUB-H-002**: DEFERRED_PRODUCT_DECISION — No approved business rules; manual transition endpoints exist as workaround

## Next Actions

1. **Product team**: Define all business rules and pricing model; record explicit approval for RA-005
2. **Backend team**: Implement approved rules in code; add regression tests for each transition
3. **Billing team**: Implement invoice generation and payment gateway integration per decided gateway
4. **Legal**: Review tax implications and data protection requirements if relevant
5. **Update RA-005**: Record product decision and enable change status from READY_FOR_REVIEW to APPROVED

## Failure Escalation

If product decisions cannot be made:
- Mark BLOCKED_PRODUCT_DECISION in tracking
- Continue with manual transition endpoints as workaround
- Defer automatic renewal and payment gateway integration
- Record all deferred decisions with rationale for future sprint