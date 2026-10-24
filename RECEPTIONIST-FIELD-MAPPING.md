# Receptionist field mapping

Date: 2026-10-24. Mappings below are taken from the ZIP forms, production components, request/response DTOs and entities. A UI label is retained where possible; IDs are used only as values passed to authenticated API calls, never rendered in URLs.

| ZIP / UI field | Actual backend field | Resolution | Verified / notes |
|---|---|---|---|
| patient name | `PatientResponse.firstName`, `middleName`, `lastName` | Frontend display adapter concatenates available names | Implemented in directory |
| hospital patient ID / MRN | `PatientResponse.uhid` | Display as MRN; lookup by exact `hospitalPatientId` request parameter | Existing exact lookup now branch-scoped |
| patient phone | Primary `PatientContact` with contact type `MOBILE` | Receptionist-only directory DTO bulk-loads primary mobile contacts for the authorized branch-patient page | New additive endpoint; no schema changes; unit-tested |
| patient primary ID | `PatientResponse.id` / profile `patientId` | Kept in React Router `location.state` or in-memory selection; never placed in URL/query/localStorage | Profile direct route now offers exact UHID lookup when no state is present |
| date of birth | `Patient.dateOfBirth` (`LocalDate`) | ISO date string, rendered as date | Existing field compatible |
| estimated age | `Patient.estimatedAgeYears` | Numeric conversion after validation | Existing registration validation |
| gender | `Patient.genderId` / master gender lookup | Select actual master ID; do not submit display label | Existing registration uses live gender master |
| mobile number | `PatientContact.contactValue` with contact type `MOBILE` | Registration request adapter maps UI `mobileNumber` to backend request contract | Verify current request DTO serialization in service tests |
| email | `PatientContact.contactValue` with contact type `EMAIL` | UI `emailAddress` to request DTO | Same |
| address line / city / state / PIN | Patient address fields `addressLine`, `city`, `state`, `pinCode` | Same semantics; numeric PIN remains string | Existing registration form |
| identity type/reference | Patient identifier type/value | Optional identity flow; no Aadhaar requirement invented | Existing lookup/registration rules |
| appointment patient | `AppointmentRequest.patientId` | Authorized patient lookup/select returns ID value | Branch-constrained patient directory |
| appointment doctor | `AppointmentRequest.doctorId` | Select from active doctor API; no doctor name submitted | Existing appointment contract |
| appointment department | `AppointmentRequest.departmentId` | Select from active department API | Existing contract |
| appointment type | `AppointmentRequest.appointmentTypeId` | Select from active appointment type API | Existing contract |
| appointment date/time | `AppointmentRequest.scheduledStartAt` (`Instant`) | New available-slot API returns ISO `startAt`; selection passes the exact instant | Backend checks branch-local schedule and final booking validity |
| appointment duration | `AppointmentRequest.scheduledEndAt` (`Instant`) | Current booking defaults to 30 minutes when omitted; availability UI asks for matching 30-minute slots | Do not imply variable durations until business rules define it |
| appointment reason | `AppointmentRequest.reason` | Sent as provided | Existing contract |
| visit date | profile `VisitSummary.visitDate` (`LocalDateTime`) | Display using locale formatting | Field adapter corrected |
| visit number | profile `VisitSummary.visitNumber` | Added as backward-compatible response field sourced from `OpdVisit.visitNumber` | Additive JSON response field; no DB change |
| visit token | `VisitSummary.token` | No corresponding canonical visit token value identified in current mapping | Render as unavailable/blank; never generate a frontend token |
| admission date | `AdmissionSummary.admittedAt` | UI previously expected `admissionDate`; render actual DTO field | Frontend adapter corrected |
| admission ward/bed | `AdmissionSummary.wardName`, `bedNumber` | Display provided summary values | Backend profile builder must populate these fields for full parity; current builder leaves them unset |
| document title/name | `DocumentSummary.fileName` | Display filename | Existing API |
| document status | No status field on current `DocumentSummary` | Display upload timestamp instead; do not fabricate verification status | UI adapter corrected |
| task status/details | receptionist task DTO fields | Existing service/API contract | ZIP-specific priority/assignment mapping remains partial |
| transfer request | `admissionId`, `toBedId`, `reason` | Must come from authenticated branch-scoped selectors; do not copy prototype fixtures | UI/API connected; service validates admission and source/target beds against current org/branch; approver actions stay privileged |
| bed status | `BedResponse.status` | Read-only status only | Generic bed endpoint is unscoped; not called from Receptionist UI |
| invoice amount due | bill response's server-calculated amount fields | Render backend values; no frontend amount calculation | Collection UI still awaiting exact role permission tests |
| payment method | payment method master ID | Select active server master | Existing API |
| payment amount/reference | payment request amount/reference | Submit numeric amount and existing idempotency header | Payment service remains amount/authorization authority |
| refund amount/reason | refund request DTO | No refund decision/approval client-side | Role permission mismatch requires exact tests |
| shift handover notes | handover create DTO fields | Existing API adapter | Recipient/acknowledgement screens partial |

## Naming and compatibility rules

- No database migration is required for these presentation differences.
- Existing request DTO contracts remain unchanged in this phase.
- One additive profile response field (`visitNumber`) is backward-compatible for existing JSON clients.
- Receptionist-specific branch scoping is applied conditionally in patient list/detail/lookup paths; other roles keep their established query behavior.
- Clinical, admission-finalization, bed-assignment, payment approval, refund approval and billing clearance are not exposed by frontend adapters without their existing server permission.
