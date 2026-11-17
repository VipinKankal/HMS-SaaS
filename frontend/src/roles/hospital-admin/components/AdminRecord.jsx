import Avatar from '@mui/material/Avatar';
import Typography from '@mui/material/Typography';
import { Box, Button, Stack } from '@mui/material';
import { Link, useParams } from 'react-router-dom';

import { useAdmin } from './AdminContext';
import { staffName } from '../services/staffName';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { AdminPage, QueryState, DetailsSection } from './AdminPage';
import { read, assertScope, staffBase } from '../services/adminService';

export function AdminRecord({ module = 'profile' }) {
  const { id } = useParams();
  const { session, branch } = useAdmin();
  const isProfile = module === 'profile';
  const recordId = isProfile ? session?.user?.id : id;
  const query = useAdminQuery(
    ['record', module, recordId],
    async (ctx) => {
      const record = isProfile
        ? await read(ctx.api, `${staffBase}/${recordId}/profile`)
        : await read(ctx.api, `/api/v1/notifications/${recordId}`);
      assertScope([record], ctx.session, ctx.branch);
      return record;
    },
    undefined,
    Boolean(recordId)
  );

  return (
    <AdminPage
      title={isProfile ? 'My Profile & Security' : 'Notification Details'}
      action={isProfile && (
        <Stack direction="row" spacing={1}>
          <Button component={Link} to="/hospital-admin/profile/edit">Edit Profile</Button>
          <Button component={Link} to="/hospital-admin/profile/password">Change Password</Button>
        </Stack>
      )}
    >
      <QueryState query={query}>
        {query.data && (isProfile ? (
          <>
            <Box display="flex" alignItems="center" gap={2} sx={{ mb: 3 }}>
              <Avatar src={query.data.photo} sx={{ width: 72, height: 72 }}>
                {query.data.firstName?.[0]}
              </Avatar>
              <Box>
                <Typography variant="h5">{staffName(query.data)}</Typography>
                <Typography color="text.secondary">
                  {[query.data.employeeCode, query.data.email].filter(Boolean).join(' · ')}
                </Typography>
              </Box>
            </Box>
            <DetailsSection title="Personal Information" value={{
              firstName: query.data.firstName,
              middleName: query.data.middleName,
              lastName: query.data.lastName,
              email: query.data.email,
              mobile: query.data.phone,
              ...query.data.personalInformation,
            }} />
            <DetailsSection title="Account & Access" value={{
              accountStatus: query.data.accountStatus,
              lastLogin: query.data.lastLoginAt,
            }} />
          </>
        ) : <DetailsSection title="Notification" value={query.data} />)}
      </QueryState>
    </AdminPage>
  );
}
