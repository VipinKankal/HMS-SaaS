# 08 - LAB_TECHNICIAN API List

**Role code:** `LAB_TECHNICIAN` — **NOT IMPLEMENTED** (no literal; no seed). Status: **PROPOSED**. Only `LAB_*` permissions exist.

## Proposed permission grant

| Area | Endpoints | Proposed permission |
|------|-----------|---------------------|
| Lab orders read | GET /api/v1/lab-orders**, /lab/orders** | (UNKNOWN; seed LAB_ORDER_VIEW) |
| Lab samples | GET /lab-samples**, collect | (UNKNOWN) |
| Lab results enter | POST /lab-results**, /lab | LAB_RESULT_ENTER |
| Lab results view | GET /lab-results**, /lab/order-item/{id} | LAB_RESULT_VIEW |
| Lab results verify | (service verify path) | LAB_RESULT_VERIFY |
| Lab results finalize | (service finalize path), POST /lab-reports/reports/{id}/finalize | LAB_RESULT_FINALIZE |
| Lab results amend | PUT /lab-results/results/{id}, POST /lab-reports/reports/{id}/amend | LAB_RESULT_AMEND |
| Lab test master (read) | GET /lab-test-masters**, /lab/tests** | (UNKNOWN) |
| Sample types (read) | GET /sample-types** | (UNKNOWN) |
| Lab orders create | POST /lab-orders** | LAB_ORDER_CREATE (seed) |

## Status per endpoint

- **ALLOW:** none (not implemented).
- **PROPOSED:** above.
- **DENY (by design):** finalize/amend may be separated to a senior/verifier role; billing, RMV/RBAC admin, IPD, Saas*.
- **UNKNOWN:** LabOrder/LabSample/LabReport/TestMaster services call no `requirePermission` → currently open to any authenticated user.

## Gaps

1. **Drift:** `LAB_RESULT_ENTER/VERIFY/FINALIZE/AMEND` are required by `LabResultService` but are **not seeded** in V26 → these operations return 403 on a fresh DB until permissions are inserted and granted.
2. `LabResultController` maps both `POST /lab-results` (enter) and `PUT /lab-results/results/{id}` (amend); the verify/finalize steps exist in `LabResultService` but their HTTP triggers were not clearly identified from the controller mapping — verify before assigning.
3. No result-audit (who entered/verified) permission distinction beyond the four codes above.
