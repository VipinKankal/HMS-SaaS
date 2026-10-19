# Hospital Records Deletion Report

Date: 2026-10-19

## Approval status: PENDING — NO DELETE HAS BEEN PERFORMED

## Selected hospital organizations

All 7 organizations currently shown in the SUPER_ADMIN Hospitals Directory are selected. All are currently `INACTIVE`.

| Organization ID | Name | Slug |
| --- | --- | --- |
| `ffe5e746-7384-4d09-8ad5-2f98236accf9` | as | sadsad |
| `683146b9-53cc-4bd6-9e11-711626c05019` | Aniket Kankal | 10922 |
| `5a35f8ad-9cf9-45e7-a6c4-c901f54f317d` | sveea | sveea |
| `c34574a7-8711-4d71-9786-47bfbedf675e` | Aniket Kankal | aniket-kankal |
| `ae6c6355-ee34-460b-875e-20d9c32bf898` | asdfg | asdfg |
| `0d127b43-5491-4d24-91b6-d9259f94a209` | Hospital name vk | hospital-name-vk |
| `035c4c10-c962-4cd8-a95b-2da25e1418e3` | ererrrr | ererrrr |

## Pre-deletion inventory

Direct organization-owned records found:

| Table | Count |
| --- | ---: |
| `branches` | 7 |
| `subscriptions` | 6 |
| `hospital_owner_invitations` | 17 |
| `notifications` | 16 |
| `audit_logs` | 33 |
| All other direct `organization_id` tables, including patients, appointments, admissions, bills, documents, staff/users, roles, and clinical records | 0 |

## Referential-integrity and retention findings

PostgreSQL has direct foreign keys from hospital-owned resources such as branches, subscriptions, hospital-owner invitations, staff invitations, usage records, shift data, admission requests, and related operational records to `organizations`. Their delete actions are `RESTRICT` or `NO ACTION`.

The database correctly prevents a simple hard delete. No foreign-key constraint will be disabled and no `TRUNCATE CASCADE` will be used. The existing backend has no reviewed, full hospital-data purge service; its new organization delete endpoint correctly fails when dependencies remain.

Hospital audit logs and delivered notification history are the main operational-retention records currently present. Deleting them requires an explicit retention decision and reviewed dependency order; they will not be silently removed.

## Platform data explicitly excluded

The following were inspected and are excluded from any hospital purge:

- Companies: 1
- Platform-wide plans: 1
- Global roles (`organization_id IS NULL`): 1
- Users without an organization (includes platform/SUPER_ADMIN users): 2
- Flyway migration history: 41

No SUPER_ADMIN account, credential, role, permission, platform configuration, plan, company, or Flyway record has been changed.

## Backup and recovery

- Backup: `D:\HMS-SaaS\backups\hms_saas_pre_hospital_deletion_20261019_112816.dump`
- Format: PostgreSQL custom archive (`pg_dump -Fc`)
- Size: 274,584 bytes
- Verification: `pg_restore -l` succeeded; 568 archive entries are present.

Recovery procedure: stop the application, restore this custom archive to a separately created recovery database using `pg_restore`, validate the recovered data, and only then perform an approved cutover. The current database has not been reset or restored.

## Exact proposed deletion plan — NOT EXECUTED

1. Reconfirm legal/operational authority to erase each hospital's audit and notification history.
2. In one reviewed database transaction, delete hospital-owned dependent rows in child-to-parent order, including notification/audit rows only if expressly approved, invitations, subscriptions, branches, and then organizations.
3. Abort and roll back on any unknown foreign-key dependency or nonzero clinical/patient/billing record.
4. Verify zero rows remain for the seven approved organization IDs and that platform/SUPER_ADMIN counts are unchanged.
5. Verify backend health and SUPER_ADMIN login.

## Final approval required

To authorize destructive execution, reply exactly:

`APPROVE DELETE 7 HOSPITALS AND THEIR 79 DIRECT HOSPITAL-OWNED RECORDS`

This approval must include acceptance that the 33 audit logs and 16 notification records are part of the requested permanent removal. Without it, no DELETE operation will be issued.
