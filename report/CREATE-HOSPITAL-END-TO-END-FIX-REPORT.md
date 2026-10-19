# Create Hospital end-to-end fix report

## Active frontend

The Vite server on port 5173 is the project rooted at `frontend/`. Its router mounts
`ZipSuperAdminLayout`, which imports the supplied SUPER_ADMIN source from
`frontend/.super-admin-source/frontend/`. The active Create Hospital implementation is therefore
`frontend/.super-admin-source/frontend/src/pages/super-admin/CreateHospital.jsx`.

## Root causes fixed

The previous Create Hospital screen was a static safety preview: its submit handler prevented the
default action and its button was permanently disabled. It had no company selector and there was
no atomic provisioning endpoint. Plan data was requested through the live store, but the UI treated
an empty result the same as a failed or inaccessible catalog.

## Implemented contract

`POST /api/v1/super-admin/hospital-provisioning` accepts an `Idempotency-Key` and a validated
company, hospital, workflow, branch collection, plan selection(s), and owner email. It is restricted
to `SUPER_ADMIN`, validates the company scope, and runs in the same database transaction as durable
idempotency.

* FLOW-01 creates one organization, exactly one branch, and a `PENDING` organization subscription
  (`branch_id = NULL`).
* FLOW-02 creates one organization, the requested branches, and one `PENDING` subscription per
  branch.
* The owner invitation is persisted as `PENDING_PAYMENT`; this endpoint does not publish an email
  or activate an entitlement.
* Platform idempotency scope includes company, authenticated actor, and operation. Equal retries
  return the saved response; a changed payload with the same key conflicts.

## Changed files

* `backend/src/main/java/com/hms/common/idempotency/IdempotencyService.java`
* `backend/src/main/java/com/hms/invitation/service/HospitalOwnerInvitationService.java`
* `backend/src/main/java/com/hms/provisioning/**`
* `frontend/src/services/hospitalProvisioning.js`
* `frontend/.super-admin-source/frontend/src/pages/super-admin/CreateHospital.jsx`

No database migration was required: the existing idempotency table and invitation status column are
sufficient for this contract.

## Frontend behavior

The form now loads authorized active companies, auto-selects only when exactly one is returned,
filters the live catalog to active plans in the selected company, supports FLOW-01 and dynamic
FLOW-02 branch plan choices, validates required fields, submits exactly one request, keeps a stable
retry key for the mounted form, surfaces API failures, refreshes live data, and redirects to Hospital
Details after a backend-confirmed response.

## Verification

* `npm run build` in `frontend`: passed.
* `mvn -q -DskipTests compile` in `backend`: passed.

Browser and PostgreSQL/Testcontainers provisioning tests were not run in this change because they
require a configured authenticated SUPER_ADMIN and isolated database runtime. Plan create/edit/
deactivate UI remains a separate incomplete item in the supplied SUPER_ADMIN Subscriptions screen;
the existing backend plan create/list/update endpoints are used by the new hospital form.
