# Business Logic Regression Report

Date: 2026-10-23

## Guardrails applied

Notification work was attached to existing notification APIs and inbox state. It does not change business service transitions. No branch approval, payment verification, invoice, subscription status/start date, invitation eligibility, appointment, clinical, billing or RBAC workflow was altered.

The only backend behavior adjustments in this audit are notification access semantics: another user’s private inbox cannot be read by passing a `userId` query parameter (including by a Super Admin), and bulk read ignores notifications already cleared by that recipient. These make recipient-specific Read/Clear semantics consistent with the stated notification requirements.

## Regression evidence

- Notification integration tests cover account and branch isolation, persistence after clear, subsequent notifications, unread count, and concurrent clear behavior.
- The added unit regression covers Super Admin cross-user list denial.
- No full unrelated business-module regression suite was run for this report. The notification-only tests are rerunning after the last backend changes; see `06-NOTIFICATION-TEST-RESULTS.md` for their result.

## Unrelated inconsistencies

The broad request catalog includes potential notifications for appointment, queue, admissions/discharge, lab/radiology, billing/refund, security and subscription transitions. Current notification publisher call sites do not cover these. They are not silently implemented because recipient, event, consent, urgency, deduplication and volume policies are not established by the existing notification module. Existing business logic remains unchanged.

