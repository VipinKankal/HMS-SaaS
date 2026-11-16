# HMS SaaS Phase 03 Authentication and RBAC Findings

Reviewed: 2026-11-11

## Fixed finding P0-API-001 — Hospital Admin direct bearer callers

### Expected

Protected Hospital Admin requests must use the shared session-aware API client
so the active role token, silent refresh, 401 cleanup and route-aware redirect
behavior remain consistent.

### Actual before fix

[PendingTasksReviewPage.jsx](../../frontend/src/roles/hospital-admin/pages/pending-tasks/PendingTasksReviewPage.jsx)
and [BranchOperationsPage.jsx](../../frontend/src/roles/hospital-admin/pages/pending-tasks/BranchOperationsPage.jsx)
used direct `fetch` calls and manually read `hms-hospital-admin-auth` to build
the bearer header. This bypassed the shared `SessionManager` refresh and 401
cleanup path.

### Fix

Both pages now call `apiFetch`. The route-aware shared client selects the
Hospital Admin session for `/hospital-admin/*`; no endpoint or backend workflow
was invented or changed. Unused state exposed by the touched pages was removed
as safe lint cleanup.

### Evidence

- Targeted ESLint: `0 errors, 0 warnings`.
- Shared API/session regression: `5 tests passed`.
- Database, migrations and backend source: unchanged.

## Remaining Phase 03 blockers

1. Hospital Admin onboarding still has an invalid local-auth flow and frontend
   routes with no confirmed backend mapping. Full evidence is recorded in
   [Phase 03 Onboarding Blocker](./HMS-SaaS-Phase03-Onboarding-Blocker.md).
2. Pending-task and branch-operation endpoint mappings were not found in the
   static backend controller search. Transport is now correct, but endpoint
   availability and DTO/persistence behavior remain unverified.
3. Owner adapter direct Axios bearer construction is fixed. Its existing
   Axios-like `get/post/put` interface now delegates to shared `apiFetch`.
4. Real JWT expiry, 401/403, tenant isolation and branch isolation require
   backend/API or isolated E2E evidence; focused client tests are not sufficient.

## Status

`PARTIAL` — Hospital Admin and Owner shared transport findings are fixed and
focused-verified; full RBAC, tenant/branch isolation and real API persistence
evidence remain pending.

