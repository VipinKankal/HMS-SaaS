import { Link } from 'react-router-dom';

import {
  Box,
  Card,
  Chip,
  Alert,
  Button,
  TableRow,
  TableHead,
  TableBody,
  TableCell,
  Typography,
  LinearProgress,
} from '@mui/material';

import { readOnboardingSession } from 'src/roles/super-admin/services/onboardingDemoSession';
import { pendingTaskReviews } from 'src/roles/super-admin/services/pendingTaskRecoveryDemoService';

import { MinimalsTable } from 'src/components/common/table/MinimalsTable';

import { can, useAdmin } from './AdminContext';
import { read } from '../services/adminService';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { HmsRowActionsMenu } from './HmsRowActionsMenu';
import { PendingActionCenter } from './PendingActionCenter';
import { AdminPage, QueryState, StatusChip, SummaryCards } from './AdminPage';

function DashboardTable({ title, labels, children }) {
  return (
    <Card className="admin-section">
      <Typography variant="h6">{title}</Typography>
      <MinimalsTable>
        <TableHead>
          <TableRow>
            {labels.map((label) => (
              <TableCell key={label}>{label}</TableCell>
            ))}
          </TableRow>
        </TableHead>
        <TableBody>{children}</TableBody>
      </MinimalsTable>
    </Card>
  );
}
export function AdminDashboard() {
  const { session } = useAdmin();
  const query = useAdminQuery(
    ['dashboard'],
    (ctx) => read(ctx.api, '/api/v1/staff/dashboard'),
    'USER_VIEW'
  );
  const data = query.data;
  const onboarding = readOnboardingSession('HOSPITAL_ADMIN');
  let pending = [];
  try { pending = onboarding ? pendingTaskReviews(onboarding) : []; } catch { pending = []; }
  const unresolved = pending.filter((item) => !['INVALID', 'RESOLVED'].includes(item.status));
  return (
    <AdminPage
      title="Dashboard"
      description="People, onboarding and branch operations at a glance."
    >
      {!!unresolved.length && <Card sx={{ p: 2, mb: 2 }}><Typography variant="h6">Pending Tasks Review Required</Typography><Typography color="text.secondary">{unresolved.length} unresolved · {unresolved.filter((item) => item.overdue).length} overdue</Typography><Button component={Link} to="/hospital-admin/pending-tasks" sx={{ mt: 1 }}>Review Tasks</Button></Card>}
      <QueryState query={query}>
        <PendingActionCenter data={data} />
        {(data?.accessAlerts || data?.suspendedAccounts) > 0 && <Alert severity="error" sx={{ mb: 2 }}>Access &amp; Security Alerts: {data.accessAlerts || data.suspendedAccounts} account(s) require review. <Button component={Link} to="/hospital-admin/access">Open Access Control</Button></Alert>}
        <SummaryCards
          entries={[
            ['Total Staff', data?.totalStaff],
            ['Pending Invitations', data?.pendingInvitations],
            ['Pending Reviews', data?.pendingReviews ?? data?.pendingDocumentVerifications],
            ['Access Alerts', data?.accessAlerts ?? data?.recentAccessChanges],
            ['Onboarding Progress', data?.onboardingProgress?.length ? `${Math.round(data.onboardingProgress.reduce((sum, row) => sum + (row.completionPercent || 0), 0) / data.onboardingProgress.length)}%` : '0%'],
            ["Today's Shifts", data?.dutyOverview?.length ?? 0],
          ]}
        />
        <Box className="admin-toolbar">
          {[
            ['Add Staff', 'staff/add', 'USER_CREATE'],
            ['Review Staff', 'staff', 'USER_VIEW'],
            ['Invitations', 'invitations', 'USER_VIEW'],
            ['Assign Shift', 'shifts/assign', 'USER_VIEW'],
          ]
            .filter(([, , permission]) => can(session, permission))
            .map(([label, path]) => (
              <Button
                variant={label === 'Add Staff' ? 'contained' : 'outlined'}
                component={Link}
                key={path}
                to={`/hospital-admin/${path}`}
              >
                {label}
              </Button>
            ))}
        </Box>
        <Box className="admin-dashboard-panels">
          <Card className="admin-section">
            <Typography variant="h6">Staff Distribution</Typography>
            {data?.roleDistribution?.map((row) => (
              <Box
                key={row.roleCode}
                display="flex"
                alignItems="center"
                justifyContent="space-between"
              >
                <Typography>
                  {row.roleCode === 'LABORATORY_STAFF'
                    ? 'Laboratory Staff'
                    : row.roleCode.replaceAll('_', ' ')}
                </Typography>
                <Chip label={row.count} color="primary" size="small" />
              </Box>
            ))}
          </Card>
          <Card className="admin-section">
            <Typography variant="h6">Invitation Overview</Typography>
            {[
              ['Pending', data?.pendingInvitations],
              ['Accepted', data?.acceptedInvitations],
              ['Expired', data?.expiredInvitations],
              ['Cancelled', data?.cancelledInvitations],
            ].map(([label, count]) => (
              <Box key={label} display="flex" alignItems="center" justifyContent="space-between">
                <Typography>{label}</Typography>
                <Chip label={count ?? 0} size="small" />
              </Box>
            ))}
          </Card>
        </Box>
        <DashboardTable
          title="Pending Staff Reviews"
          labels={['Staff', 'Role', 'Progress', 'Status', 'Actions']}
        >
          {data?.onboardingProgress?.filter((row) => ['PENDING_REVIEW', 'PENDING'].includes(row.status)).map((row) => (
            <TableRow key={row.staffId}>
              <TableCell>{row.staffName}</TableCell>
              <TableCell>{row.role.replaceAll('_', ' ')}</TableCell>
              <TableCell>
                <Box sx={{ minWidth: 100 }}>
                  <LinearProgress variant="determinate" value={row.completionPercent} />
                  <Typography variant="caption">{row.completionPercent}% complete</Typography>
                </Box>
              </TableCell>
              <TableCell>
                <StatusChip value={row.status} />
              </TableCell>
              <TableCell>
                <HmsRowActionsMenu
                  actions={[
                    { label: 'View Checklist', to: `/hospital-admin/checklists/${row.staffId}` },
                  ]}
                />
              </TableCell>
            </TableRow>
          ))}
        </DashboardTable>
        <DashboardTable
          title="Upcoming Shift Overview"
          labels={['Staff', 'Shift', 'Duty Date', 'Status', 'Actions']}
        >
          {data?.dutyOverview?.map((row) => (
            <TableRow key={row.id}>
              <TableCell>{row.staffName}</TableCell>
              <TableCell>{row.shiftName}</TableCell>
              <TableCell>{row.shiftDate}</TableCell>
              <TableCell>
                <StatusChip value={row.status} />
              </TableCell>
              <TableCell>
                <HmsRowActionsMenu
                  actions={[
                    {
                      label: 'View Shift',
                      to: `/hospital-admin/shifts/${row.id}?weekStart=${row.shiftDate}`,
                    },
                  ]}
                />
              </TableCell>
            </TableRow>
          ))}
        </DashboardTable>
        <DashboardTable
          title="Recent Activity"
          labels={['Action', 'Actor', 'Time', 'Outcome', 'Actions']}
        >
          {data?.recentActivity?.map((row) => (
            <TableRow key={row.id}>
              <TableCell>{row.action.replaceAll('_', ' ')}</TableCell>
              <TableCell>{row.actor}</TableCell>
              <TableCell>{new Date(row.timestamp).toLocaleString('en-IN')}</TableCell>
              <TableCell>
                <StatusChip value={row.outcome} />
              </TableCell>
              <TableCell>
                <HmsRowActionsMenu
                  actions={[{ label: 'View Audit Event', to: `/hospital-admin/audit/${row.id}` }]}
                />
              </TableCell>
            </TableRow>
          ))}
        </DashboardTable>
      </QueryState>
    </AdminPage>
  );
}
