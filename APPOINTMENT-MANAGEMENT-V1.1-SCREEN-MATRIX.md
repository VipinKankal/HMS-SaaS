# Appointment Management V1.1 — Screen Matrix

| Screen | Route | Existing component | Backend | Status |
|---|---|---|---|---|
| Appointments overview | `/receptionist/appointments/appointment-list` | `AppointmentsPage` | Appointment list/check-in | Partial: table and check-in |
| Book appointment | `/receptionist/appointments/book-appointment` | `AppointmentsPage` | patient, doctor, type, slots, fee, create | Implemented |
| Doctor schedule | `/receptionist/appointments/doctor-schedule` | `SchedulePage` | doctor list; slot lookup from booking | Partial |
| Reschedule / cancel | `/receptionist/appointments/reschedule-cancel` | `AppointmentsPage` | update/cancel | Partial |
| Live queue | `/receptionist/queue/live-queue` | `QueuePage` | OPD queue | Implemented; refreshed after check-in |
| Reports | receptionist report routes | unsupported workflow | report APIs exist elsewhere | Not connected |

All listed screens use loading/error states through the shared receptionist UI components. Appointment details drawer and print/reprint preview are not implemented.
