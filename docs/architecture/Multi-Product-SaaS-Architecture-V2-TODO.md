# Multi-Product SaaS Architecture V2 — Work TODO

**Goal:** Existing HMS को सुरक्षित रखते हुए platform-level `SUPER_ADMIN`, छह-role HMS product boundary और future-ready multi-product foundation लागू करना।

## Status legend

- `[x]` Completed
- `[~]` In progress
- `[ ]` Pending
- `[!]` Blocked or requires explicit approval

## Completed foundation

- [x] V2 target architecture documentation बनाई गई।
- [x] Read-only repository architecture audit पूरा किया।
- [x] Role/database contract audit पूरा किया।
- [x] Read-only role inventory SQL तैयार की गई।
- [x] Isolated PostgreSQL role inventory चलाया गया।
- [x] Confirm किया कि isolated database में legacy role rows नहीं हैं।
- [x] Backend compile सफल किया गया।
- [x] Legacy role references का production-code inventory पूरा किया गया।

## Phase 1 — Role contract implementation

- [x] `SUPER_ADMIN` को platform-only role रखा गया।
- [x] HMS staff provisioning को approved roles तक सीमित किया।
- [x] `LABORATORY_STAFF` role लागू किया।
- [x] `RADIOLOGY_STAFF` role लागू किया।
- [x] Laboratory authorization checks update किए।
- [x] Radiology authorization checks update किए।
- [x] Clinical credential checks update किए।
- [x] Legacy role test fixtures update किए।
- [x] Staff integration test tenant-host/auth setup ठीक करना।
- [x] Role assignment के लिए explicit regression tests जोड़ना।
- [x] Legacy role submission पर rejection test जोड़ना।
- [x] Platform role को organization/branch assignment से reject करने का test जोड़ना।

## Phase 2 — Backend platform/product boundary

- [x] Existing `modules`, `roles` और `security` packages का approved ownership map बनाना।
- [x] Platform capabilities की canonical ownership तय करना।
- [x] HMS business modules की canonical ownership तय करना।
- [x] Product context model तय करना (`HMS` अब active product)।
- [x] Product registry boundary define करना।
- [x] Product-aware backend authorization का JWT/context foundation और reusable product guard जोड़ना।
- [x] Cross-product access default-deny test जोड़ना।
- [!] Package movement केवल ownership map और approval के बाद।

## Phase 3 — Tenant and security hardening

- [x] JWT में product, organization और branch scope contract finalize करना।
- [x] Backend पर JWT claims को server-side scope से validate करना।
- [ ] Organization-level access tests पूरा करना।
- [ ] Branch-level access tests पूरा करना।
- [ ] Cross-tenant read/write denial tests पूरा करना।
- [ ] Super Admin platform-only access tests पूरा करना।
- [ ] Wrong-host access tests पूरा करना।
- [ ] Invitation acceptance को correct hospital host से verify करना।
- [ ] Security audit और access-log coverage verify करना।

## Phase 4 — Frontend portal architecture

- [ ] Super Admin layout और navigation को platform-only verify करना।
- [ ] HMS layout और navigation को product-only verify करना।
- [ ] Role-based route guards centralize करना।
- [ ] Tenant/product context के बिना sensitive API calls रोकना।
- [ ] Centralized session और API clients verify करना।
- [ ] छह HMS roles के route/permission tests पूरा करना।
- [ ] Platform-host और tenant-host E2E tests पूरा करना।
- [ ] Shared components का controlled reuse review करना।

## Phase 5 — Database architecture

- [ ] Platform data और HMS data ownership map finalize करना।
- [ ] Existing tables को platform/HMS ownership में classify करना।
- [ ] Tenant columns और branch scope coverage verify करना।
- [ ] Database-level uniqueness और foreign-key constraints review करना।
- [ ] Flyway history validate करना।
- [ ] Existing migrations को edit/renumber न करने की पुष्टि करना।
- [ ] Required schema changes के लिए separate forward migration plan बनाना।
- [!] Database migration केवल reviewed plan और approval के बाद।

## Phase 6 — Product readiness boundaries

- [x] SCHOOL को future/inactive product के रूप में document किया।
- [x] POS को future/inactive product के रूप में document किया।
- [x] CRM को future/inactive product के रूप में document किया।
- [x] ERP को future/inactive product के रूप में document किया।
- [ ] Future products के लिए कोई role seed न होने की verification जोड़ना।
- [ ] Future products के लिए कोई active workflow न होने की verification जोड़ना।
- [ ] Future product activation के लिए separate design gate document करना।

## Phase 7 — Verification and acceptance

- [ ] Backend compile दोबारा verify करना।
- [ ] Role-focused backend integration tests green करना।
- [ ] Full backend test suite चलाना।
- [ ] Frontend lint चलाना।
- [ ] Frontend unit tests चलाना।
- [ ] Frontend build चलाना।
- [ ] Browser E2E workflows चलाना।
- [ ] Security regression report बनाना।
- [ ] Architecture acceptance checklist complete करना।
- [ ] Final implementation gap report बनाना।

## Phase 8 — Delivery gates

- [ ] Current working-tree changes की review boundary तय करना।
- [!] Architecture acceptance approval लेना।
- [ ] Git commit strategy तय करना।
- [ ] GitHub repository/branch work करना।
- [ ] CI/CD pipeline design और implementation करना।
- [!] Deployment के लिए अलग approval लेना।
- [!] Production deployment करना।

## Current immediate queue

1. `[~]` Current staff integration suite को green करना।
2. `[ ]` Role assignment और legacy-role rejection tests जोड़ना।
3. `[ ]` Backend security regression suite चलाना।
4. `[ ]` Frontend role/portal route verification करना।
5. `[ ]` Product-context design finalize करना।

## Rules

- Existing HMS workflows सुरक्षित रहेंगे।
- Existing Flyway migrations edit या renumber नहीं होंगी।
- Future products activate या seed नहीं होंगे।
- Package movement बिना approved ownership map नहीं होगा।
- Deployment और CI/CD architecture acceptance के बाद ही होंगे।

