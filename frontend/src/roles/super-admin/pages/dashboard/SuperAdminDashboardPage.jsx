import './SuperAdminDashboardPage.css';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Chip from '@mui/material/Chip';
import Grid from '@mui/material/Grid';
import Button from '@mui/material/Button';
import TableRow from '@mui/material/TableRow';
import { useNavigate } from 'react-router-dom';
import TableBody from '@mui/material/TableBody';
import TableCell from '@mui/material/TableCell';
import TableHead from '@mui/material/TableHead';
import Typography from '@mui/material/Typography';
import { useMemo, useState, useEffect } from 'react';
import TableContainer from '@mui/material/TableContainer';

import { apiFetch } from '../../../../services/apiClient';
import { DashboardContent } from '../../../../layouts/dashboard';
import { usePageSearch } from '../../../../components/search/PageSearchContext';
import { MinimalsTable } from '../../../../components/common/table/MinimalsTable';

function SuperAdminDashboardPage() {
  const navigate = useNavigate();
  const { query: hospitalSearch } = usePageSearch();
  const [updatedAt, setUpdatedAt] = useState(new Date());
  const [hospitals, setHospitals] = useState([]);
  const [serverSubscriptions, setServerSubscriptions] = useState([]);
  const [branchRequests, setBranchRequests] = useState([]);
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  useEffect(() => {
    let activeRequest = true;
    setLoading(true);
    setLoadError('');
    Promise.all([
      apiFetch('/api/v1/organizations?size=100'),
      apiFetch('/api/v1/subscriptions?size=100'),
      apiFetch('/api/v1/super-admin/onboarding'),
      apiFetch('/api/v1/notifications?size=10'),
    ]).then(async ([organizationsResponse, subscriptionsResponse, requestsResponse, notificationsResponse]) => {
      const organizationsBody = await organizationsResponse.json().catch(() => ({}));
      const subscriptionsBody = await subscriptionsResponse.json().catch(() => ({}));
      const requestsBody = await requestsResponse.json().catch(() => ({}));
      const notificationsBody = await notificationsResponse.json().catch(() => ({}));
      if (!activeRequest) return;
      const responses = [
        [organizationsResponse, organizationsBody],
        [subscriptionsResponse, subscriptionsBody],
        [requestsResponse, requestsBody],
        [notificationsResponse, notificationsBody],
      ];
      if (responses.some(([response, body]) => !response.ok || body.success === false)) {
        throw new Error('Unable to load the platform overview.');
      }
      setHospitals(organizationsBody.data?.content || []);
      setServerSubscriptions(subscriptionsBody.data?.content || []);
      setBranchRequests(requestsBody.data || []);
      setNotifications(notificationsBody.data?.content || []);
    }).catch((error) => {
      if (activeRequest) setLoadError(error.message || 'Unable to load the platform overview.');
    }).finally(() => {
      if (activeRequest) setLoading(false);
    });
    return () => { activeRequest = false; };
  }, [updatedAt]);
  const pending = branchRequests.filter((item) =>
    ['NEW', 'PENDING_REVIEW', 'UNDER_REVIEW', 'VISIT_REQUIRED', 'INSPECTION_REVIEW_READY'].includes(item.status)
  );
  const active = serverSubscriptions.filter((item) => item.status === 'ACTIVE').length;
  const awaiting = serverSubscriptions.filter(
    (item) => item.status === 'ACTIVE_PENDING_START'
  ).length;
  const recentHospitals = useMemo(
    () =>
    hospitals
        .filter((item) => item.name.toLowerCase().includes(hospitalSearch.trim().toLowerCase()))
        .slice(0, 5),
    [hospitals, hospitalSearch]
  );
  const funnel = [
    ['Requests received', branchRequests.length],
    ['Review in progress', pending.length],
    ['Visits scheduled', branchRequests.filter((item) => item.visitStatus === 'SCHEDULED').length],
    ['Authorized branches', branchRequests.filter((item) => ['AUTHORIZED', 'ACTIVE'].includes(item.status)).length],
  ];
  const recentActivity = notifications.slice(0, 3);
  const kpis = [
    ['Hospitals', hospitals.length, 'Registered organizations'],
    ['Branches', branchRequests.length, 'Created and requested branches'],
    ['Active Subscriptions', active, 'Admin first login completed'],
    ['Awaiting Activation', awaiting, 'First admin login pending'],
    ['Pending Actions', pending.length, 'Awaiting admin decision'],
    ['Platform Health', 'Unavailable', 'Monitoring contract pending'],
  ];
  const actions = [
    [
      'New Branch Requests',
      pending.length,
      'Capacity review or approval required',
      '/super-admin/branch-requests',
    ],
    [
      'Site Visits',
      branchRequests.filter((item) => item.visitStatus === 'SCHEDULED').length,
      'Visit scheduling or inspection pending',
      '/super-admin/site-visits',
    ],
    [
      'Plan Recommendations',
      branchRequests.filter((item) => item.recommendationStatus === 'SENT').length,
      'Owner response or review pending',
      '/super-admin/plan-recommendations',
    ],
    [
      'Activation Exceptions',
      awaiting,
      'Payment verified but first admin login pending',
      '/super-admin/plans',
    ],
  ];
  return (
    <DashboardContent>
      <Box className="sa-dashboard-header">
        <Box>
          <Typography variant="h4">Platform Overview</Typography>
          <Typography color="text.secondary">
            SUPER_ADMIN · Analytics workspace
          </Typography>
        </Box>
        <Box className="sa-header-actions">
          <Typography variant="caption" color="text.secondary">
            Updated {updatedAt.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
          </Typography>
          <Button variant="outlined" onClick={() => setUpdatedAt(new Date())}>
            Refresh
          </Button>
          <Button
            variant="contained"
            color="inherit"
            onClick={() => navigate('/super-admin/hospitals/create')}
          >
            New Hospital
          </Button>
        </Box>
      </Box>
      {loading && <Typography color="text.secondary">Loading platform overview...</Typography>}
      {!loading && loadError && (
        <Box sx={{ mb: 2 }}>
          <Typography color="error">{loadError}</Typography>
          <Button sx={{ mt: 1 }} onClick={() => setUpdatedAt(new Date())}>Retry</Button>
        </Box>
      )}
      {!loading && !loadError && <>
      <Grid container spacing={2}>
        {kpis.map(([title, value, caption]) => (
          <Grid key={title} size={{ xs: 12, sm: 6, lg: 4 }}>
            <Card className="sa-kpi">
              <Typography color="text.secondary">{title}</Typography>
              <Typography variant="h4">{value}</Typography>
              <Typography variant="caption">{caption}</Typography>
            </Card>
          </Grid>
        ))}
      </Grid>
      <Grid container spacing={3} sx={{ mt: 1 }}>
        <Grid size={{ xs: 12, lg: 7 }}>
          <Card className="sa-card sa-chart-card">
            <Box className="sa-table-header">
              <Box>
                <Typography variant="h6">Hospital Growth</Typography>
                <Typography variant="body2" color="text.secondary">
                  Month-wise registration trend
                </Typography>
              </Box>
              <Chip size="small" label="Data unavailable" />
            </Box>
            <Box className="sa-chart-unavailable">
              <Typography variant="subtitle2">Live analytics is unavailable</Typography>
              <Typography variant="body2" color="text.secondary">
                A verified growth analytics endpoint and MUI X Charts are not configured in this
                project.
              </Typography>
            </Box>
          </Card>
        </Grid>
        <Grid size={{ xs: 12, lg: 5 }}>
          <Card className="sa-card">
            <Box className="sa-table-header">
              <Box>
                <Typography variant="h6">Subscription Lifecycle</Typography>
                <Typography variant="body2" color="text.secondary">
                  Branch-scoped lifecycle counts
                </Typography>
              </Box>
              <Chip size="small" label="Live data" color="success" />
            </Box>
            {[
              [
                'Payment Pending',
                serverSubscriptions.filter((item) => item.status === 'PENDING_CONFIRMATION')
                  .length,
              ],
              ['Awaiting first login', awaiting],
              ['Active', active],
              [
                'Expired',
                serverSubscriptions.filter((item) => item.status === 'EXPIRED').length,
              ],
            ].map(([label, value]) => (
              <Box className="sa-lifecycle" key={label}>
                <Typography>{label}</Typography>
                <Chip
                  label={value}
                  size="small"
                  color={label === 'Active' ? 'success' : label === 'Expired' ? 'error' : 'warning'}
                />
              </Box>
            ))}
          </Card>
        </Grid>
        <Grid size={{ xs: 12, lg: 7 }}>
          <Card className="sa-card">
            <Typography variant="h6">Action Required</Typography>
            <Typography color="text.secondary">Pending workflow items</Typography>
            {actions.map(([title, count, text, path]) => (
              <Box key={title} className="sa-action">
                <Box>
                  <Typography variant="subtitle2">
                    {title} <Chip size="small" label={count} />
                  </Typography>
                  <Typography variant="body2" color="text.secondary">
                    {text}
                  </Typography>
                </Box>
                <Button size="small" onClick={() => navigate(path)}>
                  Review
                </Button>
              </Box>
            ))}
          </Card>
        </Grid>
        <Grid size={{ xs: 12, lg: 5 }}>
          <Card className="sa-card">
            <Typography variant="h6">Hospital Onboarding Funnel</Typography>
            <Typography variant="body2" color="text.secondary">
              Current branch workflow progress
            </Typography>
            {funnel.map(([label, value]) => (
              <Box className="sa-funnel-row" key={label}>
                <Typography variant="body2">{label}</Typography>
                <Chip size="small" label={value} />
              </Box>
            ))}
            <Button size="small" onClick={() => navigate('/super-admin/branch-requests')}>
              Open workflow
            </Button>
          </Card>
        </Grid>
      </Grid>
      <Grid container spacing={3} sx={{ mt: 0 }}>
        <Grid size={{ xs: 12, lg: 8 }}>
          <Card className="sa-card">
            <Box className="sa-table-header">
              <Typography variant="h6">Recent Hospitals</Typography>
              <Button size="small" onClick={() => navigate('/super-admin/hospitals')}>
                View all
              </Button>
            </Box>
            <TableContainer>
              <MinimalsTable>
                <TableHead>
                  <TableRow>
                    {['Hospital', 'City', 'Status', 'Action'].map((item) => (
                      <TableCell key={item}>{item}</TableCell>
                    ))}
                  </TableRow>
                </TableHead>
                <TableBody>
                  {recentHospitals.map((item) => (
                    <TableRow key={item.id}>
                      <TableCell>{item.name}</TableCell>
                      <TableCell>{item.company}</TableCell>
                      <TableCell>
                        <Chip size="small" label={item.status} />
                      </TableCell>
                      <TableCell>
                        <Button
                          size="small"
                          onClick={() => navigate(`/super-admin/hospitals/${item.id}`)}
                        >
                          View
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </MinimalsTable>
            </TableContainer>
          </Card>
        </Grid>
        <Grid size={{ xs: 12, lg: 4 }}>
          <Card className="sa-card">
            <Typography variant="h6">Platform Health</Typography>
            <Typography color="text.secondary">
              System monitoring is kept separate from business and subscription status.
            </Typography>
            <Chip size="small" label="Service state unavailable" />
            <Button sx={{ mt: 2 }} onClick={() => navigate('/super-admin/system-health')}>
              Open System Health
            </Button>
          </Card>
        </Grid>
        <Grid size={{ xs: 12 }}>
          <Card className="sa-card">
            <Typography variant="h6">Recent Activity</Typography>
            {recentActivity.length ? (
              recentActivity.map((item) => (
                <Box key={item.id} className="sa-activity-row">
                  <Box>
                    <Typography variant="subtitle2">{item.title}</Typography>
                    <Typography variant="body2" color="text.secondary">
                      {item.message}
                    </Typography>
                  </Box>
                  <Typography variant="caption" color="text.secondary">
                    {new Date(item.createdAt).toLocaleDateString()}
                  </Typography>
                </Box>
              ))
            ) : (
              <Typography color="text.secondary">No activity is available.</Typography>
            )}
          </Card>
        </Grid>
      </Grid>
      </>}
    </DashboardContent>
  );
}
export { SuperAdminDashboardPage };
