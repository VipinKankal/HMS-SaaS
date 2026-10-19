# Individual Hospital Hard Delete Implementation Report

## Status

Implemented; no live hospital was deleted.

## API

`DELETE /api/v1/organizations/{id}`

- Requires authenticated `SUPER_ADMIN` role and `ORGANIZATION_DELETE` permission.
- Uses the selected row UUID only.
- Invalid/missing organizations return normal API errors.
- PostgreSQL referential integrity remains enabled. A hospital with dependent records is rejected with a conflict instead of cascading into owners, subscriptions, invitations, audit history, or other tenant data.
- Non-SUPER_ADMIN callers are rejected server-side.

## UI

The Hospitals Directory Hard Delete action now:

- Shows the exact hospital name and organization UUID.
- Requires typing the hospital name exactly before confirmation enables.
- Prevents duplicate submissions while deletion is in progress.
- Calls the verified DELETE route, refreshes the directory after success, and displays API failures.
- Cancelling makes no request and does not change data.

## HTTP method handling

`GlobalExceptionHandler` now maps `HttpRequestMethodNotSupportedException` to HTTP 405 with a safe API error response instead of returning a generic HTTP 500.

## Changed files

- `backend/src/main/java/com/hms/organization/controller/OrganizationController.java`
- `backend/src/main/java/com/hms/organization/service/OrganizationService.java`
- `backend/src/main/java/com/hms/common/security/TenantAdministrationAccessService.java`
- `backend/src/main/java/com/hms/common/exception/GlobalExceptionHandler.java`
- `frontend/src/services/organization.js`
- `frontend/.super-admin-source/frontend/src/pages/super-admin/Hospitals.jsx`

## Verification

- Backend compilation passed.
- Super Admin production build passed.
- No real organization, hospital-owned data, platform data, or SUPER_ADMIN data was deleted.
- The running backend must be restarted before its existing JVM will expose the newly compiled endpoint.

## Remaining verification

Use disposable hospital fixtures to verify successful deletion. Existing hospitals with dependent rows are deliberately protected and should return a conflict. No live deletion is authorized by this implementation report.
