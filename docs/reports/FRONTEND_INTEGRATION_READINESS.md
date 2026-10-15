# HMS SaaS Backend — Frontend Integration Readiness

**Generated**: 2026-10-14  
**Assessment**: Based on 82 controllers, 100+ endpoints, authentication flows, and API contract stability

---

## Overall Readiness: FRONTEND CAN START WITH RESTRICTIONS

### Authentication Contract — READY
| Flow | Endpoint | Request | Response | Status |
|------|----------|---------|----------|--------|
| Login | `POST /api/v1/auth/login` | `{email, password, mfaCode?, organizationId}` | `{accessToken, refreshToken, expiresIn, mfaRequired, user}` | ✅ Stable |
| MFA Setup | `POST /api/v1/auth/mfa/setup` | — | `{secret, qrCodeUrl, recoveryCodes}` | ✅ Stable |
| MFA Enable | `POST /api/v1/auth/mfa/enable` | `{code}` | `{recoveryCodes}` | ✅ Stable |
| MFA Disable | `POST /api/v1/auth/mfa/disable` | `{password}` | — | ✅ Stable |
| Refresh | `POST /api/v1/auth/refresh` | `{refreshToken}` | `{accessToken, refreshToken, expiresIn}` | ✅ Stable |
| Logout | `POST /api/v1/auth/logout` | `{refreshToken}` | — | ✅ Stable |
| Logout All | `POST /api/v1/auth/logout-all` | — | — | ✅ Stable |
| Change Password | `POST /api/v1/auth/change-password` | `{currentPassword, newPassword}` | — | ✅ Stable |
| Forgot Password | `POST /api/v1/auth/forgot-password` | `{email, organizationId}` | — | ✅ Stable |
| Reset Password | `POST /api/v1/auth/reset-password` | `{token, newPassword}` | — | ✅ Stable |
| Current User | `GET /api/v1/me` | — | `{id, email, name, roles, permissions, features, branches, organization}` | ✅ Stable |
| Branch Select | `POST /api/v1/me/branches/{branchId}/select` | — | `{selectedBranchId}` | ✅ Stable |

**Known Issue**: MFA enabled=false (default) blocks ALL privileged roles (HOSPITAL_ADMIN, COMPANY_ADMIN, SUPER_ADMIN) from login — must enable MFA in config before frontend testing.

---

## Core Domain APIs — READY (with caveats)

### Patient Management — READY
| Endpoint | Method | Auth | Permission | Notes |
|----------|--------|------|------------|-------|
| List Patients | `GET /api/v1/patients` | JWT | `PATIENT_VIEW`* | *Not enforced — only org match |
| Get Patient | `GET /api/v1/patients/{id}` | JWT | `PATIENT_VIEW`* | *Not enforced |
| Create Patient | `POST /api/v1/patients` | JWT | `PATIENT_CREATE`* | *Not enforced |
| Update Patient | `PUT /api/v1/patients/{id}` | JWT | `PATIENT_UPDATE`* | *Not enforced |
| Archive Patient | `PATCH /api/v1/patients/{id}/archive` | JWT | `PATIENT_UPDATE`* | *Not enforced |
| Identifiers/Contacts/Consents/Vitals | CRUD under `/patients/{id}/...` | JWT | *Not enforced | Sub-resources work |

### Appointments — READY
| Endpoint | Method | Auth | Permission | Notes |
|----------|--------|------|------------|-------|
| List | `GET /api/v1/appointments` | JWT | `APPOINTMENT_VIEW` | ✅ Enforced |
| Get | `GET /api/v1/appointments/{id}` | JWT | `APPOINTMENT_VIEW` | ✅ Enforced |
| Create | `POST /api/v1/appointments` | JWT | `APPOINTMENT_CREATE` | ✅ Enforced |
| Update | `PUT /api/v1/appointments/{id}` | JWT | `APPOINTMENT_UPDATE` | ✅ Enforced |
| Confirm | `POST /api/v1/appointments/{id}/confirm` | JWT | `APPOINTMENT_UPDATE` | ✅ Enforced |
| Check-in | `POST /api/v1/appointments/{id}/check-in` | JWT | `APPOINTMENT_UPDATE` | ✅ Enforced |
| Cancel | `POST /api/v1/appointments/{id}/cancel` | JWT | `APPOINTMENT_CANCEL` | ✅ Enforced |
| Complete | `POST /api/v1/appointments/{id}/complete` | JWT | `APPOINTMENT_UPDATE` | ✅ Enforced |

### OPD Visits — READY
| Endpoint | Method | Auth | Permission | Notes |
|----------|--------|------|------------|-------|
| List | `GET /api/v1/opd-visits` | JWT | `OPD_VIEW` | ✅ Enforced |
| Create | `POST /api/v1/opd-visits` | JWT | `OPD_CREATE` | ✅ Enforced |
| Update Status | `POST /api/v1/opd-visits/{id}/status` | JWT | `OPD_UPDATE`/`CONSULTATION_COMPLETE` | ✅ Enforced |
| Queue | `GET /api/v1/opd/queue` | JWT | `OPD_VIEW` | ✅ Enforced |
| Call/Start | `POST /api/v1/opd/queue/{id}/call\|start` | JWT | `OPD_UPDATE` | ✅ Enforced |

### Clinical — READY
| Endpoint | Method | Auth | Permission | Notes |
|----------|--------|------|------------|-------|
| Consultations CRUD | `/opd-visits/{visitId}/consultations` | JWT | `OPD_VIEW`/`CONSULTATION_CREATE`/`CONSULTATION_COMPLETE`/`CONSULTATION_AMEND` | ✅ Enforced |
| Diagnoses CRUD | `/opd-visits/{visitId}/diagnoses` | JWT | `OPD_VIEW`/`CONSULTATION_CREATE`/`CONSULTATION_AMEND` | ✅ Enforced |
| Prescriptions CRUD | `/opd-visits/{visitId}/prescriptions` | JWT | `OPD_VIEW`/`CONSULTATION_CREATE`/`CONSULTATION_COMPLETE`/`CONSULTATION_AMEND` | ✅ Enforced |
| Activate/Complete/Cancel Rx | `POST /prescriptions/{id}/activate\|complete\|cancel` | JWT | `CONSULTATION_CREATE`/`CONSULTATION_COMPLETE`/`CONSULTATION_AMEND` | ✅ Enforced |
| Clinical Notes | `/consultations/{id}/notes` + `/opd/visits/{id}/clinical-notes` | JWT | `OPD_VIEW`/`CONSULTATION_CREATE`/`CONSULTATION_COMPLETE`/`CONSULTATION_AMEND` | ✅ Enforced |

---

## Domain APIs Requiring Backend Fixes First

### ❌ Patient Billing — NOT READY
| Issue | Impact on Frontend |
|-------|-------------------|
| `PatientChargeService.create()` missing permission check | Frontend can create charges without `PATIENT_CHARGE_CREATE` — backend allows it but shouldn't |
| `PatientBill` nullable tenant columns | Data integrity risk — fix before trusting DB constraints |

### ❌ SaaS Billing — NOT READY
| Issue | Impact on Frontend |
|-------|-------------------|
| Invoice create lacks idempotency | Frontend retry on network error → duplicate invoices |
| Coupon usage race | Concurrent coupon use may exceed limits |

### ❌ Subscription — NOT READY
| Issue | Impact on Frontend |
|-------|-------------------|
| No expiry worker | Frontend shows "ACTIVE" but subscription actually expired |
| No renewal flow | No "Renew" button possible — manual only |
| Hardcoded feature map | New modules won't appear in feature list without deploy |

### ❌ IPD — NOT READY
| Issue | Impact on Frontend |
|-------|-------------------|
| Zero permission checks | Any user can admit/discharge — frontend must enforce or backend fix required |

### ❌ Document — NOT READY
| Issue | Impact on Frontend |
|-------|-------------------|
| `/content` endpoint token-only, no re-validation | **Security risk** — leaked token grants cross-tenant access |

### ❌ Master Data — NOT READY
| Issue | Impact on Frontend |
|-------|-------------------|
| ServiceMaster/Department list = cross-tenant read | Frontend can see other orgs' masters |

---

## API Contract Consistency

| Aspect | Status | Details |
|--------|--------|---------|
| Pagination | ✅ Consistent | `PageRequest` → `PageResponse<T>` with `content, page, size, totalElements, totalPages` |
| Error Format | ✅ Consistent | `ApiErrorResponse: {timestamp, status, error, message, path, requestId}` |
| Validation Errors | ✅ Consistent | `ValidationErrorResponse: {fieldErrors: [{field, message}], globalErrors: []}` |
| Success Envelope | ✅ Consistent | `ApiResponse<T>: {success, data, message, requestId}` |
| Date Format | ✅ ISO-8601 | `yyyy-MM-dd'T'HH:mm:ss.SSSZ` |
| UUID Format | ✅ Standard | Lowercase with hyphens |
| Monetary Values | ✅ String | Serialized as string to avoid JS precision loss |

---

## Endpoint Inventory Summary (Frontend-Relevant)

| Domain | Endpoint Count | Auth Required | Permissions Enforced | Ready |
|--------|----------------|---------------|---------------------|-------|
| auth | 15 | Mixed | Self-service | ✅ |
| user (admin) | 10 | JWT | ✅ | ✅ |
| rbac | 10 | JWT | Partial (PermissionController ❌) | ⚠️ |
| patient | 19 | JWT | ❌ (org only) | ⚠️ |
| appointment | 14 | JWT | ✅ | ✅ |
| doctor | 20+ | JWT | ✅ | ✅ |
| opd | 14 | JWT | ✅ | ✅ |
| clinical | 30+ | JWT | ✅ | ✅ |
| ipd | 25+ | JWT | ❌ | ❌ |
| laboratory | 25+ | JWT | Partial (branch gap) | ⚠️ |
| radiology | 20+ | JWT | Partial (branch gap) | ⚠️ |
| dicom | 15 | JWT | ✅ | ⚠️ (PACS stub) |
| document | 12 | JWT | ❌ (content endpoint) | ❌ |
| patientbilling | 30+ | JWT | ⚠️ (charge create) | ⚠️ |
| saasbilling | 20+ | JWT | ⚠️ (idempotency) | ⚠️ |
| subscription | 15+ | JWT | ⚠️ (expiry/renewal) | ⚠️ |
| organization | 5 | JWT | ⚠️ (list scope) | ⚠️ |
| branch | 5 | JWT | ⚠️ (list scope) | ⚠️ |
| patientportal | 10 | Session | ✅ | ✅ |
| notification | 10 | JWT | ❌ | ❌ |
| report | 20+ | JWT | ✅ | ⚠️ (secret) |
| master | 16 | JWT | ❌ (cross-tenant read) | ❌ |

---

## Recommended Frontend Start Sequence

### Phase 1: Start Immediately (Stable, Complete AuthZ)
1. **Authentication** — Login, MFA, Refresh, Logout, Password Reset, Me, Branch Select
2. **Appointments** — Full CRUD + state transitions
3. **OPD Visits + Queue** — Full CRUD + queue operations
4. **Clinical** — Consultations, Diagnoses, Prescriptions, Notes
5. **Doctors** — Profiles, Schedules, Leaves, Fees
6. **Patient Portal** — Patient auth, resource access

### Phase 2: Start After Backend Fixes (1-2 weeks)
7. **Patient Management** — Add permission constants to backend, then integrate
8. **Patient Billing** — Fix charge permission, add DB constraints
9. **Laboratory/Radiology** — Add branch checks to detail endpoints
10. **Organization/Branch/Company** — Fix list scoping for COMPANY_ADMIN

### Phase 3: Require Significant Backend Work
11. **IPD** — Implement full permission model
12. **Document** — Fix token re-validation
13. **SaaS Billing** — Add idempotency, fix coupon race
14. **Subscription** — Add expiry worker, renewal flow
15. **Notification** — Add RBAC
16. **Master Data** — Add org filters
17. **DICOM** — Clarify PACS integration scope

---

## OpenAPI/Swagger Availability
- **Endpoint**: `/v3/api-docs` + `/swagger-ui.html`
- **Status**: Enabled in all profiles
- **Coverage**: All 82 controllers documented
- **Note**: No authentication in Swagger UI — frontend team should use token from login

---

## WebSocket / Real-time
- **None implemented** — No WebSocket endpoints found
- **Notifications**: Polling via `GET /api/v1/notifications` or webhook for external

---

## File Upload/Download Contracts

| Domain | Upload | Download |
|--------|--------|----------|
| Document | `POST /api/v1/documents` (base64) | `GET /api/v1/documents/{id}/content?token=` (signed token) |
| Patient Portal | N/A | Via signed token from portal resource endpoints |
| Reports | N/A | `POST /api/v1/reports/exports/{id}/download` → token → `GET /exports/{id}/content?token=` |

**Max Upload**: No limit enforced (base64 in JSON) — **backend fix needed**
**MIME Types**: No validation — **backend fix needed**

---

## Rate Limiting
| Endpoint Pattern | Limit | Window |
|------------------|-------|--------|
| `/api/v1/auth/**` | 20 req | 60 sec |
| `/api/v1/auth/forgot-password` | 5 req | 300 sec |
| `/api/v1/auth/reset-password` | 5 req | 300 sec |
| `/api/v1/portal/**` | 60 req | 60 sec |
| Other | Not configured | — |

---

## CORS Configuration
- **Dev/Staging**: `localhost:3000`, `localhost:5173` (configurable)
- **Production**: Must set `HMS_SECURITY_CORS_ALLOWED_ORIGINS` explicitly
- **Credentials**: `allowCredentials = true`

---

## Conclusion
**Frontend can start TODAY on Phase 1 domains** (Auth, Appointments, OPD, Clinical, Doctors, Patient Portal) — these have stable contracts, complete authorization, and passing tests.

**Phase 2 domains** need minor backend fixes (1-2 weeks).

**Phase 3 domains** require significant backend work before safe integration.

**Critical blocker for ALL frontend work**: Enable MFA in config (`hms.security.mfa.enabled=true`) or privileged roles cannot log in.