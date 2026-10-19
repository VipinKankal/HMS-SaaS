# Hospital Owner Invitation Acceptance HTTP 500 Fix Report

Date: 2026-10-19

## Exact exception and root cause

`HospitalOwnerInvitationController` invokes `HospitalOwnerInvitationService.accept(request, requestHost)`. That host-aware overload performed `findByTokenHashForUpdate`, a JPA `PESSIMISTIC_WRITE` lookup, but it was not transactional. Only the no-host convenience overload had `@Transactional`.

The host-aware HTTP path therefore failed with `jakarta.persistence.TransactionRequiredException` when acquiring the pessimistic invitation-token lock. It escaped the global handler as an unexpected exception and became HTTP 500.

## Fix

Added `@Transactional` to the host-aware `accept(InvitationAcceptRequest, String)` method. The complete owner creation, password credential hash, role assignment, branch assignments, invitation acceptance update, and audit entry now execute in one transaction for the controller path. Any failure rolls the transaction back.

## Transaction-state verification

Read-only inspection of `sveea` after the reported failed request found:

- Invitation is still `PENDING` and not accepted.
- No tenant user was created.
- No tenant role assignment was created.

No partial account exists and no duplicate owner was created.

## Changed files

- `backend/src/main/java/com/hms/invitation/service/HospitalOwnerInvitationService.java`
- `backend/src/test/java/com/hms/invitation/HospitalOwnerInvitationServiceTest.java`

## Tests

| Test | Result |
| --- | --- |
| `mvn -q -DskipTests compile` | Passed |
| `mvn -q -Dtest=HospitalOwnerInvitationServiceTest test` | Passed; includes host-bound transaction regression assertion |
| FLOW-01/FLOW-02 isolated integration suite | Not passed: pre-existing fixture collision (`ORGANIZATION_SLUG_ALREADY_EXISTS`, HTTP 409) before the acceptance step. It does not validate or invalidate this fix. |

## Security and behavior retained

- Tenant-host binding remains enforced before account creation.
- SHA-256 invitation token lookup, expiration, and single-use pessimistic locking remain intact.
- Password policy and BCrypt hashing remain in `UserService`.
- SUPER_ADMIN and subscription onboarding logic are unchanged.
- The global handler continues to return structured domain errors for expected validation/conflict failures.

## Remaining manual step

The port-8080 process is an IntelliJ-managed HMS backend process. Restart that existing IntelliJ Run configuration so it loads the compiled transactional method, then submit the existing pending `sveea` acceptance form once. Do not resend the invitation. Verify a 200 response, accepted invitation state, owner login, and dashboard separately. This report does not claim the real invitation was accepted.
