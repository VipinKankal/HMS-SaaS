# SUPER_ADMIN plan CRUD and provisioning verification

## Implemented changes

* `frontend/.super-admin-source/frontend/src/pages/super-admin/Subscriptions.jsx`
  now provides live Plan create, view, edit, activate/deactivate, guarded delete, search, status
  filter, loading/error/empty states, and a live Create Subscription dialog.
* `frontend/src/services/plan.js` adds the existing-controller delete call.
* `backend/src/main/java/com/hms/subscription/controller/PlanController.java` exposes
  `DELETE /api/v1/plans/{id}`.
* `backend/src/main/java/com/hms/subscription/service/PlanService.java` rejects deletion when a
  subscription references the plan (`PLAN_IN_USE`).
* `backend/src/main/java/com/hms/subscription/repository/SubscriptionRepository.java` provides the
  reference count used by the safe-delete policy.

The UI reuses `GET/POST/PUT /api/v1/plans` and the new safe delete endpoint. Activation and
deactivation use the existing `PUT /api/v1/plans/{id}` DTO by changing only `status`; no duplicate
plan API was introduced. Created active plans are refreshed into the shared store, which feeds both
Create Subscription and Create Hospital.

## Results actually verified

| Check | Result |
| --- | --- |
| Frontend production build (`npm run build`) | Passed |
| Frontend unit tests (`npm test -- --run`) | Passed: 3 files, 14 tests |
| Backend compile (`mvn -q -DskipTests compile`) | Passed |
| Backend plan unit test (`mvn -q -Dtest=PlanServiceTest test`) | Passed |
| Isolated PostgreSQL Spring smoke attempt | Started a temporary loopback PostgreSQL cluster and Spring context; no completed Surefire result was produced by the harness run |
| Browser Playwright workflow | Not run: existing tests exercise `/internal/saas/onboarding`, not the active `/super-admin` screen, and require a running API plus seeded SUPER_ADMIN credentials |

## Provisioning and security design covered by implementation

The atomic endpoint accepts one request with a company-scoped idempotency key. FLOW-01 creates the
organization-level `PENDING` subscription with null branch ID. FLOW-02 creates one `PENDING`
subscription per branch. It validates the selected company and active plan at service boundaries,
and records an owner `PENDING_PAYMENT` invitation intent without delivering email inside the
transaction. Equal idempotent retries return the stored response; changed payloads conflict.

## Remaining blockers

This is not a completed browser/database verification of Create Plan -> Create Hospital. Dedicated
PostgreSQL integration tests for the new provisioning endpoint (FLOW-01, FLOW-02, rollback,
authorization, and concurrent idempotency) and Playwright tests targeting `/super-admin` still need
to be authored and run against an isolated authenticated fixture. The existing E2E suite is for a
different `/internal/saas/onboarding` workflow, so reporting it as verification of this screen
would be inaccurate.
