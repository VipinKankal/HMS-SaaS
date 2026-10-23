# Notification Defect Report

Audit date: 2026-10-23

| Severity | Defect and reproduction | Root cause / location | Fix or disposition |
|---|---|---|---|
| High | Clear All, refresh, old notifications can reappear | Frontend-only clear or stale list path; clear state was not consistently applied to server queries | Persistent PostgreSQL cursor in V62; list, detail and count filter by recipient/branch cursor; frontend cancels stale requests and syncs cache. |
| High | A Super Admin could request `/notifications?userId=<other-user>` | `NotificationService.list` permitted an override for `SUPER_ADMIN`, allowing same-tenant private inbox access | Fixed: all cross-user list filters are rejected. Regression test passed. |
| High | Generic notification send/dispatch and template/log management relied on tenant scope without checking the existing notification permissions | Notification service management methods did not require the catalog's `NOTIFICATION_SEND` or `NOTIFICATION_VIEW` codes | Fixed: send, dispatch/cancel, template mutation require `NOTIFICATION_SEND`; template/log reads require `NOTIFICATION_VIEW`. Inbox self-read stays available to the authenticated recipient. |
| Medium | Mark All as Read could update rows hidden by Clear All | `NotificationRepository.markAllRead` did not apply `notification_inbox_state.cleared_before` | Fixed: bulk update now excludes rows at or before this authenticated recipient/scope cursor. PostgreSQL integration assertion passed. |
| High | Reading a recipient-free broadcast could mark it read for every user | Shared notification row stored only one `read_at`, even though multiple users can see the broadcast | Fixed with additive `V63__notification_recipient_read_state.sql`. Direct recipient rows still use their row state; broadcasts store per-user state. Regression test verifies one user can mark read while another still sees it unread. |
| Medium | Addressed email delivery could appear as organization broadcast | Null `user_id` was insufficient to distinguish recipient-addressed delivery | Fixed: recipient-free broadcast semantics require both `user_id` and `recipient` null. |
| Medium | Inbox could show email, future scheduled or terminal delivery records | Inbox did not fully separate delivery state from visible in-app state | Fixed: in-app only, due, non-cancelled eligible delivery states are shown. |
| Medium | Bell count tied to loaded dropdown page / old Super Admin store | Super Admin used a capped context list; receptionist bell was nonfunctional | Fixed with aggregate backend count and one shared component/query architecture. |
| Medium | No cross-device push; owner action items not included in generic unread count | No SSE/WebSocket transport; owner alerts are a separate domain feed | Polling, focus refresh and BroadcastChannel added. Push and durable owner-action read state remain gaps. |
| Medium | Clicking notification cannot deep-link to source record | `NotificationResponse` has no trusted deep-link metadata | UI does not guess links. Requires authorized server-side route design. |
| Medium | Duplicate notifications possible on retried domain action | Notification row has no dedupe key; event ID absent | Not changed without schema and business event identity decision. |
| Low | Role-specific clinical/operations events absent | No generic publishers found for appointment, queue, lab/radiology, billing, etc. | Recorded as missing candidates; no business rules or recipients invented. |

## Security boundaries verified

List/get/read and clear derive identity from authentication and enforce organization/branch scope. Bulk read and unread count are recipient scoped. Generic user-addressed notifications are not shared merely because they share an organization. Tests include account, organization/branch, clear and concurrency cases.

