# Notification API Inventory

Base path: `/api/v1`; authenticated routes are subject to existing Spring Security/service authorization. Notification creation, dispatch/cancel and template mutation require `NOTIFICATION_SEND`; template and delivery-log reads require `NOTIFICATION_VIEW`.

| Method and route | Behavior | Scope / notes |
|---|---|---|
| `POST /notifications` | Create notification using existing request contract | Existing service authorization and tenant derived from principal; creation endpoint is not used by frontend inbox. |
| `GET /notifications?page=&size=&userId=&status=&unreadOnly=` | Paginated list | Auth organization and branch scope; optional `userId` remains compatibility-only and must equal current user. `status` is delivery status; `unreadOnly=true` applies recipient-specific read state. |
| `GET /notifications/unread-count` | `{count}` aggregate | Authenticated user, org, branch, in-app, due, eligible delivery state, unread and not cleared. |
| `GET /notifications/{id}` | Get visible item | Organization, recipient/broadcast, branch, delivery and clear-cursor checks. |
| `POST /notifications/{id}/read` | Mark one visible item read | Direct recipient rows use their own `read_at`; broadcast state is stored per user. Does not remove from inbox. |
| `POST /notifications/read-all` | Mark visible unread rows read | Authenticated user, organization and branch; excludes rows hidden by clear cursor and does not mutate other broadcast recipients' read state. |
| `POST /notifications/clear-all` | Advance persistent clear cursor | Caller/scope only; does not delete notification or delivery history. Notifications created later remain visible. |
| `GET /notification-templates?page=&size=` | List templates | Organization scoped. |
| `POST /notification-templates` | Create template | Existing service authorization. |
| `PUT /notification-templates/{templateId}` | Update template | Existing organization check. |
| `PATCH /notifications/{id}/cancel` | Cancel pending delivery | Existing organization authorization and pending-only transition. |
| `POST /notifications/{id}/dispatch` | Request immediate dispatch | Existing organization authorization and delivery-state checks. |
| `GET /notification-logs?notificationId=&page=&size=` | Delivery attempt history | Organization scoped. |

Frontend uses list, unread-count, one-read, read-all and clear-all routes. Owner role-action alerts still use the separate `/api/v1/owner/alerts` workflow.

