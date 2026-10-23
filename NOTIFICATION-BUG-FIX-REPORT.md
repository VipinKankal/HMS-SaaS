# Notification Bug Fix Report

Date: 2026-10-23

## Clear/refresh root cause

The original Clear All interaction could clear only the current frontend list; the notification rows remained eligible for the next inbox GET. A browser refresh rebuilt the list from PostgreSQL, so old rows could briefly return. The Super Admin store also loaded notifications in a broad dashboard refresh, which made the inbox state dependent on asynchronous store synchronization.

## Fixes applied

1. The existing V62 Flyway cursor stores a monotonic `cleared_before` value by organization, recipient user and branch scope. It is written using an atomic PostgreSQL upsert and is preserved across login, refresh and browser sessions.
2. Every in-app list, detail, unread-count and mark-all query now applies the same clear cursor and recipient/branch visibility rules.
3. Email-addressed deliveries are not treated as broadcasts, and in-app inbox queries exclude email-only, future-scheduled, failed and cancelled rows.
4. Frontend notification queries are keyed by user, organization and branch. There is no prior-page placeholder during account changes. Session changes remove notification queries.
5. Clear All cancels in-flight notification queries, optimistically empties the current user/branch cache, sets count to zero, restores cache on failure, then invalidates after success. Old GET responses cannot repopulate the active query after the mutation completes.
6. Account/branch contexts update query keys; `BroadcastChannel` invalidates sibling tabs. A 30-second server poll and window-focus refetch catch cross-device changes.
7. Super Admin no longer loads a separate capped notification list through its directory `DemoStore`. The legacy Alerts module path points at the shared inbox.

## Persistent schema

`V62__notification_inbox_clear_state.sql` creates/uses `notification_inbox_state` with one row per `(organization_id, user_id, scope_key)`, a `cleared_before` timestamp and update timestamps. It does not delete `notifications` or `notification_logs`. `V63__notification_recipient_read_state.sql` adds per-user read state for shared broadcast rows so one user cannot mark a broadcast read for everyone. Direct recipient rows retain row-level read timestamps. No database reset or cleanup was performed.

## Frontend behavior

- Bell count comes from the aggregate backend endpoint and is hidden at zero; values above 99 render as `99+`.
- Dropdown supports All/Unread, mark one read, mark all read, Clear All, refresh/retry/empty/loading states and View All.
- Inbox is paginated and supports All/Unread, persisted read state, Clear All and Mark All Read.
- TanStack Query keys and cache mutations are shared between Bell and Inbox. Authenticated shell guards prevent the bell from appearing on public pages.
- Updates use a 30-second polling fallback, focus refetch and same-browser BroadcastChannel. This is near-real-time synchronization, not a push transport.

## Super Admin platform inbox error (2026-10-23)

The platform Super Admin session has no organization context, while the shared notification list and unread-count services unconditionally called `requireOrganizationId()`. The browser therefore displayed an API error for `/super-admin/alerts` even though the tenant inbox was operating correctly. Platform Super Admin list requests now return a valid empty page and unread count zero when no organization is attached; mark-all-read and clear-all are safe no-ops in this context. Tenant users continue through the existing organization/branch-scoped queries. This avoids weakening tenant isolation or making platform users query hospital notifications. `NotificationServiceTest` passes 13 tests, including this regression.

## Changes made for this integration

- Backend: `NotificationController`, `NotificationService`, `NotificationRepository`.
- Backend tests: `NotificationServiceTest`, `NotificationIntegrationTests` (unread count, clear state, branch/user isolation, email recipient isolation, concurrent clear and new-after-clear cases).
- Frontend: new `api/notification.api.js`, shared `useNotifications.js`, `NotificationBell.jsx`, `NotificationInboxPage.jsx`; Super Admin, Owner, Hospital Admin, Receptionist and Staff/Doctor layouts; router; Super Admin dashboard count; `DemoStore`; legacy Alerts module alias; shared notification UI test.

## Remaining issues

- No SSE/WebSocket service exists. The implementation deliberately uses authenticated polling rather than placing a JWT in a URL or adding an unbrokered local-only socket that would fail across multiple backend instances.
- The owner onboarding action feed remains domain-specific and separately served by `/owner/alerts`; its legacy read override is browser-local. The common bell links directly to those actionable branch alerts, but does not merge them into the generic unread-count total.
- The API response has no trusted related-page URL; the shared UI does not invent deep links from event type strings.
