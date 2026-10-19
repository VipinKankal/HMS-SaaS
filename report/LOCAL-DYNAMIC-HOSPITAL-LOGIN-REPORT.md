# Local Dynamic Hospital Login Report

Date: 2026-10-18

## Outcome

Local dynamic tenant login uses `lvh.me`, whose wildcard DNS resolves to loopback. No Windows hosts-file entries are required for hospitals. The supported URLs are:

- `http://admin.lvh.me:5173/login` — platform login
- `http://10922.lvh.me:5173/login` — persisted hospital slug `10922`
- `http://{new-persisted-slug}.lvh.me:5173/login` — each future active hospital

## Changed files

- `frontend/vite.config.js`
- `frontend/.env`
- `frontend/.env.example`
- `frontend/src/modules/auth/Login.jsx`
- `frontend/.super-admin-source/frontend/src/pages/super-admin/HospitalDetails.jsx`
- `backend/src/main/resources/application-dev.yml`
- `backend/src/main/java/com/hms/auth/service/TenantHostResolver.java`
- `backend/src/main/java/com/hms/auth/controller/AuthController.java`
- `backend/src/main/java/com/hms/common/config/SecurityFoundationConfig.java`
- `backend/src/main/java/com/hms/common/tenant/TenantContextFilter.java`
- `backend/src/main/java/com/hms/invitation/service/HospitalOwnerInvitationService.java`

## Implementation

- Vite allows only `admin.lvh.me` and `*.lvh.me`; it does not use unrestricted `allowedHosts`.
- Vite preserves the browser `Host` when proxying `/api`, so Spring can resolve the tenant from the actual tenant hostname.
- The development profile uses `lvh.me` tenant/login URLs and a tenant invitation URL template. The invitation service replaces both `{slug}` and the token placeholder; tokens are never logged or returned by the context endpoint.
- `GET /api/v1/auth/tenant-context` is public and returns only safe display context (tenant host, validity, slug, hospital name). The login UI uses it to label a valid tenant login and show an invalid-hospital page for an inactive/unknown slug.
- `POST /api/v1/auth/login` rejects an unknown tenant host before evaluating credentials. A known tenant host is resolved from PostgreSQL and passed to the existing organization-scoped authentication flow.
- Authenticated requests on a tenant hostname must match the JWT user organization. A mismatch is rejected with HTTP 403. Existing authorization, branch scope, FLOW-01/FLOW-02 and UUID identifiers are unchanged.
- Slugs remain generated and uniquely persisted by `OrganizationService`; new provisioning responses and Hospital Details use the persisted slug to generate the local URL.

## Commands and results

| Command/check | Result |
| --- | --- |
| `Resolve-DnsName lvh.me -Type A` | `127.0.0.1` |
| `Resolve-DnsName 10922.lvh.me -Type A` | `127.0.0.1` |
| Local Vite: `npm run dev -- --host 127.0.0.1` | Started successfully on port 5173 |
| `GET http://admin.lvh.me:5173/login` | HTTP 200 |
| `GET http://10922.lvh.me:5173/login` | HTTP 200 |
| `GET http://10922.lvh.me:5173/api/v1/auth/tenant-context` | HTTP 200; `tenantHost:true`, `valid:true`, `slug:"10922"`, hospital name returned from PostgreSQL |
| `GET http://does-not-exist.lvh.me:5173/api/v1/auth/tenant-context` | HTTP 200; `tenantHost:true`, `valid:false` |
| Unknown-host login POST | HTTP 401 with `AUTH_TENANT_HOST_INVALID` |
| `mvn -q -DskipTests compile` | Passed |
| `mvn -q -Dtest='*Auth*Test,*Tenant*Test,*Invitation*Test' test` | Passed (34 tests) |
| `npm run build` | Passed |
| `npm test -- --run` | Passed (3 files, 14 tests) |

## Gmail and invitation behavior

The existing outbox/after-commit notification flow is retained. Development invitation URLs now target the selected hospital hostname, and acceptance continues redirecting to the returned hospital login URL. SMTP credentials were not read or logged. Live Gmail delivery and retry processing were not sent in this run because no disposable recipient was authorized.

## Remaining blockers

- An authenticated browser test for a real hospital user and an explicit JWT-on-wrong-tenant-host request was not executed because credentials were not supplied. The runtime code enforces the match, and the existing tenant/auth test set passed.
- Local CORS remains exact-origin only. Browser application traffic uses the same-origin Vite proxy, allowing all future `*.lvh.me` tenants without an unsafe CORS wildcard.
- The frontend local Vite process was started for verification and remains available at port 5173 for manual testing.
