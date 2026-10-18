# Hospital Owner Invitation & Tenant Login — Final Report

## Implemented

- Added a globally unique, normalized hospital `slug` on `organizations` (`V41`). Reserved names (`admin`, `api`, `www`) and collisions are rejected. Branches do not receive subdomains.
- The existing atomic `POST /api/v1/super-admin/hospital-provisioning` flow continues to create pending FLOW-01/FLOW-02 subscriptions and now returns the generated hospital login URL plus the accurate initial delivery state, `QUEUED`.
- The initial `HOSPITAL_OWNER` invitation is created as `PENDING` during the successful provisioning transaction and published through the existing durable notification outbox. Delivery is scheduled after commit; a rollback cannot dispatch mail and queue failures remain retryable.
- The mounted frontend onboarding wizard now stages hospital/branch data and submits it only through the atomic provisioning endpoint. It displays and copies the generated tenant login URL and labels the delivery state as queued, rather than claiming mail was sent.
- Invitation validation supplies the hospital login URL. After password setup, the invitation page redirects to that hospital URL.
- Added server-side hostname-to-organization resolution for `*.vishukankal.com`. Authentication uses the resolved organization, rejects a conflicting client-provided organization ID, and therefore cannot authenticate a hospital user against another hospital hostname. Platform/admin hosts remain unscoped.
- Existing invitation safeguards remain in use: SHA-256 token hash only, expiry, row-locked single acceptance, email/organization/role binding, audit events, and no password in email.

## Changed files

- `backend/src/main/resources/db/migration/V41__organization_slug_and_invitation_delivery.sql`
- `backend/src/main/java/com/hms/organization/{entity/Organization.java,repository/OrganizationRepository.java,service/OrganizationService.java}`
- `backend/src/main/java/com/hms/auth/{controller/AuthController.java,service/AuthService.java,service/TenantHostResolver.java}`
- `backend/src/main/java/com/hms/provisioning/{service/HospitalProvisioningService.java,dto/response/HospitalProvisioningResponse.java}`
- `backend/src/main/java/com/hms/invitation/{service/HospitalOwnerInvitationService.java,dto/response/InvitationValidateResponse.java}`
- `backend/src/main/resources/application.yml`
- `frontend/src/{modules/HospitalOnboarding.jsx,modules/auth/AcceptInvitation.jsx,services/auth.js}`

## Verification completed

| Check | Result |
|---|---|
| Backend compile | Passed: `mvn -q -DskipTests compile` |
| Invitation service tests | Passed: `mvn -q -Dtest=HospitalOwnerInvitationServiceTest test` (9 tests) |
| Frontend production build | Passed: `npm run build` |
| SMTP / PostgreSQL integration / Playwright | Not run: no isolated SMTP sink, PostgreSQL test service, or Playwright fixture command was configured/available in this workspace. |

## Delivery and access states

Initial owner invitation: `PENDING` invitation + `QUEUED` durable notification; provider dispatch transitions delivery independently to sent or retryable failure. Invitation acceptance transitions the invitation to `ACCEPTED`. Expired, revoked, invalid, and reused tokens remain rejected by the existing service.

Subscriptions created by both FLOW-01 and FLOW-02 remain `PENDING`; this change does not activate entitlements or relax existing paid-operation gates.

## Infrastructure required before production claim

Set `HMS_TENANT_BASE_DOMAIN` and `HMS_TENANT_LOGIN_URL_TEMPLATE` (use `https://{slug}.vishukankal.com/login` in production), configure wildcard DNS and reverse-proxy routing for `*.vishukankal.com`, and configure SMTP exclusively with `HMS_MAIL_*` variables. Those external systems were not reachable or verified from this workspace, so public URL and real email delivery are not claimed.
