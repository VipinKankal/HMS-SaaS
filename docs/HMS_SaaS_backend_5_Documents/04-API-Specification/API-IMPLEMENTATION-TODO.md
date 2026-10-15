# API Implementation Master TODO

Cross-agent register: OpenCode implementation + Codex verification.
- OpenCode work: `OPENCODE-API-TODO.md`
- Codex work: `CODEX-API-TODO.md`

## Completed (this session: 2026-10-13)

| Area | Task IDs | Endpoints / Changes |
|------|----------|---------------------|
| **LAB** | LAB-01..24 | `/api/v1/lab/*` aliases on LabSample, LabResult, LabReport controllers (11 new) |
| **DCM** | DCM-01..05 | `/api/v1/dicom/*` aliases on PacsController; optional radiologyStudyId; GET /series/{id}/instances |
| **SBIL** | SBIL-18..34 | `/api/v1/saas/*` aliases + SaasRefund stack + 6 SaasReport endpoints at `/api/v1/saas/reports` |
| **NOTIF** | NOTIF-03..07 | V22 migration (read_at); POST /notifications/{id}/read, POST /notifications/read-all; template CRUD |
| **DOCM** | DOCM-01..05 | GET /documents/{id}/download (alias); GET /documents/{id}/versions |
| **RPT** | RPT-01..17 | 11 hospital report explicit slugs + 6 SaaS report endpoints; 11 new tenant-scoped providers |
| **WHK** | WHK-02, WHK-03 | POST /api/v1/webhooks/payments/saas (HMAC + idempotent); POST /api/v1/webhooks/pacs (HMAC + sync) |

## Verification Results

- `mvn -o -q compile` / `test-compile`: clean ✅
- Mock suite: 695 tests, 0 failures, 0 errors, 58 skipped ✅
- Isolated PostgreSQL: 11 tests (DatabaseFoundationIntegrationTests 4 + NotificationIntegrationTests 7), 0 failures ✅

## Remaining Work (verification/audit scope)

| Area | Task IDs | Notes |
|------|----------|-------|
| **Global** | GLB-06..14, GLB-16, GLB-18 | Permission coverage, tenant/branch isolation audit, error codes, OpenAPI docs, BigDecimal audit |
| **Patient** | PAT-01..13 | Email/mobile/identifier filters, contact/identifier/consent class-level mappings |
| **OPD** | OPD-09..10 | Visit-level vitals API |
| **Portal** | PORT-01..17 | Refresh/PUT me, DICOM studies |
| **Export/Health** | EXP-01..03, HLTH-01..02 | Contract verification |