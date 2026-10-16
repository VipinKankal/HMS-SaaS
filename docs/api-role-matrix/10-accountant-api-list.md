# 10 - ACCOUNTANT API List

**Role code:** `ACCOUNTANT` — **NOT IMPLEMENTED** (no literal; no seed). Status: **PROPOSED**. Only billing/payment/refund permissions exist.

## Proposed permission grant

| Area | Endpoints | Proposed permission |
|------|-----------|---------------------|
| Patient bills read | GET /api/v1/patient-bills**, /patient-charges** | PATIENT_BILL_VIEW |
| Patient bills create/issue | POST /patient-bills**, /patient-bills/{billId}/issue | PATIENT_BILL_CREATE |
| Charges | POST /patient-charges | PATIENT_CHARGE_CREATE |
| Payments | GET /patient-payments**, /patient-payments/{id}/transactions | PATIENT_PAYMENT_VIEW |
| Payments record | POST /patient-bills/{billId}/payments, /patient-payments/{paymentId}/transactions | PATIENT_PAYMENT_CREATE |
| Receipts | GET /patient-receipts**, /patient-receipts/{id}/pdf | (UNKNOWN) |
| Refunds read | GET /patient-refunds**, /patient-refunds/{id} | PATIENT_REFUND_VIEW |
| Refunds request | POST /patient-refunds | PATIENT_REFUND_REQUEST |
| Refunds approve | POST /patient-refunds/{refundId}/approve | PATIENT_REFUND_APPROVE |
| Refunds process | POST /patient-refunds/{refundId}/process | PATIENT_REFUND_PROCESS |
| Payment/refund methods | /payment-methods**, /refund-methods** | (UNKNOWN) |
| Reports (finance) | GET /reports/patient-billing, /reports/payments, /reports/refunds, /reports/outstanding | REPORT_VIEW / REPORT_EXPORT |
| Report export | POST /reports/{code}/exports, /reports/exports/{id}/download | REPORT_EXPORT / REPORT_DOWNLOAD |

## Status per endpoint

- **ALLOW:** none (not implemented).
- **PROPOSED:** read/record payment & bill flows. **Recommended split:** ACCOUNTANT gets `REQUEST` only; `APPROVE`/`PROCESS` restricted to a senior finance role.
- **DENY (by design):** Saas* platform billing (`requireAnyRole SUPER_ADMIN,COMPANY_ADMIN`), clinical modules, RBAC admin, master-data writes.
- **UNKNOWN:** receipts, payment/refund method masters lack checks.

## Gaps

1. **Drift:** `PATIENT_BILL_VIEW`, `PATIENT_BILL_CREATE`, `PATIENT_PAYMENT_VIEW`, `PATIENT_PAYMENT_CREATE`, `PATIENT_REFUND_VIEW`, `PATIENT_REFUND_REQUEST/APPROVE/PROCESS` are required by services but **not seeded** in V26 (only `PATIENT_CHARGE_CREATE/UPDATE/DELETE` are seeded) → billing endpoints return 403 on fresh DB.
2. `PATIENT_CHARGE_UPDATE/DELETE` seeded but not enforced anywhere.
3. No permission guards patient-charge reads or receipts.
4. Refund approval/processing is a control point — ensure separation of duties when granting.
