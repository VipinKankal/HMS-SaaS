# Receptionist backend

```text
receptionist/dashboard/
├── controller/ReceptionistDashboardController.java
├── dto/ReceptionistDashboardResponse.java
└── service/ReceptionistDashboardService.java
```

Dashboard aggregation lives here. Reception workflows such as admission requests, handover, worklists and attendant passes remain in `modules/receptionist/`, where their entities, repositories and shared services belong.
