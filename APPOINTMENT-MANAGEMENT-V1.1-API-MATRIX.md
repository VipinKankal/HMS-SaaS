# Appointment Management V1.1 — API Matrix

| Method | Route | Operation | Permission / scope | Frontend |
|---|---|---|---|---|
| GET | `/api/v1/appointments` | List branch appointments | `APPOINTMENT_VIEW`, organization + branch | Appointments page |
| GET | `/api/v1/appointments/{id}` | Appointment detail | `APPOINTMENT_VIEW`, organization + branch | API available; no drawer |
| POST | `/api/v1/appointments` | Book | `APPOINTMENT_CREATE`, validates patient/doctor/schedule/fee | Booking form |
| PUT | `/api/v1/appointments/{id}` | Reschedule | `APPOINTMENT_UPDATE`, revalidates slot | Reschedule form |
| POST | `/api/v1/appointments/{id}/cancel` | Cancel | `APPOINTMENT_CANCEL`, valid transition | Reschedule form |
| POST | `/api/v1/appointments/{id}/check-in` | Check in and create/reuse OPD visit | `APPOINTMENT_CHECK_IN`, organization + branch | Appointment table |
| GET | `/api/v1/appointments/available-slots` | Availability | `APPOINTMENT_CREATE`, branch roster/holiday/leave/block/appointment checks | Booking form |
| GET | `/api/v1/appointments/consultation-fee` | Effective fee | `APPOINTMENT_CREATE`, owner-approved price | Booking form |
| GET | `/api/v1/opd/queue` | Queue/token records | `OPD_VIEW`, current branch | Queue page |

Check-in delegates to the existing OPD visit service, which assigns the canonical visit number and stores `appointment_id`. No parallel appointment-token endpoint was added.
