# Receptionist Patient / Appointment E2E Report

| Flow | Status | Evidence |
|---|---|---|
| Search patient → profile → book | PARTIAL | Existing finder/profile booking handoff remains; browser E2E not run. |
| Book → check-in → canonical OPD visit/token → queue | IMPLEMENTED, NOT BROWSER VERIFIED | Existing appointment/OPD service path creates or reuses the OPD visit and frontend invalidates both caches. |
| Directory display names | IMPLEMENTED, NOT API-TESTED | New response projection and UI consumption. |
| Print/reprint, document retrieval, family copy, timelines | NOT VERIFIED / incomplete | Required authorized contracts or browser fixtures unavailable. |

No database was reset and no production/demo data was introduced.
