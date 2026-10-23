# Notification Implementation Report

Date: 2026-10-23

## Implemented

- Reused the existing notification entity, event listener, delivery dispatcher, retry worker, logs and Flyway schema. No parallel notification module was created.
- Added a reusable React notification API client, TanStack Query hook, Bell/Dropdown and paginated Inbox; integrated into Super Admin, Owner, Hospital Admin, Receptionist and Staff/Doctor authenticated shells. Public/unauthenticated routes have no bell.
- Bell uses server aggregate unread count, hides zero, caps at `99+`, supports All/Unread, mark one/all read, Clear All, refresh/retry/empty/loading and inbox navigation.
- Inbox supports paginated All/Unread, persistent read, clear, refresh/retry, and responsive layout.
- Query scope includes authenticated user, organization and selected branch; account changes clear notification queries. Polling/focus refresh and BroadcastChannel synchronize active tabs.
- Clear state persists as a monotonic, recipient/branch-scoped PostgreSQL cursor. Notification rows and delivery audit logs remain intact.
- Direct-recipient read state remains on its isolated notification row; shared broadcasts use new recipient-specific PostgreSQL read-state rows so one user cannot mark the broadcast read for another.
- Tightened list authorization so privileged role labels do not grant access to another user’s private inbox. Mark All Read now observes the clear cursor and records broadcast reads per user.
- Applied existing `NOTIFICATION_SEND` and `NOTIFICATION_VIEW` permissions to notification management APIs; authenticated self-inbox operations remain recipient-scoped.

## Audit totals

- **29** backend domain module directories enumerated; relevant notification and workflow entry points reviewed across the service areas listed in the backend audit. The repository has **137** `@Service` source files, so this report does not claim line-by-line review of every service method.
- **13** notification event families inventoried: 3 generic notification producer families, 1 separate owner action feed, and 9 candidate event families with unresolved product/business rules.
- **5** authenticated frontend shells integrated; patient-specific route not present. Role/page detail is in `NOTIFICATION-PRODUCTION-VERIFICATION.md` at repository root.

## Preserved business logic

No appointment, billing, payment verification, branch approval, invite eligibility, role responsibility or subscription activation transition was changed. No new approval step or notification-driven transition was introduced. Existing owner onboarding alerts stay on their existing API/page.

## Changed files

Backend: `NotificationController.java`, `NotificationService.java`, `NotificationRepository.java`; `V62__notification_inbox_clear_state.sql`, additive `V63__notification_recipient_read_state.sql`; notification service/integration tests.  
Frontend: shared `notification.api.js`, `useNotifications.js`, `NotificationBell.jsx`, `NotificationInboxPage.jsx`; authenticated shell/layouts, router, Super Admin dashboard/store/Alerts; notification UI test.

See repository change list for exact paths. No credentials, remote source, Git operations, database reset or destructive cleanup were used.

## Not implemented (needs product/business design)

Full domain event registry integration, stable event idempotency key, role/branch recipient resolver for every event family, trusted deep-link metadata, priority and archive lifecycle fields, owner action-feed durable read state, and SSE/WebSocket. Generic event catalogue examples are recorded as candidates, not activated behavior.

