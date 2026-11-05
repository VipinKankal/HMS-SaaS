import { Link, useParams, useSearchParams } from 'react-router-dom';

import Avatar from '@mui/material/Avatar';
import Typography from '@mui/material/Typography';
import { Box, Alert, Stack, Button } from '@mui/material';

import { can, useAdmin } from './AdminContext';
import { staffName } from '../services/staffName';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { StaffStatusTimeline } from './StaffStatusTimeline';
import { demoSnapshot } from '../services/adminEnhancements';
import { accessRisk, staffReadiness } from '../services/readiness';
import { AdminPage, QueryState, DetailsSection } from './AdminPage';
import { read, loadList, staffBase, assertScope } from '../services/adminService';

const week = () => {
  const date = new Date();
  date.setDate(date.getDate() - ((date.getDay() + 6) % 7));
  return date.toLocaleDateString('en-CA');
};
export function AdminRecord({ module = 'directory' }) {
  const { id } = useParams();
  const [params] = useSearchParams();
  const { session } = useAdmin();
  const isStaff = ['directory', 'onboarding', 'profile'].includes(module);
  const titles = {
    directory: 'Staff Profile',
    onboarding: 'Onboarding Details',
    invitations: 'Invitation Details',
    access: 'Access Details',
    shifts: 'Shift Details',
    documents: 'Document Details',
    checklist: 'Onboarding Checklist',
    audit: 'Audit Event Details',
    notifications: 'Notification Details',
    profile: 'My Profile & Security',
  };
  const snapshot = useAdminQuery(
    ['profile-readiness'],
    (ctx) => demoSnapshot(ctx),
    'USER_VIEW',
    module !== 'profile'
  );
  const staffId = module === 'profile' ? session?.user?.id : id;
  const query = useAdminQuery(
    ['record', module, staffId, id, params.toString()],
    async (ctx) => {
      let record;
      if (isStaff) record = await read(ctx.api, `${staffBase}/${staffId}/profile`);
      else if (module === 'invitations')
        record = await read(ctx.api, `${staffBase}/invitations/${id}`);
      else if (module === 'access' || module === 'checklist')
        record = await read(ctx.api, `${staffBase}/${id}/${module}`);
      else if (module === 'notifications')
        record = await read(ctx.api, `/api/v1/notifications/${id}`);
      else
        record = (
          await loadList(ctx.api, ctx.session, ctx.branch, module, {
            weekStart: params.get('weekStart') || week(),
          })
        ).find((row) => (row.id ?? row.metadataId) === id);
      if (!record) throw new Error('The record is unavailable or outside your authorized scope.');
      assertScope([record], ctx.session, ctx.branch);
      return record;
    },
    module === 'audit' ? 'STAFF_AUDIT_VIEW' : module === 'notifications' ? undefined : 'USER_VIEW',
    Boolean(staffId || id)
  );
  const professional = useAdminQuery(
    ['professional', staffId],
    (ctx) => read(ctx.api, `${staffBase}/${staffId}/professional-details`),
    'USER_VIEW',
    Boolean(isStaff && staffId && can(session, 'USER_VIEW'))
  );
  const documents = useAdminQuery(
    ['staff-documents', staffId],
    (ctx) => read(ctx.api, `${staffBase}/documents`, { staffId }),
    'USER_VIEW',
    Boolean(isStaff && staffId && can(session, 'USER_VIEW'))
  );
  const checklist = useAdminQuery(
    ['staff-checklist', staffId],
    (ctx) => read(ctx.api, `${staffBase}/${staffId}/checklist`),
    'USER_VIEW',
    Boolean(isStaff && staffId && can(session, 'USER_VIEW'))
  );
  const schedule = useAdminQuery(
    ['staff-schedule', staffId],
    async (ctx) => ({
      shifts: (
        await loadList(ctx.api, ctx.session, ctx.branch, 'shifts', { weekStart: week() })
      ).filter((row) => row.userId === staffId),
    }),
    'USER_VIEW',
    Boolean(isStaff && staffId && can(session, 'USER_VIEW'))
  );
  const audit = useAdminQuery(
    ['staff-audit', staffId],
    async (ctx) => ({
      events: (await loadList(ctx.api, ctx.session, ctx.branch, 'audit')).filter(
        (row) => row.entityId === staffId
      ),
    }),
    'STAFF_AUDIT_VIEW',
    Boolean(isStaff && staffId && can(session, 'STAFF_AUDIT_VIEW'))
  );
  return (
    <AdminPage
      title={titles[module]}
      permission={module === 'audit' ? 'STAFF_AUDIT_VIEW' : undefined}
      action={
        <Stack direction="row" spacing={1}>
          <Button component={Link} to="/hospital-admin/staff">
            Staff Directory
          </Button>
          {isStaff && can(session, 'USER_UPDATE') && (
            <Button
              component={Link}
              to={
                module === 'profile'
                  ? '/hospital-admin/profile/edit'
                  : `/hospital-admin/staff/${staffId}/edit`
              }
            >
              Edit Profile
            </Button>
          )}
        </Stack>
      }
    >
      <QueryState query={query}>
        {snapshot.data && snapshot.data.staff.find((row) => row.id === staffId) && (
          <>
            <DetailsSection
              title="Readiness & Next Required Action"
              value={staffReadiness(
                snapshot.data,
                snapshot.data.staff.find((row) => row.id === staffId)
              )}
            />
            <DetailsSection
              title="Invitation History"
              value={{
                invitations: snapshot.data.invitations.filter((row) => row.userId === staffId),
              }}
            />
            <DetailsSection
              title="Employment & Department History"
              value={{
                current: snapshot.data.staff.find((row) => row.id === staffId)?.departmentNames,
                history:
                  snapshot.data.staff.find((row) => row.id === staffId)?.departmentHistory || [],
              }}
            />
            <DetailsSection
              title="Demo Access Risk"
              value={{
                indicators: accessRisk(
                  snapshot.data,
                  snapshot.data.staff.find((row) => row.id === staffId)
                ),
              }}
            />
          </>
        )}
        {isStaff && (
          <Box display="flex" alignItems="center" gap={2} sx={{ mb: 3 }}>
            <Avatar src={query.data?.photo} sx={{ width: 72, height: 72 }}>
              {query.data?.firstName?.[0]}
            </Avatar>
            <Box>
              <Typography variant="h5">
                {staffName(query.data)}
              </Typography>
              <Typography color="text.secondary">
                {query.data?.employeeCode} - {query.data?.email}
              </Typography>
            </Box>
          </Box>
        )}
        {isStaff && <><Typography variant="h6" sx={{ mt: 2 }}>Staff Status Timeline</Typography><StaffStatusTimeline status={query.data?.onboardingStatus || query.data?.status || 'DRAFT'} /></>}
        {isStaff ? (
          <>
            <DetailsSection
              title={staffName(query.data)}
              value={{
                staffCode: query.data?.employeeCode,
                branch: 'Central Branch, Pune',
                department: query.data?.departmentNames,
                role: query.data?.roles?.map((row) => row.name).join(', '),
                accountStatus: query.data?.accountStatus,
              }}
            />
            <DetailsSection
              title="Personal Information"
              value={{
                firstName: query.data?.firstName,
                middleName: query.data?.middleName,
                lastName: query.data?.lastName,
                email: query.data?.email,
                mobile: query.data?.phone,
                ...query.data?.personalInformation,
              }}
            />
            <DetailsSection
              title="Account & Access"
              value={{
                accountStatus: query.data?.accountStatus,
                employmentStatus: query.data?.employmentStatus,
                lastLogin: query.data?.lastLoginAt,
              }}
            />
          </>
        ) : (
          <DetailsSection title="Record Overview" value={query.data} />
        )}
        {isStaff && (
          <>
            <Box className="admin-toolbar">
              {module !== 'profile' && can(session, 'USER_UPDATE') && (
                <>
                  <Button component={Link} to={`/hospital-admin/access/${staffId}/manage`}>
                    Manage Access
                  </Button>
                  <Button component={Link} to={'/hospital-admin/staff/' + staffId + '/department'}>
                    Change Department
                  </Button>
                  <Button component={Link} to={`/hospital-admin/staff/${staffId}/role`}>
                    Change Role
                  </Button>
                  <Button component={Link} to={`/hospital-admin/shifts/assign?staffId=${staffId}`}>
                    Assign Shift
                  </Button>
                </>
              )}
              {module === 'profile' && (
                <Button component={Link} to="/hospital-admin/profile/password">
                  Change Password
                </Button>
              )}
            </Box>
            {[
              [professional, 'Professional Information'],
              [schedule, 'Duty & Shifts'],
              [documents, 'Documents'],
              [checklist, 'Onboarding Requirements'],
            ].map(([section, title]) => (
              <Box key={title}>
                <QueryState query={section}>
                  <DetailsSection
                    title={title}
                    value={Array.isArray(section.data) ? { records: section.data } : section.data}
                  />
                </QueryState>
              </Box>
            ))}
            {can(session, 'STAFF_AUDIT_VIEW') && (
              <QueryState query={audit}>
                <DetailsSection
                  title={
                    module === 'profile'
                      ? 'Demo Login & Security Activity'
                      : 'Authorized Staff Activity'
                  }
                  value={audit.data}
                />
              </QueryState>
            )}
          </>
        )}
        {module === 'checklist' && can(session, 'USER_UPDATE') && (
          <Button component={Link} to={`/hospital-admin/checklists/${id}/edit`}>
            Update Orientation
          </Button>
        )}
        {module === 'documents' && (
          <Alert severity="info">
            Use the Staff Documents list to request secure document access or verification.
          </Alert>
        )}
      </QueryState>
    </AdminPage>
  );
}
