# HMS SaaS Automatic Subdomain Architecture — Phase 1 Read-Only Audit

Date: 2026-11-13  
Scope: `D:\HMS-SaaS` source tree, static configuration, Flyway history, and tests.  
Restrictions followed: no source, migration, PostgreSQL data, dependency, Git, or workflow changes.

## What this repo does

This is a Spring Boot modular monolith with PostgreSQL/Flyway persistence and a React/Vite single-page frontend. Hospitals are represented by `organizations`; branches and most operational records carry `organization_id` and often `branch_id`. The review assumes multiple hospitals, concurrent users, and production traffic behind a reverse proxy.

## Executive conclusion

The proposed architecture is mostly already present. `organizations.slug` is the current tenant routing key, `TenantHostResolver` maps `{slug}.{base-domain}` to an active organization, and Flyway `V112` adds `hospital_urls` plus lifecycle history. A new `hospital_subdomains` table is not required for the stated one-subdomain-per-hospital design; it would duplicate `hospital_urls` and conflict with the existing `organizations.slug` routing path.

The main work is alignment and hardening: make the canonical domain configurable for the exact local/production targets, make the frontend select tenant behavior from `window.location.hostname`, ensure registration and invitation URLs use one source of truth, and ensure reverse-proxy forwarded-host handling is trusted only from the proxy.

## 1. Existing architecture findings

### Hospital registration workflow

`HospitalRegistrationService.registerTransactional` creates an `Organization`, assigns a generated hospital code, stores registration/owner details, slugifies the hospital name, reserves a URL, records five registration steps, writes audit/timeline data, and queues a registration-success email. The workflow is idempotent at the service boundary and checks duplicate official email and slug before save.

The registration response already returns the reserved hospital URL. The existing workflow therefore has a natural place to generate the automatic portal URL without changing the business workflow.

### Hospital identity and relationships

The hospital entity is `Organization`, stored in `organizations`. Its primary key is the inherited UUID from `ApplicationAssignedUuidAuditEntity`; its human-facing code is generated from `hospital_code_seq`; its routing identity is `slug`. `Branch.organization_id` and the organization columns across users, roles, subscriptions, onboarding, invitations, audit, notifications, and clinical/financial tables form the tenant relationship.

### Existing tenant mapping

`TenantHostResolver` accepts only one label below the configured base domain, rejects nested labels, excludes `admin`, and resolves only active organizations by slug. `TenantContextFilter` compares the resolved host organization with the authenticated user's JWT organization and rejects mismatches. The host is therefore an additional tenant boundary, not a replacement for JWT/RBAC checks.

### Security, JWT, and isolation

Spring Security is stateless, uses JWT resource-server authentication, method security, explicit bearer headers, and a post-authentication tenant filter. The resolver is used by login, tenant-context, invitation validation/acceptance, and the filter. The invitation service also requires a tenant-host match for tenant-host requests.

Most service SQL explicitly scopes by `organization_id`; branch operations additionally validate branch ownership. Existing integration tests cover cross-organization invitation denial and single-use invitation acceptance.

### React Router and Vite

React Router is path-based and currently mounts all roles in one router. Hospital routes already exist under paths such as `/login`, `/hospital-owner`, and `/hospital-admin`; there is no hostname-based route partition in `main.jsx` or `sections.jsx`. The API client chooses a session from pathname, not hostname.

Vite listens on port `3039` and `host: true`. The requested local URL uses port `5173`, so either the dev server port or the approved target URL must be aligned. Vite does not currently configure a tenant-host proxy or rewrite.

### API, CORS, and proxy assumptions

The frontend API client uses `VITE_API_URL`, defaulting to same-origin. This is suitable when the reverse proxy serves the frontend and `/api` from the same public host. CORS is exact-origin based and rejects wildcards, but current development defaults include several unrelated origins and do not include the requested `http://citycare.localhost:5173`.

The backend reads `request.getServerName()` and the login client IP trusts `X-Forwarded-For`/`X-Real-IP`. A production proxy must terminate TLS, preserve the intended host, and be the only trusted source of forwarded headers. Host header spoofing must not be allowed to select a tenant.

### Owner invitation email and URL generation

Owner invitation configuration uses `hms.invitation.accept-url-template` with `{slug}` and `__TOKEN__`; the login URL uses `hms.tenant.login-url-template` with `{slug}`. The invitation service validates that the request host resolves to the invited organization when the request is on a tenant host. Email/outbox persistence is already present in `V113` and later notification/template migrations.

There are currently multiple defaults and historical domains: `vishukankal.com`, `app.hms-saas.local`, and `hms.com`, plus port `3039` in development. These defaults can generate links that do not match the approved architecture unless environment values override every path.

## 2. Existing files and responsibilities

| Area | Files | Responsibility |
|---|---|---|
| Hospital identity | `backend/.../organization/entity/Organization.java`, `OrganizationRepository`, `OrganizationService` | Organization row, slug generation/lookup, status |
| Registration | `backend/.../roles/superadmin/hospitals/HospitalRegistrationService.java`, controller, DTOs | Creates hospital and returns reserved URL |
| URL lifecycle | `backend/.../modules/hospitalurl/{entity,service,repository,controller,dto}` | One URL per organization, reserve/activate/lock/unlock/history |
| Host tenant resolution | `backend/.../modules/auth/service/TenantHostResolver.java` | Host → active organization UUID |
| Request isolation | `backend/.../security/tenant/TenantContextFilter.java`, `TenantContextHolder`, `AuthorizationService` | JWT/host match and request scope |
| Authentication | `backend/.../modules/auth/controller/AuthController.java`, `AuthService`, `SecurityFoundationConfig.java` | Login, refresh, tenant context, JWT chain |
| Owner invitation | `backend/.../modules/invitation/service/HospitalOwnerInvitationService.java` | Token lifecycle, tenant validation, invite URL generation |
| Frontend routing | `frontend/src/main.jsx`, `frontend/src/routes/sections.jsx` | One path router for all roles |
| Frontend transport | `frontend/src/services/apiClient.js`, session managers | Same-origin/API base and pathname session selection |
| Dev server | `frontend/vite.config.js`, `.env.dev.example`, `backend/src/main/resources/application-dev.yml` | Port, host, CORS, URL templates |

## 3. Database and migration findings

Flyway is the schema authority; JPA schema generation is disabled. The migration history currently reaches `V120` in the source tree. Relevant history:

- `V41__organization_slug_and_invitation_delivery.sql` adds `organizations.slug`, backfills it from code, and makes it unique.
- `V103__hospital_registration_fields.sql` adds hospital registration and owner fields.
- `V108`, `V111`, `V117`, and `V118` evolve registration/owner email templates and rendering.
- `V112__hospital_urls.sql` creates `hospital_urls` with `organization_id`, unique `url_slug`, `full_url`, `status`, lifecycle timestamps, and a history table.
- `V119__separate_hospital_and_branch_setup_status.sql` separates hospital and branch setup state.

The proposed `hospital_subdomains` columns are substantially represented already: `hospital_urls.organization_id` is the hospital foreign key, `url_slug` is the subdomain candidate, `status` is lifecycle state, and timestamps/history provide auditability. The only proposed concept not directly represented is `is_primary`, but the unique index on `hospital_urls.organization_id` already enforces one URL per hospital. For the approved architecture, adding a second table would create two possible routing authorities.

Static source inspection cannot prove the exact applied migration version or live row contents. No database was contacted or changed during this audit.

## 4. Backend implementation plan

1. Declare one canonical public tenant-domain setting and one canonical frontend origin per environment. For the requested targets, local values should produce `http://{slug}.localhost:5173` and production values should produce `https://{slug}.hms.com`.
2. Keep `organizations.slug` as the routing key and `hospital_urls` as the lifecycle/audit record. Do not add `hospital_subdomains` unless future requirements need multiple aliases per hospital.
3. Make URL creation validate DNS-label rules, reserved labels (`admin`, `api`, `www`, etc.), normalized lowercase form, and collision atomically at the database boundary.
4. Make host resolution use the same canonical URL record/status as URL lifecycle, or explicitly document that `organizations.slug` is authoritative and `hospital_urls` is display/lifecycle metadata. Today the resolver uses `organizations.slug` and does not check `hospital_urls.status`, so a locked URL may still resolve as a tenant host.
5. Configure trusted forwarded headers at the proxy/application boundary and test direct-origin host spoofing, unknown hosts, nested hosts, port stripping, and locked/inactive organizations.
6. Preserve existing JWT organization and branch checks. The host should narrow access; it must never widen access or replace authorization.
7. Update invitation and registration email generation to call one URL builder so login and acceptance links cannot drift.

## 5. Frontend implementation plan

1. Add a small hostname utility that classifies the current host as platform (`localhost`/`hms.com`) or tenant (`{slug}.localhost`/`{slug}.hms.com`) using environment-configured suffixes.
2. On tenant hosts, load `/api/v1/auth/tenant-context` and render the hospital login/portal shell only after the host is known valid. On platform hosts, retain super-admin routes and platform login.
3. Keep existing path routes for compatibility during migration, but redirect or fail closed when a hospital route is opened on the platform host or a super-admin route is opened on a tenant host.
4. Select the session by role and hostname/context, not only pathname. Keep API requests same-origin by default for the reverse-proxy deployment.
5. Add Vite local host handling for wildcard-like development through explicit hostnames or a local DNS/hosts strategy; browser support for `citycare.localhost` should be verified rather than assumed.

## 6. Local development configuration

Recommended target values:

```text
Frontend: http://localhost:5173
Hospital: http://citycare.localhost:5173
Backend tenant base domain: localhost
Tenant URL template: http://{slug}.localhost:5173/login
Invitation template: http://{slug}.localhost:5173/accept-invitation?token=__TOKEN__
```

The current Vite port is `3039`, and current dev templates also use `hms.com:3039`; these do not match the requested local architecture. CORS must include exact origins for `http://localhost:5173` and the tenant origins used by tests. If API and frontend are same-origin, prefer proxying `/api` through Vite during local development.

## 7. Production DNS and SSL requirements

Create an apex/platform record for `hms.com` and a wildcard record `*.hms.com` pointing to the frontend/reverse proxy. The certificate must cover `hms.com` and `*.hms.com`; wildcard certificates do not cover deeper names. Route `/api` to the backend, serve the SPA for browser paths, preserve the original host, and reject unknown or reserved subdomains before application routing where practical.

The proxy must support SPA fallback, TLS redirect, HSTS after verification, request-size/rate limits, and a controlled forwarded-host configuration. DNS, certificate issuance, and proxy setup were not executed in this read-only audit.

## 8. Security and tenant-isolation risks

### Must fix before rollout

1. **Locked URLs may still resolve** (`TenantHostResolver.java:20-27`, `V112__hospital_urls.sql:5-27`). The resolver checks active `organizations` but not `hospital_urls.status`; locking a URL through the existing URL lifecycle may not disable host login. Either make the URL lifecycle status authoritative or remove the misleading lock behavior.

2. **Multiple domain defaults can generate wrong links** (`application.yml:52-57`, `application-dev.yml:35-40`, invitation service constructor). A deployment that misses one override can email a token to an old domain or use a different host from the login URL. Centralize URL building and fail startup when production templates do not match the configured public domain and scheme.

3. **Forwarded host trust is deployment-sensitive** (`TenantContextFilter.java:45`, `AuthController.java:clientIp`). If an untrusted client can reach the app or inject forwarded headers through a misconfigured proxy, host-based tenant selection and audit IPs can be spoofed. Restrict backend ingress to the proxy or configure trusted forwarded-header handling explicitly.

4. **The frontend currently does not enforce host/role separation** (`main.jsx:7-18`, `sections.jsx`, `apiClient.js:7-20`). A tenant host can render platform paths and the session choice is pathname-based. Backend authorization remains the real boundary, but the UI can present the wrong surface and increase phishing/confusion risk; add host-aware route guards.

### Should fix

5. **The requested local target conflicts with the configured dev port** (`vite.config.js:5-12`, `application-dev.yml:29-40`). Links and CORS currently center on port `3039`, while the target says `5173`; browser and email tests will disagree until one value is canonical.

6. **Two URL authorities can drift** (`Organization.slug`, `hospital_urls.url_slug`, `TenantHostResolver`, `HospitalUrlService`). Registration writes both, but host resolution reads only the organization slug. A later URL edit/lock can update one path without changing the other.

7. **Slug generation is name-derived and collision-prone by design** (`HospitalRegistrationService.java:91`, `V41`). The duplicate check is useful, but concurrent registrations still need database-conflict handling and a product rule for renaming slugs after emails and DNS have been issued.

8. **Live database state was not verified** (source tree only). Applied Flyway version, existing duplicate/legacy slugs, URL statuses, and existing `hospital_urls` rows must be checked in an isolated read-only connection before implementation or rollout.

## 9. File-by-file proposed changes after approval

Backend:

- `application.yml`, `application-dev.yml`, `application-staging.yml`, production config: canonical domain/origin and exact CORS values.
- `TenantHostResolver.java`: shared canonical domain parsing, reserved labels, and URL status policy.
- `TenantContextFilter.java` and security configuration: trusted proxy/forwarded-host handling and locked/inactive host behavior.
- `HospitalRegistrationService.java` and `HospitalProvisioningService.java`: use the shared URL builder and preserve existing idempotency.
- `HospitalOwnerInvitationService.java` and email/outbox services: shared tenant invitation URL generation.
- `HospitalUrlService.java`/repository/controller: reconcile lifecycle state with resolver behavior; retain history.
- New backend tests around host resolution, lock state, URL templates, and concurrent slug collisions. No new migration is recommended for the one-primary-subdomain requirement.

Frontend:

- `vite.config.js` and frontend environment examples: port/host/proxy alignment.
- `main.jsx` or a new hostname-context module: platform versus tenant route selection.
- `routes/sections.jsx`: host-aware guards/redirects while preserving existing path compatibility.
- `services/apiClient.js` and session managers: hostname/context-aware session selection.
- Hospital login and invitation acceptance pages: resolve and display tenant context safely.

Infrastructure/documentation:

- Reverse-proxy configuration and deployment manifests: wildcard DNS, TLS, SPA fallback, `/api` routing, and trusted forwarded headers.
- Runbook: tenant creation, reserved names, lock behavior, DNS/certificate renewal, and rollback.

## 10. Testing and verification plan

- Unit: normalize `localhost:5173`, `citycare.localhost:5173`, `citycare.hms.com`, uppercase hosts, ports, nested subdomains, reserved labels, unknown slugs, inactive organizations, and locked URLs.
- Backend security: login on the correct host succeeds; wrong tenant host returns 403; unknown tenant host fails closed; platform login remains platform-scoped; invitations cannot be validated or accepted on another hospital host.
- Persistence: unique slug race, one URL per organization, URL status transitions, idempotent registration retry, and migration validation against an isolated PostgreSQL database.
- Frontend: platform and tenant route matrices, API same-origin behavior, refresh/login/acceptance links, and direct browser navigation with SPA fallback.
- E2E: `localhost:5173`, `citycare.localhost:5173`, and a production-like `citycare.hms.com` host through the actual proxy; verify no cross-tenant data or UI session leakage.
- Operational: DNS wildcard resolution, certificate coverage, forwarded-host behavior, proxy bypass denial, and rollback from a newly issued subdomain.

## 11. Risks and rollback plan

The safest rollout is additive configuration plus host-aware resolution while retaining existing path routes. If tenant-host routing fails, keep the platform/path login available behind an explicit feature flag or revert the proxy wildcard route; do not delete slugs, organizations, URLs, invitation tokens, or historical rows. URL lock should remain a reversible state transition. Any migration, if later proven necessary, must be a new Flyway version and must be backward-compatible with existing `organizations.slug` and `hospital_urls` data.

## Reusable code inventory

Already reusable: organization UUID/slug lookup, `HospitalRegistrationService`, `HospitalUrlService` and history, `TenantHostResolver`, `TenantContextFilter`, JWT organization claims, invitation tenant validation, idempotency service, email outbox, registration/timeline audit records, existing frontend role layouts, and same-origin API client behavior.

## Not checked

No live PostgreSQL connection, applied Flyway metadata, DNS, TLS certificate, reverse-proxy instance, mail provider, or browser E2E run was used. The full clinical module tree was not read file-by-file; it was assessed through tenant-column/search evidence and existing architecture documents. Existing working-tree changes were preserved and not modified.

## Verdict

Healthy foundation, but do not add `hospital_subdomains` for the approved one-primary-subdomain design. First reconcile `organizations.slug` with `hospital_urls`, fix lock/status and domain-template consistency, align local port/host behavior, and add host-aware frontend and proxy tests. Implementation is intentionally stopped here pending explicit approval.
