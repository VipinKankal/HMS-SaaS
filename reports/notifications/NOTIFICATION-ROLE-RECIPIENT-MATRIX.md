# Notification Role and Recipient Matrix

Audit date: 2026-10-23

| Role | Implemented notification sources | Recipient resolution | Scope | Status / limits |
|---|---|---|---|---|
| SUPER_ADMIN | No new generic notification producer added in this update | Existing platform branch-request management feed | Platform operations | Cross-tenant notification role delivery needs a platform-scoped recipient API; tenant inbox cannot safely infer it. |
| HOSPITAL_OWNER | Owner invitation email; branch onboarding Action Center; `BRANCH_SUBSCRIPTION_STARTED` | Invitation target or exact `BranchOnboarding.createdBy` | Owner's organization and branch | Bell/Inbox shared; actionable onboarding remains on `/hospital-owner/alerts`. |
| HOSPITAL_ADMIN | Receives staff invitation email; can be an original inviter for staff acceptance | Invitation email; or exact staff-invitation `createdBy` | Invitation branch | Acceptance event is persisted in the inviter's inbox. |
| RECEPTIONIST | No new generic domain-event producer | Existing page/worklist authorization | Authenticated branch scope | Appointment, queue and IPD alerts require approved event/recipient policy. |
| DOCTOR | No new generic domain-event producer | Existing assignment/clinical ACL | Authenticated branch and patient access | No diagnosis/report contents are copied into generic notices. |
| LAB / RADIOLOGY | No new generic domain-event producer | Existing module authorization | Branch | Finalization and release recipient policy still needs approval. |
| Other staff | Staff invitation email; staff invitation acceptance to inviter | Exact invitation target/inviter IDs | Organization and branch | The shared staff shell exposes the common Inbox. Role changes and shifts remain candidates. |
| PATIENT | None | None | None | No authenticated patient route was found; not integrated. |

Generic inbox APIs derive the authenticated user and tenant context server-side. A caller cannot request another user's notifications. Branch and organization constraints are applied by the notification repository. The frontend does not select notification recipients from a role label.
