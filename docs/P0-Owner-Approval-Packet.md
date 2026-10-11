# HMS SaaS — P0 Owner Approval Packet

**Status: DRAFT FOR OWNER DECISIONS.** Nothing in this packet is approved by its inclusion. The existing Database Design Decision Register remains authoritative; after explicit owner decisions, record them there through the established approval process. Do not implement rules marked unresolved until that record is updated.

## Approval record

For each item, the accountable owner should mark **Approve / Reject / Revise**, record exact scope and exceptions, and identify the decision date. Blank means pending. Product recommendations below are not approvals.

| ID | Owner decision | Decision |
|---|---|---|
| P0-1 | Tenant and branch data scope/enforcement | Pending owner response |
| P0-2 | Internal identity lookup and email normalization | Pending owner response |
| P0-3 | Authentication and refresh-token lifecycle | Pending owner response |
| P0-4 | RBAC and protected-operation evaluation | Pending owner response |
| P0-5 | Permission freshness and revocation | Pending owner response |
| P0-6 | Branch membership, selection and access | Pending owner response |

## P0-1 — Tenant and branch data scope

- **Source evidence:** Master Specification §§3–5 and 81; Backend Specification §§7–9; Security/RBAC Specification §§4–8; Workflow Specification §§2–4; Document 02 §§3 and 118 and Table 07. Document 02 defines patients as organization-owned and subscriptions as branch-level. It requires organization/branch consistency where both apply. D-10 in the existing register says the complete child-table inventory, optional-branch cases, and enforcement mechanism are unresolved. B2-D10-01 approves only that plans are company-owned; it does not approve downstream subscription eligibility or tenant-pair rules.
- **Recommendation:** Approve a table/column inventory that classifies every record as company-, organization-, branch-, or organization-plus-branch-scoped, identifies branch-optional cases, and requires server-derived tenant context. Enforce the approved pairs with composite database constraints where feasible and tenant-aware service/query checks. Do not accept client-supplied tenant IDs as authority.
- **Alternatives:** Database composite FKs for all scoped child records; centralized tenant-aware repository/service enforcement with explicitly documented database controls; staged enforcement after approved data cleanup.
- **Impact/dependencies:** This gates every Organization/Branch list/read/update API and all patient, clinical, billing, document and reporting queries. It depends on D-02 nullability, D-03 FK inventory, D-04 actions and D-07 index coverage.
- **Required approval:** Product/tenant owner, security owner and database architecture. Approve the exact table list and optionality, not only a general principle.
- **Owner response:** Pending.

## P0-2 — Internal identity lookup and email normalization

- **Source evidence:** Backend Specification §10 defines login as email plus password and loads user status, roles, permissions and branches. Document 02 Table 08 says a user's email is unique within an organization according to authentication policy; it does not set comparison/normalization rules. D-05 lists `users.email` scope and case/normalization as unresolved. Patient portal identity is separate (Backend §13; Security §§25 and 28–30).
- **Recommendation:** Use an organization-scoped login identity, consistent with Table 08. Approve a canonical email comparison rule (recommended: trim surrounding whitespace and case-fold for lookup and uniqueness while preserving the submitted/display value separately). Require an organization selector or another approved disambiguator when the same normalized email exists in multiple organizations. Keep patient-portal identity separate.
- **Alternatives:** Exact stored-value comparison without normalization; globally unique normalized email; organization-scoped exact email; explicit organization selection at login.
- **Impact/dependencies:** Determines login lookup, duplicate-account handling, database uniqueness, registration validation and the identity claims placed in tokens. Depends on P0-1 and D-05. Existing rows would need a duplicate/collision review before introducing a unique index.
- **Required approval:** Identity/product owner, security owner and database architecture. Approve scope and canonicalization independently.
- **Owner response:** Pending.

## P0-3 — Authentication and refresh-token lifecycle

- **Source evidence:** Backend Specification §§10–12 defines login, refresh, logout and password-change endpoints; it requires hashed password storage, short-lived access tokens, hashed/revocable/expiring refresh tokens and login audit. Security/RBAC Specification §§28–39 requires lockout, rate limits, rotation and session controls. Document 02 Tables 09–11 and 10 require credential hashes, refresh-token hashes/expiry/revocation and login audit fields. The sources do not set access/refresh lifetimes, maximum concurrent sessions, rotation-reuse response, token-family behavior, lockout threshold/duration, or all-device logout semantics. Existing decision package records those gaps.
- **Recommendation:** Approve short-lived access JWTs and single-use refresh rotation; store only a hash of each random refresh secret; revoke the consumed token at rotation; on detected reuse revoke the related session/token family and require re-authentication. Define absolute and idle refresh expiry, per-user/device session limits, logout-current-session and logout-all behavior, and configurable lockout/rate limits. The current 15-minute access lifetime and BCrypt-12 encoder are implementation defaults, not approved production policy.
- **Alternatives:** Opaque server-side session tokens; rotate and revoke only the old token without family revocation; access-token revocation through token-version checks; bounded revocation list for compromised access tokens.
- **Impact/dependencies:** Controls account takeover, logout behavior, credential-stuffing resistance, operational storage and token validation. Depends on P0-2 identity scope, P0-4/P0-5 authority behavior and an approved audit/redaction policy (D-11).
- **Required approval:** Identity/security owner, application security and privacy/compliance. Approve all lifetimes and revocation semantics before exposing auth endpoints.
- **Owner response:** Pending.

## P0-4 — RBAC and protected-operation evaluation

- **Source evidence:** Backend Specification §§8–15; Security/RBAC Specification §§10–27 and 40; API Specification §§72–73. Document 02 Tables 12–16 define role/permission and user/branch relationships. The security formula requires authentication, organization match, branch access, active role, permission, feature entitlement, resource ownership and business rules. The API matrix identifies roles and limits; it explicitly says actual access is permission-level. SaaS Billing is restricted to SUPER_ADMIN and COMPANY_ADMIN; hospital roles and PATIENT have no SaaS Billing access.
- **Recommendation:** Evaluate permissions, role status/scope, tenant context, branch membership, resource ownership and subscription feature entitlement as distinct checks. Treat the API role matrix as a ceiling/role classification, not a replacement for permission grants. Keep patient portal principals separate. Require explicit permissions for listed high-risk operations.
- **Alternatives:** Central authorization service used by all services; method-security guards backed by a shared authorization service; deny-by-default permission checks with policy-specific resource predicates.
- **Impact/dependencies:** Gates every protected API and prevents role-only or company-admin clinical access. Depends on P0-1, P0-5 and P0-6, plus approved role/permission data provisioning and status semantics.
- **Required approval:** Product/security owner and domain owners for clinical, finance and platform operations. Approve any exceptions to the published matrices.
- **Owner response:** Pending.

## P0-5 — Permission freshness, token claims and revocation

- **Source evidence:** Backend Specification §§10–14 defines loading roles/permissions at login and includes `tokenVersion` in its conceptual claims. Security/RBAC Specification §§31, 39–40 requires minimal claims, session security and object-level authorization. Neither spec says whether permission changes take effect immediately, at refresh, or at access-token expiry. Current `JwtAccessTokenClaims` contains roles and token version but no permissions; current code does not load or recheck authority.
- **Recommendation:** Resolve current user, role, permission and scope assignments from the database (or a bounded cache with explicit invalidation) for protected requests. Keep JWT claims minimal and use `tokenVersion`/session revocation to invalidate sessions after credential or privilege changes. Do not assume a role claim is a permission grant. Set and approve the maximum stale-authority window.
- **Alternatives:** Include permission claims in access tokens and accept staleness until short expiry; immediate database lookup every request; versioned cache invalidated on role/permission changes.
- **Impact/dependencies:** Determines latency, cache design, token size and how quickly revoked access takes effect. Depends on P0-3 lifecycle, P0-4 permission evaluation, audit rules and role-change event handling.
- **Required approval:** Security architecture and identity/product owner.
- **Owner response:** Pending.

## P0-6 — Branch membership, branch selection and access

- **Source evidence:** Backend Specification §§7–9; Security/RBAC Specification §§8–12; API Specification §12 defines `POST /api/v1/me/branches/{branchId}/select` and says the backend must verify access. Document 02 Table 15 permits `user_roles.branch_id` NULL for organization roles and requires branch_id for branch-level roles; Table 16 defines user/branch assignments, organization and a `(user_id, branch_id)` unique scope. Security §11 explicitly states that role assignment is not branch access. Assignment status vocabulary and transition behavior are not exhaustive.
- **Recommendation:** Require an active user-branch assignment and matching organization for every branch-scoped operation; resolve selected branch server-side and ensure it belongs to the authenticated organization. A branch-scoped role does not itself grant membership. Approve the allowed assignment statuses and the selected-branch session/token behavior.
- **Alternatives:** Explicit branch ID per request with membership verification; server-side selected-branch session; short-lived token carrying selected branch but revalidated against assignment/version.
- **Impact/dependencies:** Blocks safe branch listing, switching and all branch-scoped reads/writes. Depends on P0-1 tenant classification, P0-4 RBAC, P0-5 freshness and D-06 status lifecycle.
- **Required approval:** Tenant security owner, product owner and database/application architecture.
- **Owner response:** Pending.

## Organization/Branch vertical slice — contract boundary

### Already specified/approved source contracts

- Document 04 §§11–12 lists organization and branch list/create/read/update/status endpoints and requires tenant control; branch selection must check user access.
- Document 06 §§6–7 says Company Admin creates an organization; required organization concepts include name, code, contact, address and status; first branch is called “Main Branch”; branch settings are initialized.
- Document 02 Tables 01–03 define fields and explicit `Required` markers. Approved Batch 1 decisions cover UUIDv4 app IDs (D-01/D-01A), explicit Required markers (D-02 Stage 1), the two FKs and restrictive actions, exact code scopes (`companies.code`, `(organizations.company_id, code)`, `(branches.organization_id, code)`), stored-value comparison without trimming/case/Unicode normalization, no non-ID DB defaults, and app-owned UTC timestamps.

### Contract gaps that block production implementation

- The endpoint spec provides paths and verbs but no complete request/response DTOs, update/status payloads, pagination/filter rules or field-level validation contract.
- A Company Admin's company identity must be server-derived, but the current JWT claims do not include `companyId`; organization context is not a substitute for company scope.
- Tenant membership, organization list scope, create authority, branch membership, branch switching and role/permission checks depend on P0-1/P0-4/P0-5/P0-6.
- Organization/branch status values and allowed transitions are not exhaustive (D-06). Branch timezone/currency/settings values have no approved defaults. “Main Branch” does not define a branch code or settings values.
- Do not accept a client-supplied company/organization as authorization. Do not create a synthetic default status, timezone, currency, or branch settings payload.

### Safe implementation boundary

Existing schema and repository mappings may be verified against already approved Batch 1 scopes. Production controllers/services, tenant filters, or authorization expressions must wait for the approval record to resolve the gaps above. Patient/Hospital Billing and Company-to-Hospital SaaS Billing, including their separate tax records, stay entirely outside this slice.
