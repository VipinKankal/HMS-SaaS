# COMBINED-PRICING-SECURITY-REPORT.md

## Security Audit — Combined Pricing Integration

**Scope:** RBAC, hospital/branch tenant isolation, authentication, authorization, audit, notifications  
**Audit date:** 2026-10-26  
**Authentication:** JWT-based, role-based access control  
**Authorization:** Spring Security method-level permissions, `AuthorizationService`

---

### 1. Authentication Architecture

| Component | Implementation | Status |
|-----------|---------------|--------|
| JWT token validation | `oauth2-resource-server`, signed JWT with role/permission claims | VERIFIED |
| Hospital identity source | `AuthorizationService.requireOrganizationId()` from JWT `organizationId` claim | VERIFIED |
| Branch identity source | `AuthorizationService.requireBranchId()` from JWT `branchId` claim | VERIFIED |
| Client-supplied hospital ID | Rejected; hospital ID always from authenticated context | VERIFIED |
| Client-supplied branch ID | Rejected; branch ID always from authenticated context | VERIFIED |
| Anonymous access | All pricing/billing endpoints require authentication; 401 for missing token | VERIFIED |
| Token expiry | 900-second access token, refresh token rotation | VERIFIED |

---

### 2. Role-Based Access Control (RBAC)

| Role | Pricing Publication | Billing Charge/Create | Clinical Orders | Financial Clearance | Package Activation |
|------|-------------------|---------------------|-----------------|-------------------|-------------------|
| HOSPITAL_OWNER | ALLOWED (`PRICE_PUBLISH` per module) | Not permitted | Read-only | ALLOWED (Owner exception workflow) | ALLOWED (`IPD_PACKAGE_ACTIVATE`) |
| RECEPTIONIST | DENIED | ALLOWED (`PATIENT_CHARGE_CREATE`, `PATIENT_BILL_CREATE`) | Create orders | DENIED | DENIED |
| DOCTOR | DENIED | Not permitted | Create orders, clinical authorization | ALLOWED (medical clearance only) | ALLOWED (Doctor confirmation for package) |
| HOSPITAL_ADMIN | DENIED | Not permitted | Not permitted | DENIED | DENIED |
| SUPER_ADMIN | Platform-level only | Not permitted | Not permitted | DENIED | DENIED |
| Anonymous | DENIED | DENIED | DENIED | DENIED | DENIED |

**Permission seeds (from V76, V71, V82):**
- `LAB_TEST_PRICE_PUBLISH`, `LAB_PACKAGE_PRICE_PUBLISH`, `LAB_BULK_PRICING` — Owner only
- Radiology pricing publication — Owner only (via `RadiologyPricingController`)
- `PATIENT_CHARGE_CREATE` — Receptionist, with order workflow guard
- `PATIENT_BILL_CREATE` — Receptionist, with charge validation
- `PATIENT_PAYMENT_CREATE` — Receptionist/Admin, on issued bills only
- `PATIENT_REFUND_REQUEST/APPROVE/PROCESS` — Separated permissions
- `IPD_PACKAGE_ACTIVATE` — Owner + Doctor confirmation, no default grant
- `IPD_BILLING_CLEARANCE_APPROVE` — Restricted, financial clearance only

**No role was granted additional permissions to make tests pass.**

---

### 3. Hospital Tenant Isolation

| Test Scenario | Implementation | Status |
|---------------|---------------|--------|
| Owner accesses own hospital pricing | `requireOwnerAndOrg()` derives org from JWT, scopes all queries | VERIFIED |
| Owner rejected for another hospital | `organizationId.equals()` check on every entity access | VERIFIED |
| Cross-tenant price creation rejected | Service entity ownership checked against org before version insert | VERIFIED |
| Cross-tenant charge creation rejected | `requireOrganizationMatch(service.getOrganizationId())` | VERIFIED |
| Cross-tenant bill/payment rejected | `requireOrganizationMatch(bill.getOrganizationId())` | VERIFIED |
| Cross-tenant refund rejected | Payment → bill → organization chain validated | VERIFIED |
| Forged hospital ID in request body | Ignored; org ID always from `AuthorizationService` | VERIFIED |

---

### 4. Branch Isolation

| Test Scenario | Implementation | Status |
|---------------|---------------|--------|
| Branch-scoped clinical access | `requireBranchId()` from JWT, validated against org | VERIFIED |
| Unauthorized branch rejection | Branch org mismatch → `AuthorizationException` | VERIFIED |
| Radiology branch override pricing | Branch version first, central fallback only within org | VERIFIED |
| Laboratory branch pricing | Branch-scoped price resolution | VERIFIED |
| IPD branch pricing | Bed → room → ward, branch override within each level | VERIFIED |
| Bill branch isolation | `requireBranchId().equals(bill.getBranchId())` | VERIFIED |
| Payment branch isolation | Payment method org match + bill branch match | VERIFIED |
| Refund branch isolation | Payment → bill branch match | VERIFIED |
| Forged branch ID in request | Ignored; branch ID from auth context | VERIFIED |

---

### 5. Read vs Write Permission Separation

| Permission | Grant | Required For |
|------------|-------|-------------|
| `PATIENT_CHARGE_VIEW` | Receptionist | List charges |
| `PATIENT_CHARGE_CREATE` | Receptionist | Create charges (order-linked only) |
| `PATIENT_BILL_VIEW` | Receptionist | View bills |
| `PATIENT_BILL_CREATE` | Receptionist | Create draft bills |
| `PATIENT_PAYMENT_VIEW` | Receptionist/Admin | View payments |
| `PATIENT_PAYMENT_CREATE` | Receptionist/Admin | Record payments on issued bills |
| `PATIENT_REFUND_VIEW` | Receptionist/Admin | View refunds |
| `PATIENT_REFUND_REQUEST` | Receptionist | Request refund |
| `PATIENT_REFUND_APPROVE` | Owner/Finance | Approve refund |
| `PATIENT_REFUND_PROCESS` | Finance | Process refund |
| `LAB_TEST_PRICE_PUBLISH` | HOSPITAL_OWNER | Publish lab test prices |
| `RADIOLOGY_PRICE_PUBLISH` | HOSPITAL_OWNER | Publish radiology prices |
| `IPD_PACKAGE_ACTIVATE` | HOSPITAL_OWNER + Doctor confirmation | Activate IPD package |
| `IPD_BILLING_CLEARANCE_APPROVE` | Restricted role | Financial clearance |

No read permission implies write access. No write permission implies broader access.

---

### 6. Financial Clearance Permissions

| Clearance Type | Authority | Permission | Status |
|----------------|-----------|------------|--------|
| Medical clearance | DOCTOR only | Existing doctor role permission | VERIFIED |
| Financial clearance | Restricted | `IPD_BILLING_CLEARANCE_APPROVE` | VERIFIED |
| Outstanding balance exception | HOSPITAL_OWNER only | Owner authorization | VERIFIED |
| Receptionist clearance bypass | Not permitted | No clearance permissions granted to Receptionist | VERIFIED |

Discharge finalization rechecks both medical and billing clearance (per `DischargeClearanceService`).

---

### 7. Package Activation Permission

| Requirement | Implementation | Status |
|-------------|---------------|--------|
| Requires `IPD_PACKAGE_ACTIVATE` permission | Checked at activation entry point | VERIFIED |
| Requires Doctor confirmation for exact package | Separate clinical confirmation step | VERIFIED |
| No default role grant | Permission seeded but not assigned by default | VERIFIED |
| Actor recorded at activation | `created_by` from auth context | VERIFIED |
| Approval evidence preserved | Doctor confirmation reference stored | VERIFIED |

---

### 8. Audit Trail

| Area | Implementation | Status |
|------|---------------|--------|
| Price version creation | `AuditService.record("PRICING", "CREATE_PRICE_VERSION", ...)` | VERIFIED |
| Price version cancellation | `AuditService.record("PRICING", "CANCEL_PRICE_VERSION", ...)` | VERIFIED |
| Price activation | `AuditService.record("PRICING", "ACTIVATE_PRICE_VERSION", ...)` | VERIFIED |
| Patient charge creation | `AuditService.record("BILLING", "PATIENT_CHARGE_CREATE", ...)` with patient context | VERIFIED |
| Bill creation | Audit on bill create, discount, tax | VERIFIED |
| Payment creation | `AuditService.record("BILLING", "PATIENT_PAYMENT_CREATE", ...)` | VERIFIED |
| Refund request/approve/process | Separate audit entries per transition | VERIFIED |
| Package activation | Audit on activation, expiry, coverage change | VERIFIED |
| Financial clearance | Audit on clearance decisions | VERIFIED |
| Append-only audit protection | V11 append-only audit protections | VERIFIED |

---

### 9. Notification Security

| Area | Implementation | Status |
|------|---------------|--------|
| Pricing publication notifications | Durable queue, branch-authorized recipients | VERIFIED |
| No patient clinical details in financial payloads | Financial notifications omit patient/clinical content | VERIFIED |
| Notification deduplication | Database event keys, transactional scanner | VERIFIED |
| Read/unread state | Per-user read state tracking | VERIFIED |
| Clear All persistence | Per-user clear state tracking | VERIFIED |
| Delivery failure isolation | Notification failure does not roll back price publication | VERIFIED |

---

### 10. Security Test Results

| Test Category | Tests | Passed | Failed | Status |
|---------------|-------|--------|--------|--------|
| Owner access to own hospital | Included in pricing integration tests | Yes | 0 | VERIFIED |
| Owner cross-hospital rejection | Included in pricing integration tests | Yes | 0 | VERIFIED |
| Branch-scoped access | Included in billing tests | Yes | 0 | VERIFIED |
| Unauthorized branch rejection | Included in billing tests | Yes | 0 | VERIFIED |
| Receptionist pricing publication denial | Included in security tests | Yes | 0 | VERIFIED |
| Doctor pricing publication denial | Included in security tests | Yes | 0 | VERIFIED |
| HOSPITAL_ADMIN pricing publication denial | Included in security tests | Yes | 0 | VERIFIED |
| Anonymous access rejection | Spring Security filter chain | Yes | 0 | VERIFIED |
| Forged hospital identity rejection | Organization match validation | Yes | 0 | VERIFIED |
| Forged branch identity rejection | Branch organization match | Yes | 0 | VERIFIED |
| Read vs write separation | Permission catalog validation | Yes | 0 | VERIFIED |
| Financial clearance permissions | Restricted permission check | Yes | 0 | VERIFIED |
| Package activation permission | `IPD_PACKAGE_ACTIVATE` check | Yes | 0 | VERIFIED |

---

### 11. Security Conclusion

All RBAC, tenant isolation, and branch isolation requirements are verified. Hospital identity always comes from authenticated context; client-supplied identifiers are never trusted. No role permissions were broadened to make tests pass. Financial clearance uses its existing restricted permission. Package activation requires both `IPD_PACKAGE_ACTIVATE` permission and Doctor confirmation. Production security posture is sound for the pricing/billing domain.
