-- HMS V2 role inventory — READ ONLY
-- Run only against an explicitly isolated HMS database.
-- This script contains SELECTs only. It does not modify role, user, invitation,
-- staff, audit or migration data.

-- 1. Every persisted role, including legacy and platform roles.
SELECT
    r.code,
    r.scope_type,
    r.system_role,
    r.status,
    r.organization_id,
    COUNT(DISTINCT ur.user_id) AS assigned_user_count,
    COUNT(DISTINCT ur.branch_id) AS assigned_branch_count
FROM roles r
LEFT JOIN user_roles ur ON ur.role_id = r.id
GROUP BY r.code, r.scope_type, r.system_role, r.status, r.organization_id
ORDER BY r.code, r.organization_id;

-- 2. Active user assignments by role and branch.
SELECT
    r.code AS role_code,
    ur.organization_id,
    ur.branch_id,
    ur.status AS assignment_status,
    COUNT(*) AS assignment_count
FROM user_roles ur
JOIN roles r ON r.id = ur.role_id
GROUP BY r.code, ur.organization_id, ur.branch_id, ur.status
ORDER BY r.code, ur.organization_id, ur.branch_id, ur.status;

-- 3. Pending/in-flight invitation role codes.
SELECT
    'hospital_owner_invitations' AS source_table,
    role_code,
    status,
    organization_id,
    branch_id,
    COUNT(*) AS row_count
FROM hospital_owner_invitations
GROUP BY role_code, status, organization_id, branch_id
UNION ALL
SELECT
    'staff_invitations' AS source_table,
    role_code,
    status,
    organization_id,
    branch_id,
    COUNT(*) AS row_count
FROM staff_invitations
GROUP BY role_code, status, organization_id, branch_id
ORDER BY source_table, role_code, status;

-- 4. Staff professional-detail role codes.
SELECT
    role_code,
    COUNT(*) AS row_count,
    COUNT(DISTINCT organization_id) AS organization_count,
    COUNT(DISTINCT branch_id) AS branch_count
FROM staff_professional_details
GROUP BY role_code
ORDER BY role_code;

-- 5. Role-code drift: anything outside the approved V2 contract.
WITH approved(code) AS (
    VALUES
        ('SUPER_ADMIN'),
        ('HOSPITAL_OWNER'),
        ('HOSPITAL_ADMIN'),
        ('RECEPTIONIST'),
        ('DOCTOR'),
        ('LABORATORY_STAFF'),
        ('RADIOLOGY_STAFF')
)
SELECT 'roles' AS source_table, r.code AS role_code, COUNT(*) AS row_count
FROM roles r
WHERE NOT EXISTS (SELECT 1 FROM approved a WHERE a.code = r.code)
GROUP BY r.code
UNION ALL
SELECT 'user_roles', r.code, COUNT(*)
FROM user_roles ur
JOIN roles r ON r.id = ur.role_id
WHERE NOT EXISTS (SELECT 1 FROM approved a WHERE a.code = r.code)
GROUP BY r.code
UNION ALL
SELECT 'hospital_owner_invitations', i.role_code, COUNT(*)
FROM hospital_owner_invitations i
WHERE i.role_code IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM approved a WHERE a.code = i.role_code)
GROUP BY i.role_code
UNION ALL
SELECT 'staff_invitations', i.role_code, COUNT(*)
FROM staff_invitations i
WHERE i.role_code IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM approved a WHERE a.code = i.role_code)
GROUP BY i.role_code
UNION ALL
SELECT 'staff_professional_details', s.role_code, COUNT(*)
FROM staff_professional_details s
WHERE NOT EXISTS (SELECT 1 FROM approved a WHERE a.code = s.role_code)
GROUP BY s.role_code
ORDER BY source_table, role_code;

-- 6. Platform identity check: SUPER_ADMIN assignments with tenant organization scope.
SELECT
    r.code,
    r.organization_id AS role_organization_id,
    ur.organization_id AS assignment_organization_id,
    ur.branch_id,
    COUNT(*) AS row_count
FROM roles r
JOIN user_roles ur ON ur.role_id = r.id
WHERE r.code = 'SUPER_ADMIN'
  AND (r.organization_id IS NOT NULL OR ur.organization_id IS NOT NULL OR ur.branch_id IS NOT NULL)
GROUP BY r.code, r.organization_id, ur.organization_id, ur.branch_id
ORDER BY r.organization_id, ur.organization_id, ur.branch_id;

