-- FLOW-01/FLOW-02 production hardening: align the HOSPITAL_OWNER audit permission with the
-- enforced authorization contract.
--
-- AuditQueryService.requirePermission and the frontend audit-logs route guard both enforce
-- AUDIT_VIEW (Backend-Specification §14 "Permission Architecture" lists AUDIT_VIEW). The
-- TenantRoleProvisioner previously granted the unused AUDIT_READ code, so a provisioned owner
-- held AUDIT_READ and was denied the audit endpoint. This migration backfills roles that were
-- provisioned before the provisioning fix; new roles are created correctly by the provisioner.
--
-- HOSPITAL_ADMIN intentionally receives no audit permission and is unaffected.

-- ---------------------------------------------------------------- (1) permission catalog ----
-- Idempotent with V30; guarantees the enforced code exists on databases seeded before V30.
INSERT INTO permissions (id, code, name, module, action, status, created_at)
SELECT gen_random_uuid(), v.code, v.name, v.module, v.action, v.status, NOW()
FROM (VALUES ('AUDIT_VIEW', 'View Audit Log', 'AUDIT', 'VIEW', 'ACTIVE'))
    AS v(code, name, module, action, status)
ON CONFLICT (code) DO NOTHING;

-- --------------------------------------------------- (2) grant AUDIT_VIEW to existing owners ----
INSERT INTO role_permissions (id, role_id, permission_id, created_at)
SELECT gen_random_uuid(), r.id, p.id, NOW()
FROM roles r
         JOIN permissions p ON p.code = 'AUDIT_VIEW' AND p.status = 'ACTIVE'
WHERE r.code = 'HOSPITAL_OWNER'
ON CONFLICT (role_id, permission_id) DO NOTHING;

-- -------------------------------------- (3) drop the superseded AUDIT_READ grant from owners ----
-- AUDIT_READ is a seeded-but-unenforced catalog code; no authorization check reads it as a
-- role permission (break-glass uses a separate AUDIT_READ scope enum, not this permission row).
DELETE FROM role_permissions rp
USING roles r, permissions p
WHERE rp.role_id = r.id
  AND rp.permission_id = p.id
  AND r.code = 'HOSPITAL_OWNER'
  AND p.code = 'AUDIT_READ';
