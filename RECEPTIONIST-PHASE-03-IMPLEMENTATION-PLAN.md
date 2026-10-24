# Receptionist Portal Phase 03 — Implementation Plan

The safe implementation order is registration/search, profile history, schedule and appointments, queue/check-in, IPD request/read workflows, billing/payment collection, worklist/tasks/handover, then profile/security. Existing controllers and services remain authoritative. Unsupported screens remain guarded until a real endpoint and permission contract is verified.

Planned safe frontend work is limited to receptionist route/layout/page/API modules and focused tests. Backend changes are only warranted for verified gaps such as receptionist-scoped bed reads, availability, receipt generation, and explicit payment/report permissions; each would require separate contract review and targeted security tests. Staff Management, pricing, onboarding, subscriptions, and historical financial data are out of scope.

Testing will use focused Vitest/build checks, existing receptionist service/controller tests, isolated PostgreSQL tests where the Java/toolchain environment permits, and authenticated Playwright flows only with supplied authorized fixtures.
