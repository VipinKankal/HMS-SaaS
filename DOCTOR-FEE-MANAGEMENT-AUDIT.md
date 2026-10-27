# Doctor consultation fee implementation audit

Date: 2026-10-25

The repository was inspected before implementation. It already contains organization-scoped owner pricing (`OwnerPricingService`, `service_price_versions`, migration V42), legacy operational `doctor_fees`, receptionist appointment fee lookup, staff doctor-profile creation, appointment slot locking, patient charge and invoice snapshots, append-only auditing, and a durable notification queue with delivery retry and recipient read/clear state. The latest migration present at the start was V70, including existing uncommitted IPD package work. Numerous unrelated working-tree changes were present and were preserved.

The owner screen previously edited a single fee by branch and optional appointment type. It had no paired initial setup, central doctor fee fallback, persisted confirmation previews, stale-preview publication protection, fee import validation, or fee notification routing. Scheduled legacy prices depended on owner reads updating a projection. Doctor fee CRUD also allowed `DOCTOR_UPDATE` to mutate fee rows. Appointment booking did not require a validated consultation fee or save a price snapshot.

Implementation extends the existing pricing history with paired fee fields and an immutable `PUBLISHED` representation. Active, scheduled and superseded states are derived from effective dates; notifications never determine pricing correctness. Preview operation tables support confirmation, atomic publication and retries. Existing single-fee history is retained without manufacturing a follow-up amount. New paid bookings require a complete paired fee configuration, and the owner can configure the preserved doctor directory through the new module.

The approved follow-up policy was supplied during this implementation: Day 0 through Day 7 in the hospital timezone; same patient, doctor, hospital and branch; actual completed original consultations only; follow-ups never restart the window. `consultations.completed_at` is authoritative. The repository stores clinical doctor references as user IDs and appointment doctor references as profile IDs; the eligibility resolver explicitly handles that mapping.

The existing `NotificationService.enqueue` and dispatch worker are reused. Durable recipient/event claims prevent duplicate publication and activation alerts. A periodic reconciler discovers pending doctor setup independently of the account-creation transaction, so a notification failure cannot block staff creation. Doctor notifications are personal; receptionist updates are consolidated per branch, operation and effective date. Central changes exclude branches with an applicable override.

Verification discovered unrelated IPD schema drift: Hibernate validation reports missing `ipd_packages.row_version` against a freshly migrated database. The focused pricing integration suite therefore uses Flyway-owned schema with Hibernate DDL disabled, while separately recording that full application schema validation did not pass. Production configuration and existing migrations were not changed to conceal that issue.

## Stabilization audit - 2026-10-26

The `IpdPackage` entity is correct: it maps its optimistic-lock version to non-null `ipd_packages.row_version`. V70 created that table without the column, so the migration was incomplete. Forward migration V74 adds the non-destructive `BIGINT NOT NULL DEFAULT 0` column; historical migrations and IPD behavior were left intact. A live validation remains pending because Testcontainers cannot access Docker and the existing local PostgreSQL verification cluster was unavailable; no database was reset.
