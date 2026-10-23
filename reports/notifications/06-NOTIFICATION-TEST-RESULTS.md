# Notification Test Results

Date: 2026-10-23

## Executed

| Suite / check | Result | Coverage / note |
|---|---|---|
| Full backend notification suite (`Notification*`) on Java 25 | **37 passed, 0 failed, 0 errors, 0 skipped** (full `Notification*` suite with fresh isolated PostgreSQL) | Includes V63 migration, broadcast per-user read privacy, clear persistence, branch/user separation, concurrency, new-after-clear, unread count and clear-aware Mark All Read. |
| Frontend Vitest | 41 passed across 5 files | Shared bell count/99+, content, mark-read and existing frontend regressions. |
| Frontend production build | Passed on prior run | Vite build passed; it emitted the large chunk advisory (~941.7 kB minified). |
| Targeted ESLint | 0 errors; 3 warnings | Router and DemoStore Fast Refresh export warnings, plus the existing Hospital Admin branch switcher effect dependency warning. |

## Additional regression tests added in this audit

- `NotificationServiceTest.createRejectsCallerWithoutNotificationSendPermission` verifies unauthorized callers cannot create notifications.
- `NotificationServiceTest.superAdminCannotListAnotherUsersPrivateNotifications` verifies the optional recipient filter cannot reveal another user’s inbox.
- `NotificationIntegrationTests.unreadCountTracksReadAndClearStateForAuthenticatedInbox` also verifies Mark All Read leaves a previously cleared unread row unchanged.
- `NotificationIntegrationTests.broadcastReadStateIsPrivateToEachAuthenticatedRecipient` verifies shared broadcast read state is independent per authenticated user.
- Frontend shared bell tests cover Escape dismissal and focus return to the Bell.

## Not run / environment limits

- Authenticated browser E2E across live role accounts, multiple devices, reconnect, and authorized deep-link navigation was not run; no active test account/server context was supplied.
- A first run with the default Java 21 failed before running tests because existing test artifacts use class-file version 69. The suites passed after rerunning on the configured JDK 25. Java 21 compatibility is not verified.
- SSE/WebSocket reconnect behavior is not applicable yet because no push transport exists.

