# Hospital Admin backend

`dashboard/` contains Hospital Admin-only aggregation. It preserves `GET /api/v1/staff/dashboard` and delegates staff records, repositories and branch scope to `modules/staff/`.

```text
hospitaladmin/dashboard/
├── controller/HospitalAdminDashboardController.java
├── dto/HospitalAdminDashboardResponse.java
└── service/HospitalAdminDashboardService.java
```

There are no Hospital Admin-owned entities, repositories or mappers. Shared staff workflows remain under `modules/staff/` so Hospital Owner and other valid callers use one set of business rules.
