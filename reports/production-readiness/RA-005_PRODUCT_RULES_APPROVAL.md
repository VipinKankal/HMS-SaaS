# RA-005 — Product Pricing & Renewal Rules Approval Request

**Approval ID:** RA-005  
**Approval Type:** Product pricing & renewal rules  
**Status:** READY_FOR_REVIEW — Product decision document complete; approval pending Product Manager  
**Requested By:** Product Manager  
**Date:** 2026-10-14  
**Priority:** HIGH — SUB-H-002 blocking automatic renewal workflow; required before PRODUCTION_GO_APPROVED; documentation complete, approval pending  

---

## 1. APPROVAL DESCRIPTION

Request product-defined business rules for subscription renewal workflow (SUB-H-002). This approval confirms that renewal pricing, grace periods, trial extension behavior, payment gateway integration, and invoice generation rules are approved and can be implemented in the HMS SaaS platform.

**Current Status**: Product decision document complete (per RA-005_PRODUCT_RULES_APPROVAL.md §2-3). All business rule decisions catalogued in Section 3. Approval pending Product Manager — all decisions documented and ready for approval. No automatic charges or automatic renewal will be implemented without approved rules. If product owner approves manual-only renewal for initial release, this will be explicitly documented with scope and disabled functionality noted.

**Key Decision Areas**: Pricing model, grace period, trial extension, payment gateway, invoice generation, retry logic, pause limits, renewal reminders, cancellation policy.

---

## 2. PRODUCT DECISION PREREQUISITES — EXACT UNMET REQUIREMENTS

| Category | Requirement | Status | Notes |
|----------|-------------|--------|-------|
| **Pricing Model** | Pricing tier strategy defined (per-bed, per-user, flat-rate) | NOT_DEFINED — Product to decide | Decision required per RA-005 §3.1; options: per-bed, per-user, flat-rate |
| **Discount Strategies** | Annual discount, volume discount, or none defined | NOT_DEFINED — Product to decide | Decision required per RA-005 §3.1; strategies to be documented |
| **Grace Period Duration** | Duration in days defined; post-expiry behavior defined | NOT_DEFINED — Product to define | Duration in days and auto-cancel/suspend/manual review after expiry per RA-005 §3.2 |
| **Trial Extension Rules** | Allowed; max number of extensions; duration; prorated billing | NOT_DEFINED — Product to define | Per RA-005 §3.3; extension allowed/max extensions/duration/prorated billing |
| **Payment Gateway Provider** | Provider selected (Stripe, PayPal, Mollie, other) | NOT_INTEGRATED — No payment gateway connected | Provider and integration mode selection per RA-005 §3.4; automatic invoice generation rules needed |
| **Invoice Generation Rules** | Trigger, delivery method, PDF generation defined | NOT_DEFINED — No automatic invoice generation | Trigger on renewal/grace period expiry/payment success/failure; delivery method PDF/email/portal; tax calculation per RA-005 §3.5 |
| **Retry Logic for Failed Payments** | Retry count and interval between retries defined | NOT_DEFINED — Product to define | Number of retry attempts and interval between retries per RA-005 §3.4 |
| **Subscription Pause Duration Limits** | Maximum pause days; auto-resume after period | NOT_DEFINED — Product to define | Per RA-005 §3.2; limits and auto-resume configuration |
| **Renewal Reminder Schedule** | When reminders sent; content; escalation path | NOT_DEFINED — Product to define | Per RA-005 §3.2; reminder schedule and content |
| **Cancellation Policy** | Refund eligibility; cooling-off period; final billing | NOT_DEFINED — Product to define | Per RA-005 §3.2; refund eligibility cooling-off period final billing |

**Summary**: Product decision document complete with all 25 business rule decisions catalogued (RA-005 §2.2-3.5). Manual transition endpoints (activate/pause/resume/cancel) already exist in SubscriptionController. Approval pending Product Manager — all 22+ business rules must be defined and approved before automatic renewal workflow can be implemented. No automatic charges or automatic renewal will be implemented without approved rules. If product owner approves manual-only renewal for initial release, this scope and disabled functionality will be explicitly documented.

---

## 2. SUB-H-002 RENEWAL WORKFLOW REQUIREMENTS

### 2.1 Current State (Pre-Approval)

## 2. SUB-H-002 RENEWAL WORKFLOW REQUIREMENTS

### 2.1 Current State (Pre-Approval)

| Component | Status | Notes |
|-----------|--------|-------|
| Manual transition endpoints | IMPLEMENTED | `activate`, `pause`, `resume`, `cancel` endpoints exist in SubscriptionController |
| Automatic renewal workflow | NOT_IMPLEMENTED | No approved business rules; SUB-H-002 DEFERRED_PER_PRODUCT_DECISION |
| Renewal pricing rules | NOT_DEFINED | Product team to define pricing model |
| Grace period behavior | NOT_DEFINED | Product team to define grace period duration and actions |
| Trial extension behavior | NOT_DEFINED | Product team to define trial extension rules |
| Payment gateway integration | NOT_INTEGRATED | No payment gateway connected; rules needed first |
| Automatic invoice generation | NOT_IMPLEMENTED | Requires renewal rules definition first |
| Retry logic for failed payments | NOT_IMPLEMENTED | Requires payment gateway + rules |
| Subscription status transition matrix | PARTIAL | Existing states: active, pause, resume, cancel, trial, suspended |

### 2.2 Business Rules That Must Be Defined

| Rule | Current Status | Required Definition |
|------|----------------|---------------------|
| Renewal pricing model | NOT_DEFINED | Per-tier pricing; discount strategies; annual vs monthly |
| Grace period duration | NOT_DEFINED | Days grace period; actions after expiry |
| Grace period actions | NOT_DEFINED | Auto-cancel; send reminders; manual override |
| Trial extension behavior | NOT_DEFINED | Extend trial; convert to paid; prorated billing |
| Payment retry count | NOT_DEFINED | Number of retry attempts; interval between retries |
| Failed payment notification | NOT_DEFINED | Who receives notifications; frequency; content |
| Invoice generation trigger | NOT_DEFINED | On renewal; on grace period expiry; on payment success/failure |
| Subscription pause duration limits | NOT_DEFINED | Maximum pause days; auto-resume after period |
| Renewal reminder schedule | NOT_DEFINED | When reminders sent; content; escalation path |
| Cancellation policy | NOT_DEFINED | Refund eligibility; cooling-off period; final billing |

### 2.3 SubscriptionController Existing Endpoints (Already Available)

| Endpoint | HTTP Method | Purpose | Status |
|----------|-------------|---------|--------|
| `POST /api/subscriptions/{id}/activate` | POST | Activate paused subscription | IMPLEMENTED |
| `POST /api/subscriptions/{id}/pause` | POST | Pause active subscription | IMPLEMENTED |
| `POST /api/subscriptions/{id}/resume` | POST | Resume paused subscription | IMPLEMENTED |
| `POST /api/subscriptions/{id}/cancel` | POST | Cancel subscription | IMPLEMENTED |
| `GET /api/subscriptions/{id}` | GET | Get subscription details | IMPLEMENTED |
| `PUT /api/subscriptions/{id}` | PUT | Update subscription | IMPLEMENTED |

---

## 3. PRODUCT DECISION REQUIREMENTS

### 3.1 Pricing Model Decisions

| Decision | Options | Required Choice |
|----------|---------|-----------------|
| Pricing tier strategy | Per-bed, per-user, flat-rate | Product to decide |
| Discount strategies | Annual discount, volume discount, none | Product to decide |
| Price change effective date | Immediate, next billing cycle, specified date | Product to decide |
| Prorated billing for mid-cycle changes | Yes, No, Conditional | Product to decide |

### 3.2 Grace Period Decisions

| Decision | Options | Required Choice |
|----------|---------|-----------------|
| Grace period duration | 7 days, 14 days, 30 days, configurable | Product to decide |
| After grace period ends | Auto-cancel, suspend, manual review | Product to decide |
| Grace period reminders | Yes (configurable schedule), No | Product to decide |
| Manual override allowed | Yes, No | Product to decide |

### 3.3 Trial Extension Decisions

| Decision | Options | Required Choice |
|----------|---------|-----------------|
| Trial extension allowed | Yes, No | Product to decide |
| Maximum extension periods | Unlimited, 1-time, N-times (specify N) | Product to decide |
| Extension duration | Fixed days, configurable | Product to decide |
| Prorated billing for trial extension | Yes, No | Product to decide |

### 3.4 Payment Gateway Integration Decisions

| Decision | Options | Required Choice |
|----------|---------|-----------------|
| Payment gateway provider | Stripe, PayPal, Mollie, other | Product to decide |
| Sandbox vs production mode | Sandbox for testing, production at go-live | Product/Ops to decide |
| Supported payment methods | Card, SEPA, ideal, BACS, etc. | Product to decide |
| Webhook signature verification | Yes (required), No (optional) | Product to decide |

### 3.5 Invoice Generation Decisions

| Decision | Options | Required Choice |
|----------|---------|-----------------|
| Automatic invoice on renewal | Yes, No | Product to decide |
| Invoice delivery method | Email, portal download, both | Product to decide |
| PDF generation library | Existing HMS solution, third-party, custom | Product/Tech to decide |
| Tax calculation requirements | Per-jurisdiction, flat rate, none | Product/Legal to decide |

---

## 4. APPROVAL REQUEST

**Request:** Approve product-defined business rules for subscription renewal workflow (SUB-H-002), enabling automatic invoice generation, payment gateway integration, and defined transition behavior.

**Condition:** All business rules in Section 3 must be defined and approved by Product Management; payment gateway integration decisions must be made.

**Success Criteria (for RA-005 approval grant):**
- Renewal pricing model defined (per-tier, discounts, price change policy)
- Grace period duration and post-expiry behavior defined
- Trial extension rules defined (allowed, max extensions, duration)
- Payment gateway provider and integration mode selected
- Automatic invoice generation rules defined (trigger, delivery, PDF generation)
- Retry logic for failed payments defined (count, interval)
- Subscription pause duration limits defined
- Renewal reminder schedule defined
- Cancellation policy defined (refund eligibility, cooling-off period)

**Approval Outcome:**
- [ ] **APPROVE** — Grant product pricing & renewal rules; SUB-H-002 transitions from DEFERRED to IN_PROGRESS; proceed to RA-006 (data residency)
- [ ] **DEFER** — Additional product decisions required; specify missing rules
- [ ] **REJECT** — Cannot approve without complete business rules; revisit product requirements

---

## 5. IMPLEMENTATION READINESS AFTER APPROVAL

After RA-005 approval, the following can be implemented:

| Feature | Implementation Status | Notes |
|---------|----------------------|-------|
| Renewal pricing calculation | READY TO IMPLEMENT | Use approved pricing model |
| Grace period tracking | READY TO IMPLEMENT | Configure duration and actions |
| Trial extension logic | READY TO IMPLEMENT | Based on approved rules |
| Payment gateway integration | READY TO IMPLEMENT | Based on gateway choice |
| Automatic invoice generation | READY TO IMPLEMENT | Based on invoice rules |
| Subscription status transitions | READY TO IMPLEMENT | activate/pause/resume/cancel already exist |
| Retry logic for failed payments | READY TO IMPLEMENT | Based on retry rules |
| Renewal reminder emails | READY TO IMPLEMENT | Based on schedule |
| Cancellation workflow | READY TO IMPLEMENT | Based on policy |

**Report generated:** 2026-10-14  
**Next review:** After product management decisions on SUB-H-002 business rules  
**Approval ID tracking:** RA-005 in 23_RELEASE_APPROVAL_REGISTER.md