# Notification Existing System Audit

Audit date: 2026-10-23

## Architecture found

- Durable notifications live in PostgreSQL `notifications`; delivery attempts are tracked separately in `notification_logs`. `status` is delivery lifecycle (`PENDING`, `SENDING`, `SENT`, `FAILED`, `CANCELLED`), while `read_at` records recipient read state.
- `NotificationEventPublisher` publishes domain events. `NotificationEventListener` persists the notification in the originating transaction before commit and dispatches delivery after commit. Rollback discards the notification insert. The dispatch worker retries provider failures.
- Read and clear state are separate. Direct-recipient read is stored on that row; shared broadcast read is stored per user in `notification_user_read_state` from V63. Clear uses the recipient/branch-scoped `notification_inbox_state.cleared_before` cursor from V62. Clear does not delete notification or audit history.
- The authenticated frontend is split across Super Admin, Hospital Owner, Hospital Admin, Receptionist and Staff/Doctor route shells. There was no common bell or common inbox before this change. Super Admin used a context-loaded list capped at 100. Receptionist showed a nonfunctional bell. Owner onboarding alerts were generated from the owner alert/onboarding APIs and combined with branch actions in the Owner Alerts page.
- There is no SSE/WebSocket notification transport and no persisted TanStack Query cache. Authentication is stored in `sessionStorage`; application queries use TanStack Query.

## Existing notification producers

Current backend publisher call sites found:

| Producer | Event / channel | Target | Eligibility / timing |
|---|---|---|---|
| `HospitalOwnerInvitationService` | Owner invitation template, EMAIL | Normalized invitation email; branch-scoped | Published only when an invitation is issued. Payment-gated provisioning persists intent separately and does not send early. |
| `StaffInvitationService` | Staff invitation template, EMAIL | Invitation email; branch-scoped | Published when the deliverable staff invitation is created. |
| `PasswordResetService` | `PASSWORD_RESET_REQUEST`, EMAIL | Target user and email | Published after reset token persistence; token remains time-limited and single-use. |

The audit did not find in-app producers for the requested appointment, queue, finalized report, lab/radiology order, subscription renewal/expiry, or first-admin-login message catalogue. Do not infer those events from GET requests. The Owner onboarding and invitation eligibility alerts are generated from domain state through `/api/v1/owner/alerts`, onboarding, subscription and invitation APIs; they are not all durable `notifications` rows.

## API map after changes

| Route | Purpose |
|---|---|
| `GET /api/v1/notifications?page=&size=&unreadOnly=` | Authenticated, tenant/branch-scoped paginated in-app inbox. Existing optional `userId` and delivery `status` parameters remain for authorized callers. |
| `GET /api/v1/notifications/unread-count` | Aggregate unread count; does not depend on the current page size. |
| `POST /api/v1/notifications/{id}/read` | Mark a visible notification read. |
| `POST /api/v1/notifications/read-all` | Mark visible unread in-app notifications read for the authenticated branch scope. |
| `POST /api/v1/notifications/clear-all` | Persist the caller's monotonic clear cursor in PostgreSQL. |

## Security and visibility rules

- Organization scope comes from the authenticated principal. Branch-bound rows match the principal's branch; organization-level access may see its organization broadcast notices.
- User-addressed rows match the authenticated user. Recipient-free in-app rows are explicit organization/branch broadcasts. Address-targeted email notifications are not broadcast into every user's inbox.
- Inbox routes expose only `IN_APP`, due, non-cancelled delivery rows in eligible delivery states. Future scheduled notices are not shown early.
- Read, count, clear, list and detail all use the same visibility model and clear cursor.
- Query keys include authenticated user, organization and selected branch. Session identity changes remove old notification queries. No cached previous-user notification placeholder is rendered.

## Role and route integration

One shared `NotificationBell` and `NotificationInboxPage` are now used by each authenticated application shell. Exact route coverage is recorded in `NOTIFICATION-PRODUCTION-VERIFICATION.md`. Public/login/reset/invitation-acceptance routes do not mount the bell.

## Known gaps from audit

- The generic event table has no notification event idempotency/deduplication key. Existing publisher calls are transaction-bound but a retried business action that creates a new invitation can intentionally create another event.
- Delivery uses after-commit dispatch and a durable retry queue, not a transactional outbox table. Database notification creation is atomic with the business transaction; external delivery is retried from the persisted row.
- Cross-device updates use a 30-second authenticated polling fallback. Browser tabs also coordinate invalidation with `BroadcastChannel`. There is no push/SSE/WebSocket transport today.
- Owner onboarding actions remain a distinct domain workflow. Their backend eligibility is authoritative, but local read overrides on that legacy page are currently browser-local; this action feed is not cleared by the generic notification cursor. The shared bell provides a direct “Branch alerts & actions” link to that page.
- Deep-link metadata is absent from `NotificationResponse`; the UI does not guess a route from an arbitrary event type. The related owner workflow has explicit links/actions in its existing page.
