# Owner Alerts and Shared Inbox Integration

Date: 2026-10-23

The Owner shell uses the shared `NotificationBell` and shared notification Inbox, with a secondary link to `/hospital-owner/alerts`. The latter is a domain-specific branch onboarding Action Center and remains authoritative for schedule, recommendation, approval and invitation actions. Generic notification unread counts are backed by the persisted notification API; onboarding task availability is derived from server business state.

This update adds `BRANCH_SUBSCRIPTION_STARTED` to the owner's generic Inbox after the existing first successful Hospital Admin login starts the subscription. It deliberately does not mirror each pending onboarding task into the Inbox, preventing the same invitation/recommendation task from appearing as two actionable prompts or being counted twice.

The audit identified a legacy owner-alert read override in browser storage. It is not the source of truth for generic notification read/clear state, but the owner action-feed acknowledgement contract is still separate and is not converted to persistent notification state in this patch. Actionable tasks remain visible according to authoritative onboarding state until their business status resolves.

## Navigation and authorization

- Shared Bell: owner layout, authenticated only.
- Shared Inbox: `/hospital-owner/notifications`.
- Branch Action Center: `/hospital-owner/alerts`.
- Branch invitations are opened through the owner action workflow and backend eligibility checks, not a client-side notification flag.
- Organization and branch access are enforced by existing onboarding APIs; generic inbox filters use the authenticated identity.

## Remaining integration checks

No authenticated local owner account/browser E2E was available for this execution. Cross-tab synchronization and persisted generic read/clear behavior remain covered by the existing implementation/tests; owner Action Center multi-device acknowledgement remains a separate gap.
