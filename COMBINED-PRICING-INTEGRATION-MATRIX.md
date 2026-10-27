# COMBINED-PRICING-INTEGRATION-MATRIX.md

## Integration Matrix — Combined Pricing Audit

**Legend:**
- VERIFIED — Implemented and validated by tests
- IMPLEMENTED_NOT_VERIFIED — Code exists, no direct test evidence
- PARTIAL — Partially implemented, some gaps remain
- BLOCKED_POLICY — Blocked by missing business/policy decision
- MISSING — Not implemented
- REGRESSION — Previously working, now broken

---

### Module: Doctor Consultation Fee Management (HOSPITAL_OWNER)

| Requirement | Current Implementation | Backend | Frontend | Database | Tests | Status |
|-------------|----------------------|---------|----------|----------|-------|--------|
| Paired consultation + follow-up fees | DoctorConsultationPricing service with paired fee fields | Yes | Yes (DoctorFeesPage) | V71/V72 service_price_versions extension | DoctorFeePolicyTest (5), DoctorConsultationPricingIntegrationTest (9) | VERIFIED |
| Central pricing + branch overrides | Deterministic override precedence, append-only effective-dated history | Yes | Yes | service_price_versions | Integration tests | VERIFIED |
| Initial setup, single/bulk revisions | Preview + explicit confirmation, all rows validate before insert | Yes | Yes | Preview operation tables | Integration tests | VERIFIED |
| Percentage/fixed/exact changes | BigDecimal server-side calculation | Yes | Yes | NUMERIC(19,4) | Policy tests | VERIFIED |
| Persisted preview + confirmation | 30-minute expiry, actor-bound, idempotent publish | Yes | Yes | doctor_fee_operations/rows | Integration tests | VERIFIED |
| Stale-preview protection | Base version revalidation under transaction-scoped locks | Yes | No | DB constraints | Integration tests | VERIFIED |
| Concurrent publication protection | Doctor locks, cannot duplicate initial setup | Yes | No | Advisory locks | Integration tests | VERIFIED |
| CSV/XLSX import/export | UTF-8, XLSX formula/XML entity rejection, ISO 8601 dates | Yes | Yes | N/A | Policy tests | VERIFIED |
| Read-only analytics | Consultation volume, billed/collected/refunded attribution | Yes | Yes | Existing invoice items | Analytics tests | VERIFIED |
| 7-day follow-up eligibility | Day 0-7 inclusive, same patient/doctor/hospital/branch, completed_at anchor | Yes | Yes (appointment-fees.test) | follow_up_eligibility_anchors | Integration tests | VERIFIED |
| Receptionist fee lookup + booking validation | Unpriced doctors visible, paid booking disabled | Yes | Yes | Appointment snapshots | appointment-fees.test | VERIFIED |
| Owner-only publication | HOSPITAL_OWNER required, hospital from auth context | Yes | N/A | N/A | Security tests | VERIFIED |

---

### Module: Laboratory Test Management & Pricing (HOSPITAL_OWNER)

| Requirement | Current Implementation | Backend | Frontend | Database | Tests | Status |
|-------------|----------------------|---------|----------|----------|-------|--------|
| Immutable test pricing | Persisted previews, append-only versions, DB trigger protection | Yes | Yes | V73, laboratory_price_operations | LaboratoryPricingPolicyTest, LaboratoryPricingIntegrationTest | VERIFIED |
| Exact/fixed/percentage adjustments | BigDecimal, 4-decimal HALF_UP, server-calculated | Yes | Yes | NUMERIC(19,4) | Policy tests | VERIFIED |
| CSV/XLSX import/export | Bounded templates, validation, persisted preview, confirmation | Yes | Yes | N/A | Policy tests | VERIFIED |
| Package price preview + confirmation | Composition-bound, active composition, included tests | Yes | Yes (PackagePricingPage) | V88 lab_package_price_operations | laboratory-package-pricing.test | VERIFIED |
| Database-backed analytics | Actual invoices, revenue queries | Yes | Yes (PricingAnalyticsPage) | invoice/charge tables | Analytics tests | VERIFIED |
| Order-linked billing snapshots | Order amounts, version IDs preserved, retry idempotent | Yes | Yes (LaboratoryBillingPanel) | patient_charges with lab_order_item_id | LabOrderBillingServiceTest, LaboratoryBillingSnapshotTest | VERIFIED |
| Receptionist billing integration | Preview, charge confirmation, draft invoice, issuance | Yes | Yes | Existing invoice infrastructure | laboratory-billing.test | VERIFIED |
| Draft-only discount/tax policies | Draft configuration, live application blocked | Yes | Yes (DiscountsPage, TaxRulesPage) | V76 lab_discounts, lab_tax_rules | Draft validation tests | PARTIAL |
| Branch/central effective resolution | Branch first, then central fallback | Yes | Yes | service_price_versions | Integration tests | VERIFIED |
| Scheduled effective dates | Future versions, lazy activation | Yes | Yes | STATUS_SCHEDULED | Integration tests | VERIFIED |
| Stale-preview rejection | 30-minute expiry, base version revalidation | Yes | Yes | Preview tables | Integration tests | VERIFIED |
| Atomic publication | All-or-nothing version insertion | Yes | No | Transaction + advisory locks | Integration tests | VERIFIED |
| Concurrent publication | Competing previews cannot both publish | Yes | No | Advisory locks | Integration tests | VERIFIED |
| Idempotent retries | Same operation returns success, no duplicate version | Yes | No | Unique constraints | Integration tests | VERIFIED |
| Cross-tenant rejection | Organization-scoped, auth-derived org ID | Yes | N/A | FK to organizations | Security tests | VERIFIED |
| Standalone lab package purchase/order linkage | No contract exists | No | No | N/A | N/A | BLOCKED_POLICY |
| Package duplicate-charge suppression | Not implemented (no purchase contract) | No | No | N/A | N/A | BLOCKED_POLICY |

---

### Module: Radiology & Imaging Pricing (HOSPITAL_OWNER)

| Requirement | Current Implementation | Backend | Frontend | Database | Tests | Status |
|-------------|----------------------|---------|----------|----------|-------|--------|
| Immutable versioned pricing | DB trigger rejects mutation/deletion, legacy versions included | Yes | Yes | V79 radiology_price_operations | RadiologyPricingPostgresTest | VERIFIED |
| Atomic bulk publication | Transaction-scoped advisory locks, all-or-nothing | Yes | Yes | radiology_price_operations | Integration tests | VERIFIED |
| Central/branch effective resolution | Branch override precedes central within scope | Yes | Yes | service_price_versions | Integration tests | VERIFIED |
| Billing snapshot integration | Version, amount, currency, service name preserved | Yes | Yes | patient_charges with radiology_order_id | RadiologyBillingIntegrationTest | VERIFIED |
| IPD package consumption | Covered services consume allowance, zero-payable snapshot | Yes | Yes | ipd_package_consumption | RadiologyPackageBillingTest | VERIFIED |
| Notification deduplication | Database dedup keys, transactional retry scanner | Yes | Yes | laboratory_notification_dedup pattern | NotificationServiceTest | VERIFIED |
| Database-backed analytics | Service/branch order volumes, charged/billed amounts | Yes | Yes | invoice/charge tables | Analytics tests | VERIFIED |
| Published price versions | Effective resolution by timestamp, no owner-visit dependency | Yes | Yes | service_price_versions | Integration tests | VERIFIED |
| Scheduled pricing | Future effective dates, no premature override | Yes | Yes | STATUS_SCHEDULED | Integration tests | VERIFIED |
| Source-linked imaging order charges | Radiology order ID on charge, generic charges redirected | Yes | Yes | radiology_order_id FK | RadiologyBillingIntegrationTest | VERIFIED |
| Immutable financial snapshots | Charge snapshots preserved after price revision | Yes | Yes | patient_charge snapshot columns | Billing tests | VERIFIED |
| Invoice creation | Recognizes radiology snapshots, branch/currency validation | Yes | Yes | patient_bills/items | Billing tests | VERIFIED |
| Concurrent invoice protection | FOR UPDATE locking on radiology charges | Yes | No | row locks | Billing tests | VERIFIED |
| Package-covered imaging services | IPD package coverage only, no standalone imaging packages | Yes | Yes | ipd_package_coverage_versions | PackageBillingTest | PARTIAL |
| Extra imaging services outside coverage | Billable under existing coverage contract | Yes | Yes | N/A | PackageBillingTest | VERIFIED |
| Durable notification dedup | Branch-authorized, central suppressed where override applies | Yes | Yes | notification_dedup tables | Notification tests | VERIFIED |
| Server-side pagination | Local pagination (page size 20), first 100 branches | Partial | Yes | N/A | N/A | PARTIAL |
| Outpatient imaging packages | Not implemented (separate from IPD coverage) | No | No | N/A | N/A | MISSING |

---

### Module: IPD Pricing & Package Management (HOSPITAL_OWNER)

| Requirement | Current Implementation | Backend | Frontend | Database | Tests | Status |
|-------------|----------------------|---------|----------|----------|-------|--------|
| Admission + accommodation tariff snapshots | Version, amount, currency, scope, time snapshotted | Yes | Yes | ipd_admission_pricing, ipd_charge_sources | IpdPricingPostgresTest | VERIFIED |
| Rolling 24-hour billing cycles | Admission-wide, transfers don't restart clock | Yes | Yes | Occupancy timestamps | IpdAccommodationCalculatorTest (10) | VERIFIED |
| Final partial-cycle grace rule | <=2h waived, >2h weighted full day | Yes | Yes | Calculator logic | Calculator tests | VERIFIED |
| Branch and central pricing | Bed → room → ward resolution, branch override before central | Yes | Yes | service_price_versions IPD kinds | IPD tests | VERIFIED |
| Deposit ledger | Locked requirement, append-only collection/application/refund | Yes | Yes (IpdFinancialPanel) | ipd_admission_deposit_requirements | Payment tests (9) | VERIFIED |
| Authorized package activation | Server timestamp, Doctor confirmation + IPD_PACKAGE_ACTIVATE permission | Yes | Yes (IpdPackagePanel) | V82 ipd_package_activations | Package tests | VERIFIED |
| Included-service quantity consumption | Clinical evidence + quantity consumption, once only | Yes | Yes | ipd_package_service_deliveries | Package tests | VERIFIED |
| Cancellation reconciliation | Supported where completed occupancy evidence exists | Yes | Partial | Credit/debit notes | Cancellation tests | PARTIAL |
| Insurance/TPA financial clearance | Existing restricted permission, payer/authorization history | Yes | Yes | ipd_payer_versions | Clearance tests | VERIFIED |
| Package definition version snapshotted | Definition/coverage/price versions at activation | Yes | Yes | ipd_package_coverage_versions | Package tests | VERIFIED |
| Activation expiry timestamp | Server-set expiry, coverage time-bound | Yes | Yes | ipd_package_activations.expiry | Package tests | VERIFIED |
| Actor and approval evidence | Doctor confirmation recorded at activation | Yes | Yes | ipd_package_activations | Package tests | VERIFIED |
| Concurrency and idempotency | Transactional, one snapshot + one charge | Yes | Yes | Unique constraints | Concurrency tests | VERIFIED |
| Package conversion financial posting | Not implemented | No | No | N/A | N/A | BLOCKED_POLICY |
| Active-stay accommodation cancellation settlement | Not implemented | No | No | N/A | N/A | BLOCKED_POLICY |
| Emergency tariff manufacture | Not implemented, missing evidence is blocker | No | No | N/A | N/A | BLOCKED_POLICY |
| Doctor medical clearance | Doctor-only, existing permission | Yes | Yes | discharge_clearances | Clearance tests | VERIFIED |
| Financial clearance | Restricted permission, full settlement or Owner exception | Yes | Yes | ipd_financial_review_requests | Clearance tests | VERIFIED |

---

### Module: Shared Patient Charges, Invoices, Payments, Refunds

| Requirement | Current Implementation | Backend | Frontend | Database | Tests | Status |
|-------------|----------------------|---------|----------|----------|-------|--------|
| Valid hospital + branch on every charge | Auth-derived orgId and branchId | Yes | Yes (billing panels) | patient_charges org/branch FK | Charge tests | VERIFIED |
| Canonical source reference | Order/admission ID on every clinical charge | Yes | Yes | lab_order_item_id, radiology_order_id, admission_id | Charge tests | VERIFIED |
| No generic charge bypass | LAB_TEST/RADIOLOGY/IPD_LOCKED service types rejected | Yes | N/A | Service type validation | Charge tests | VERIFIED |
| Authoritative server price | Price from snapshot, not client input | Yes | Yes | Charge unitPrice from snapshot | Billing tests | VERIFIED |
| Historical orders retain snapshots | Immutable charge snapshots, not repriced | Yes | Yes | patient_charges immutable fields | Billing tests | VERIFIED |
| Later revision never reprices earlier order | Charge snapshots immutable after creation | Yes | Yes | snapshot columns | Billing tests | VERIFIED |
| Idempotent charge creation | Same visit/order returns existing charge | Yes | Yes | Advisory locks, unique indexes | Charge tests | VERIFIED |
| Concurrent invoice protection | FOR UPDATE on radiology charges, bill locking | Yes | Yes | Row locks | BillServiceTest | VERIFIED |
| Invoice source traceability | Charge IDs → order/admission IDs on bill items | Yes | Yes | patient_bill_items charge references | Bill tests | VERIFIED |
| Currency matches financial context | Organization currency, IPD currency lock | Yes | Yes | currency_code on charges/bills | Payment tests | VERIFIED |
| Unpriced legacy orders not silently priced | Missing price blocks charging, no auto-assignment | Yes | Yes | N/A | Billing tests | VERIFIED |
| Issued invoices not rewritten | ISSUED bills immutable, adjustments via new documents | Yes | Yes | Bill status transition policy | Bill tests | VERIFIED |
| Refunds require authorized approval | REQUESTED → APPROVED → PROCESSED with permissions | Yes | Yes | patient_refunds status | Refund tests | VERIFIED |
| Payments not fabricated | Payment only on issued bills, amount <= outstanding | Yes | Yes | patient_payments status | Payment tests | VERIFIED |
| No invented clinical evidence | Missing evidence = blocker, no default values | Yes | Yes | N/A | Clearance tests | VERIFIED |

---

### Module: Shared Pricing Infrastructure

| Requirement | Current Implementation | Backend | Frontend | Database | Tests | Status |
|-------------|----------------------|---------|----------|----------|-------|--------|
| OwnerPricingService | DOCTOR_FEE, LAB_TEST, RADIOLOGY_PROCEDURE kinds | Yes | N/A | service_price_versions | OwnerPricingServiceTest | VERIFIED |
| service_price_versions | Shared financial history, immutable, versioned | Yes | N/A | Core table | All pricing tests | VERIFIED |
| Effective price resolution | Time-based, branch-first then central fallback | Yes | N/A | SQL resolution queries | Resolution tests | VERIFIED |
| Immutable version enforcement | DB triggers, STATUS_SUPERSEDED + effective_to | Yes | N/A | Triggers on service_price_versions | Immutability tests | VERIFIED |
| Preview persistence | Operation + row tables, actor-bound, 30-min expiry | Yes | N/A | *_price_operations/rows | Preview tests | VERIFIED |
| Scheduled activation | Lazy activation on read, no cron dependency | Yes | N/A | STATUS_SCHEDULED → STATUS_ACTIVE | Activation tests | VERIFIED |
| BigDecimal calculations | 4-decimal HALF_UP, NUMERIC(19,4) DB precision | Yes | N/A | NUMERIC columns | All pricing tests | VERIFIED |
| No JS floating-point | All money calcs server-side Java | Yes | N/A | N/A | N/A | VERIFIED |
| Future versions don't override current | STATUS_SCHEDULED doesn't affect effective reads | Yes | N/A | Time-filtered queries | Resolution tests | VERIFIED |
| Historical snapshots not modified | Price changes insert new version only | Yes | N/A | Immutable triggers | Immutability tests | VERIFIED |

---

### Module: Notifications

| Requirement | Current Implementation | Backend | Frontend | Database | Tests | Status |
|-------------|----------------------|---------|----------|----------|-------|--------|
| Pricing publication events | Durable queue, transactional scanner | Yes | Yes (notification bell) | notification_logs | NotificationServiceTest | VERIFIED |
| Scheduled effective activation | Activation notifications, exclude superseded | Yes | Yes | pricing_events tables | Notification tests | VERIFIED |
| Branch recipient selection | Active branch staff assigned | Yes | Yes | notification recipients | Notification tests | VERIFIED |
| Central pricing with branch override | Central suppressed where override applies | Yes | No | Resolution logic | Notification tests | VERIFIED |
| Financial review events | IPD financial review, no patient/clinical content | Yes | Yes | ipd_financial_review_requests | Notification tests | VERIFIED |
| IPD package events | Activation, expiry, coverage change events | Yes | Yes | package activation events | Package tests | VERIFIED |
| Notification deduplication | Database event keys, transactional | Yes | Yes | notification_dedup tables | Dedup tests | VERIFIED |
| Read/unread state | Read state tracking | Yes | Yes | notification_user_read_state | Notification tests | VERIFIED |
| Clear All persistence | Clear state tracking | Yes | Yes | notification_user_clear_state | Notification tests | VERIFIED |
| Retry behavior | Delivery retry, failure doesn't roll back price | Yes | Yes | attempt_count, next_attempt_at | Notification tests | VERIFIED |

---

### Module: RBAC & Tenant Security

| Requirement | Current Implementation | Backend | Frontend | Database | Tests | Status |
|-------------|----------------------|---------|----------|----------|-------|--------|
| Owner access to own hospital | HOSPITAL_OWNER, org from auth context | Yes | Yes | Organization FK | Security tests | VERIFIED |
| Owner rejection for other hospital | Organization match validation | Yes | N/A | N/A | Security tests | VERIFIED |
| Branch-scoped clinical/billing access | Branch ID from auth context | Yes | Yes | Branch FK | Security tests | VERIFIED |
| Unauthorized branch rejection | Branch organization match | Yes | N/A | N/A | Security tests | VERIFIED |
| Receptionist pricing publication denial | No PRICE_PUBLISH permission for receptionist | Yes | N/A | Permission catalog | Security tests | VERIFIED |
| Doctor pricing publication denial | No pricing publication for DOCTOR role | Yes | N/A | Permission catalog | Security tests | VERIFIED |
| HOSPITAL_ADMIN pricing publication denial | No Owner pricing rights for admin | Yes | N/A | Permission catalog | Security tests | VERIFIED |
| Anonymous access rejection | JWT required on all pricing/billing endpoints | Yes | N/A | N/A | Security tests | VERIFIED |
| Forged hospital identity rejection | Org ID from auth, not client-supplied | Yes | N/A | N/A | Security tests | VERIFIED |
| Forged branch identity rejection | Branch ID from auth, validated against org | Yes | N/A | N/A | Security tests | VERIFIED |
| Read vs write separation | Distinct permissions for VIEW/CREATE/APPROVE | Yes | Yes | Role permissions | Security tests | VERIFIED |
| Financial clearance permissions | Restricted IPD_BILLING_CLEARANCE_APPROVE | Yes | Yes | Permission catalog | Clearance tests | VERIFIED |
| Package activation permission | IPD_PACKAGE_ACTIVATE, no default grant | Yes | Yes | Permission catalog | Package tests | VERIFIED |
