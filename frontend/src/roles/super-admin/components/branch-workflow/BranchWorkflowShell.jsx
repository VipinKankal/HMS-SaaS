import './BranchWorkflow.css';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Chip from '@mui/material/Chip';
import Grid from '@mui/material/Grid';
import Button from '@mui/material/Button';
<<<<<<< HEAD
=======
import MenuItem from '@mui/material/MenuItem';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
import TableRow from '@mui/material/TableRow';
import { useNavigate } from 'react-router-dom';
import TextField from '@mui/material/TextField';
import TableBody from '@mui/material/TableBody';
import TableCell from '@mui/material/TableCell';
import TableHead from '@mui/material/TableHead';
import Typography from '@mui/material/Typography';
import { useMemo, useState, useEffect } from 'react';
import TableContainer from '@mui/material/TableContainer';

import { Iconify } from '../../../../components/iconify';
import { apiFetch } from '../../../../services/apiClient';
import { DashboardContent } from '../../../../layouts/dashboard';
<<<<<<< HEAD
import PopupFilterMenu from '../../../../components/common/PopupFilterMenu';
=======
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
import { usePageSearch } from '../../../../components/search/PageSearchContext';
import { MinimalsTable } from '../../../../components/common/table/MinimalsTable';

const chipColor = (value) => {
  if (
    String(value).includes('ACTIVE') ||
    String(value).includes('ACCEPTED') ||
    String(value).includes('VERIFIED') ||
    String(value).includes('ELIGIBLE')
  )
    return 'success';
  if (
    String(value).includes('PENDING') ||
    String(value).includes('SCHEDULED') ||
    String(value).includes('REQUIRED')
  )
    return 'warning';
  if (
    String(value).includes('REJECTED') ||
    String(value).includes('DECLINED') ||
    String(value).includes('BLOCKED') ||
    String(value).includes('EXPIRED')
  )
    return 'error';
  return 'default';
};

function Status({ value }) {
  return <Chip size="small" label={String(value).replaceAll('_', ' ')} color={chipColor(value)} />;
}

const siteVisitStatusConfig = {
  PENDING: { label: 'Pending', color: 'warning' },
  SCHEDULED: { label: 'Scheduled', color: 'info' },
  COMPLETED: { label: 'Inspection Completed', color: 'info' },
  REPORT_PENDING_REVIEW: { label: 'Report Pending Review', color: 'warning' },
  INSPECTION_APPROVED: { label: 'Inspection Approved', color: 'success' },
  NOT_REQUIRED: { label: 'Not Required', color: 'default' },
  BLOCKED: { label: 'Blocked', color: 'error' },
};

function SiteVisitStatus({ value }) {
  const status = siteVisitStatusConfig[value] || { label: String(value).replaceAll('_', ' '), color: 'default' };
  return <Chip size="small" label={status.label} color={status.color} />;
}

function KpiCard({ title, value, icon }) {
  return (
    <Card className="branch-kpi-card">
      <Iconify icon={icon} width={28} />
      <Box>
        <Typography variant="body2" color="text.secondary">
          {title}
        </Typography>
        <Typography variant="h4">{value}</Typography>
      </Box>
    </Card>
  );
}

function BranchWorkflowShell({ active, title, description }) {
  const [realRequests, setRealRequests] = useState([]);
  const [requestError, setRequestError] = useState('');
  const { query } = usePageSearch();
  const [filter, setFilter] = useState('ALL');
  const navigate = useNavigate();
  useEffect(() => {
    let mounted = true;
    apiFetch('/api/v1/owner/onboarding/management').then(async (response) => {
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Unable to load branch requests.');
      if (!mounted || !Array.isArray(body.data)) return;
      setRealRequests(body.data.map((item) => ({ ...item, hospital: item.hospitalName || item.organizationId, branch: item.branchName, city: item.city || '', state: item.state || '', source: item.requestSource, submittedAt: item.createdAt, siteVisitStatus: item.visitStatus, siteVisitRequired: item.visitRequired })));
    }).catch((error) => mounted && setRequestError(error.message));
    return () => { mounted = false; };
  }, []);

  const requests = useMemo(
    () =>
      realRequests.filter((item) => {
        const searchable = `${item.id} ${item.hospital} ${item.branch} ${item.city}`.toLowerCase();
        return (
          searchable.includes(query.toLowerCase()) && (filter === 'ALL' || item.status === filter)
        );
      }),
    [realRequests, query, filter]
  );
  const visits = realRequests.filter((item) => item.scheduledVisitDate).map((item) => ({
    id: item.id, requestId: item.id, hospital: item.hospitalName || item.organizationId,
    branch: item.branchName, inspector: item.assignedVerificationPerson || 'Unassigned',
    scheduledAt: `${item.scheduledVisitDate}T00:00:00`, status: item.visitStatus || 'SCHEDULED',
    result: item.visitStatus === 'COMPLETED' ? 'COMPLETED' : 'PENDING',
  }));
  const recommendations = realRequests.filter((item) => item.recommendedPlanId || item.recommendedPlanSnapshot).map((item) => ({
    id: item.id, requestId: item.id, hospital: item.hospitalName || item.organizationId,
    branch: item.branchName, plan: item.recommendedPlanSnapshot?.name || item.recommendedPlanName || item.recommendedPlanId,
    duration: item.recommendedPlanSnapshot?.billingDuration || item.recommendedPlanBillingCycle || 'Not specified',
    status: item.planRecommendationStatus || 'PENDING',
  }));
  const approved = realRequests.filter((item) => ['APPROVED', 'ACTIVATED', 'INVITED'].includes(item.status)).map((item) => ({
    id: item.id, hospital: item.hospitalName || item.organizationId, branch: item.branchName,
    plan: item.planName || item.planId, inspection: item.visitStatus || 'NOT_REQUIRED',
    ownerAcceptance: item.planRecommendationStatus || 'NOT_APPLICABLE', authorization: item.status,
    payment: item.paymentRequired ? (item.paymentVerifiedAt ? 'VERIFIED' : 'PENDING') : 'NOT_REQUIRED',
    invitation: item.invitedAt ? 'SENT' : item.invitationEligible ? 'READY' : 'LOCKED', subscription: item.subscriptionId ? 'ASSIGNED' : 'NOT_ASSIGNED',
  }));

  const panel =
    active === 'requests' ? (
      <RequestTable
        rows={requests}
        onOpen={(id) => navigate(`/super-admin/branch-requests/${id}`)}
      />
    ) : active === 'visits' ? (
      <VisitTable
        rows={visits}
        onInspect={(visit) => navigate(`/super-admin/branch-requests/${visit.requestId}`)}
      />
    ) : active === 'recommendations' ? (
      <RecommendationTable rows={recommendations} />
    ) : (
      <ApprovedTable rows={approved} />
    );

  const totals =
    active === 'requests'
      ? [
          ['Total Requests', requests.length, 'solar:clipboard-list-bold'],
          [
            'Pending Review',
            requests.filter((item) => ['PENDING_APPROVAL', 'PENDING_REVIEW', 'UNDER_REVIEW', 'INSPECTION_REVIEW_READY'].includes(item.status))
              .length,
            'solar:clock-circle-bold',
          ],
          [
            'Site Visit Required',
            requests.filter((item) => item.siteVisitRequired).length,
            'solar:buildings-2-bold',
          ],
          [
            'Awaiting Owner Response',
            requests.filter((item) => item.status === 'AWAITING_OWNER_CONFIRMATION').length,
            'solar:chat-round-dots-bold',
          ],
        ]
      : active === 'visits'
        ? [
            [
              'Scheduled Visits',
              visits.filter((item) => item.status === 'SCHEDULED').length,
              'solar:calendar-bold',
            ],
            [
              'Completed Visits',
              visits.filter((item) => item.status === 'COMPLETED').length,
              'solar:check-circle-bold',
            ],
            [
              'Reports Pending Review',
              visits.filter((item) => item.status === 'COMPLETED').length,
              'solar:document-text-bold',
            ],
            ['Cancelled / Rescheduled', 0, 'solar:restart-bold'],
          ]
        : active === 'recommendations'
          ? [
              [
                'Recommendations Pending',
                recommendations.filter((item) => item.status === 'PENDING').length,
                'solar:clock-circle-bold',
              ],
              [
                'Sent to Owners',
                recommendations.filter((item) => item.status === 'SENT').length,
                'solar:letter-bold',
              ],
              [
                'Accepted',
                recommendations.filter((item) => item.status === 'ACCEPTED').length,
                'solar:check-circle-bold',
              ],
              [
                'Declined',
                recommendations.filter((item) => item.status === 'DECLINED').length,
                'solar:close-circle-bold',
              ],
            ]
          : [
              [
                'Authorized',
                approved.length,
                'solar:shield-check-bold',
              ],
              [
                'Payment Pending',
                approved.filter((item) => item.payment === 'PENDING').length,
                'solar:card-bold',
              ],
              [
                'Invitation Ready',
                approved.filter((item) => item.invitation === 'READY').length,
                'solar:letter-bold',
              ],
              [
                'Subscriptions Assigned',
                approved.filter((item) => item.subscription === 'ASSIGNED').length,
                'solar:bolt-bold',
              ],
            ];

  return (
    <DashboardContent>
      <Box className="branch-workflow-heading">
        <Box>
          <Typography variant="h4">{title}</Typography>
          <Typography variant="body2" color="text.secondary">
            {description}
          </Typography>
        </Box>
      </Box>
      {requestError && <Typography color="error" sx={{ mb: 2 }}>{requestError}</Typography>}
      {active === 'requests' && (
        <PopupFilterMenu
          ariaLabel="Request status"
          buttonSx={{ mb: 2, minWidth: 220, justifyContent: 'space-between' }}
          label="Request status"
          onChange={setFilter}
          options={[
            { value: 'ALL', label: 'All requests' },
            { value: 'PENDING_APPROVAL', label: 'Pending approval' },
            { value: 'APPROVED', label: 'Approved requests' },
            { value: 'REJECTED', label: 'Rejected requests' },
          ]}
          value={filter}
        />
      )}
      <Grid container spacing={2} sx={{ mb: 3 }}>
        {totals.map(([name, value, icon]) => (
          <Grid size={{ xs: 12, sm: 6, lg: 3 }} key={name}>
            <KpiCard title={name} value={value} icon={icon} />
          </Grid>
        ))}
      </Grid>
      <Card>
        <TableContainer>{panel}</TableContainer>
      </Card>
    </DashboardContent>
  );
}

function RequestTable({ rows, onOpen }) {
  return (
    <MinimalsTable showSearch={false} sx={{ minWidth: 1000 }}>
      <TableHead>
        <TableRow>
          {[
            'Request Details',
            'Hospital',
            'Proposed Branch',
            'City / State',
            'Submitted',
            'Site Visit Status',
            'Request Status',
            'Actions',
          ].map((item) => (
            <TableCell key={item}>{item}</TableCell>
          ))}
        </TableRow>
      </TableHead>
      <TableBody>
        {rows.map((item) => (
          <TableRow hover key={item.id}>
            <TableCell>
              <Typography variant="body2">{item.id}</Typography>
              <Typography variant="caption" color="text.secondary">
                {item.source?.replaceAll('_', ' ') || 'HOSPITAL OWNER'}
              </Typography>
            </TableCell>
            <TableCell>{item.hospital}</TableCell>
            <TableCell>{item.branch}</TableCell>
            <TableCell>
              {item.city}, {item.state}
            </TableCell>
            <TableCell>{item.submittedAt?.slice(0, 10) || '—'}</TableCell>
            <TableCell>
              <SiteVisitStatus value={item.siteVisitStatus} />
            </TableCell>
            <TableCell><Status value={item.status} /></TableCell>
            <TableCell>
              <Button size="small" onClick={() => onOpen(item.id)}>
                View
              </Button>
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </MinimalsTable>
  );
}
function VisitTable({ rows, onInspect }) {
  return (
    <MinimalsTable showSearch={false} sx={{ minWidth: 950 }}>
      <TableHead>
        <TableRow>
          {[
            'Visit ID',
            'Request ID',
            'Hospital',
            'Branch',
            'Inspector',
            'Scheduled Date',
            'Visit Status',
            'Inspection Result',
            'Actions',
          ].map((item) => (
            <TableCell key={item}>{item}</TableCell>
          ))}
        </TableRow>
      </TableHead>
      <TableBody>
        {rows.map((item) => (
          <TableRow hover key={item.id}>
            <TableCell>{item.id}</TableCell>
            <TableCell>{item.requestId}</TableCell>
            <TableCell>{item.hospital}</TableCell>
            <TableCell>{item.branch}</TableCell>
            <TableCell>{item.inspector}</TableCell>
            <TableCell>{item.scheduledAt.slice(0, 10)}</TableCell>
            <TableCell>
              <Status value={item.status} />
            </TableCell>
            <TableCell>
              <Status value={item.result} />
            </TableCell>
            <TableCell>
              <Button size="small" onClick={() => onInspect(item)}>
                {item.status === 'COMPLETED' ? 'View Inspection' : 'Inspect'}
              </Button>
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </MinimalsTable>
  );
}
function RecommendationTable({ rows }) {
  return (
    <MinimalsTable showSearch={false} sx={{ minWidth: 850 }}>
      <TableHead>
        <TableRow>
          {[
            'Recommendation ID',
            'Hospital',
            'Branch',
            'Plan',
            'Duration',
            'Status',
            'Owner Response',
          ].map((item) => (
            <TableCell key={item}>{item}</TableCell>
          ))}
        </TableRow>
      </TableHead>
      <TableBody>
        {rows.map((item) => (
          <TableRow hover key={item.id}>
            <TableCell>{item.id}</TableCell>
            <TableCell>{item.hospital}</TableCell>
            <TableCell>{item.branch}</TableCell>
            <TableCell>{item.plan}</TableCell>
            <TableCell>{item.duration}</TableCell>
            <TableCell>
              <Status value={item.status} />
            </TableCell>
            <TableCell>
              {item.status === 'ACCEPTED' ? 'Accepted by owner' : item.status === 'DECLINED' ? 'Declined by owner' : 'Awaiting owner decision'}
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </MinimalsTable>
  );
}
function ApprovedTable({ rows }) {
  return (
    <MinimalsTable showSearch={false} sx={{ minWidth: 1100 }}>
      <TableHead>
        <TableRow>
          {[
            'Hospital',
            'Branch',
            'Accepted Plan',
            'Inspection',
            'Owner Acceptance',
            'Authorization',
            'Payment Gate',
            'Admin Invitation',
            'Subscription',
            'Actions',
          ].map((item) => (
            <TableCell key={item}>{item}</TableCell>
          ))}
        </TableRow>
      </TableHead>
      <TableBody>
        {rows.map((item) => (
          <TableRow hover key={item.id}>
            <TableCell>{item.hospital}</TableCell>
            <TableCell>{item.branch}</TableCell>
            <TableCell>{item.plan}</TableCell>
            <TableCell>
              <Status value={item.inspection} />
            </TableCell>
            <TableCell>
              <Status value={item.ownerAcceptance} />
            </TableCell>
            <TableCell>
              <Status value={item.authorization} />
            </TableCell>
            <TableCell>
              <Status value={item.payment} />
            </TableCell>
            <TableCell>
              <Status value={item.invitation} />
            </TableCell>
            <TableCell>
              <Status value={item.subscription} />
            </TableCell>
            <TableCell>
              <Button href={`/super-admin/branch-requests/${item.id}`}>View request</Button>
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </MinimalsTable>
  );
}

export { Status, chipColor, BranchWorkflowShell };
