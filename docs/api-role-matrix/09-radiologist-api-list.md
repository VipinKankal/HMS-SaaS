# 09 - RADIOLOGIST API List

**Role code:** `RADIOLOGIST` — **NOT IMPLEMENTED** (no literal; no seed). Status: **PROPOSED**. Only `RADIOLOGY_*` and `PACS_*` permissions exist.

## Proposed permission grant

| Area | Endpoints | Proposed permission |
|------|-----------|---------------------|
| Radiology orders read | GET /api/v1/radiology/orders**, /radiology/studies** | RADIOLOGY_ORDER_VIEW (seed) |
| Radiology order create | POST /radiology/orders | RADIOLOGY_ORDER_CREATE |
| Study workflow | POST /radiology/studies/{id}/start, /complete | (UNKNOWN) |
| Reports | GET /radiology/studies/{studyId}/report, POST /radiology/studies/{studyId}/report, PUT /radiology/reports/{reportId} | RADIOLOGY_REPORT_VIEW (seed) |
| Report finalize | POST /radiology/reports/{reportId}/finalize | RADIOLOGY_REPORT_FINALIZE |
| Report amend | POST /radiology/reports/{reportId}/amend | RADIOLOGY_REPORT_AMEND |
| PACS studies | GET /pacs/studies**, /dicom/studies**, viewer, series, instances | PACS_VIEW |
| PACS ingest | POST /pacs/studies**, /dicom/studies** | PACS_STUDY_CREATE |
| PACS sync | POST /pacs/studies/{id}/sync | PACS_STUDY_SYNC |
| PACS health | GET /pacs/health, /dicom/health | PACS_HEALTH_VIEW |
| Procedure/modality masters (read) | GET /radiology/procedures**, /procedure-categories**, /modalities** | (UNKNOWN) |

## Status per endpoint

- **ALLOW:** none (not implemented).
- **PROPOSED:** above.
- **DENY (by design):** billing, RBAC admin, company/org/tenant admin, Saas*.
- **UNKNOWN:** radiology study/procedure/modality services lack checks.

## Gaps

1. **Drift:** `RADIOLOGY_REPORT_FINALIZE` and `RADIOLOGY_REPORT_AMEND` are required by `RadiologyReportService` but **not seeded** in V26 → 403 until inserted/granted.
2. `RadiologyStudyController` (start/complete/report) and `RadiologyOrderController` (GET/schedule) lack permission checks.
3. No separation of "report author" vs "report finalizer" beyond FINALIZE/AMEND codes.
