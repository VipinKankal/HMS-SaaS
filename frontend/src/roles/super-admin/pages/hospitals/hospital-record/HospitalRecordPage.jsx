import './HospitalRecordPage.css';

import { useMemo, useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Chip from '@mui/material/Chip';
import Grid from '@mui/material/Grid';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import Divider from '@mui/material/Divider';
import TableRow from '@mui/material/TableRow';
import Accordion from '@mui/material/Accordion';
import TableBody from '@mui/material/TableBody';
import TableCell from '@mui/material/TableCell';
import TableHead from '@mui/material/TableHead';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import DialogTitle from '@mui/material/DialogTitle';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';
import TableContainer from '@mui/material/TableContainer';
import AccordionSummary from '@mui/material/AccordionSummary';
import AccordionDetails from '@mui/material/AccordionDetails';

import { _hospitals } from 'src/_mock';
import { DashboardContent } from 'src/layouts/dashboard';
import { useBranchDemoState } from 'src/roles/super-admin/demo/branch-workflow/branchDemoStore';
import { updateEmergencyIncident } from 'src/roles/super-admin/services/emergencyAdminReplacementDemoService';
import { runForegroundPhase6Reminders, attachForegroundReminderListeners } from 'src/roles/super-admin/services/phase6ForegroundReminder';
import { sendOwnerInvitation, getOnboardedHospital, ownerInvitationEligibility, listenHospitalOnboardingEvent } from 'src/roles/super-admin/services/hospitalOnboardingDemoService';

import { Iconify } from 'src/components/iconify';
import { MinimalsTable } from 'src/components/common/table/MinimalsTable';

import { getHospitalRecord } from './hospital-demo-records';

const label = (value = 'PENDING') => (
  <Chip
    size="small"
    label={value.replaceAll('_', ' ')}
    color={value === 'ACTIVE' ? 'success' : 'warning'}
  />
);
function Pair({ name, value }) {
  return (
    <Box className="hospital-pair">
      <Typography variant="body2" color="text.secondary">
        {name}
      </Typography>
      <Typography variant="body2">{value}</Typography>
    </Box>
  );
}
function HospitalRecordPage() {
  const { hospitalId } = useParams();
  const navigate = useNavigate();
  const hospital = _hospitals.find((item) => item.id === hospitalId);
  const [onboarded, setOnboarded] = useState(() => getOnboardedHospital(hospitalId));
  const [inviteDialog, setInviteDialog] = useState(false);
  const [incidentAction, setIncidentAction] = useState(null);
  const [incidentReason, setIncidentReason] = useState('');
  const [incidentError, setIncidentError] = useState('');
  const [reminderStatus, setReminderStatus] = useState('');
  const [reminderError, setReminderError] = useState('');
  const branchWorkflow = useBranchDemoState();
  useEffect(() => listenHospitalOnboardingEvent(() => setOnboarded(getOnboardedHospital(hospitalId))), [hospitalId]);
  // Foreground demo reconciliation only: on page open, tab return or window focus.
  // No background delivery; production scheduling remains a backend responsibility.
  useEffect(() => {
    if (!onboarded?.organizationId) return undefined;
    const run = () => {
      try {
        const result = runForegroundPhase6Reminders({ authenticated: true, role: 'SUPER_ADMIN',
          adminId: 'SUPER_ADMIN', organizationId: onboarded.organizationId });
        if (result.created) setReminderStatus(`${result.created} due reminder(s) added to Notifications.`);
      } catch (error) { setReminderError(error.message); }
    };
    run();
    return attachForegroundReminderListeners(run);
  }, [onboarded?.organizationId]);

  const openIncidentAction = (incident, action, actionLabel) => {
    setIncidentReason('');
    setIncidentError('');
    setIncidentAction({ incident, action, label: actionLabel });
  };

  const record = useMemo(() => {
    if (onboarded) return {
      code: onboarded.hospitalCode || onboarded.id, state: onboarded.state, owner: onboarded.ownerName,
      email: onboarded.ownerEmail, contact: onboarded.contactNumber, registered: onboarded.createdAt?.slice(0, 10) || '—',
      status: onboarded.setupStatus,
      branches: (onboarded.registeredBranches || [{ id: `${onboarded.id}-setup`, name: onboarded.setupDraft?.mainBranch?.name || 'Hospital setup draft', code: onboarded.setupDraft?.mainBranch?.code || 'Not registered', city: onboarded.city, plan: onboarded.setupDraft?.selectedPlan || 'Not Assigned' }]).map((branch) => {
        const request = branchWorkflow.requests.find((item) => item.onboardingBranchId === (branch.draftId || branch.id));
        return { id: branch.branchId || branch.id, name: branch.name, code: branch.code, type: 'Registered', city: branch.city, beds: '—', status: branch.subscription?.status === 'ACTIVE' ? 'ACTIVE' : request?.status || onboarded.setupStatus, plan: branch.plan || 'Not Assigned', lifecycle: branch.subscription?.status === 'ACTIVE' ? 'ACTIVE' : request?.authorization?.status === 'AUTHORIZED' ? 'READY_FOR_OWNER_INVITATION' : 'PENDING_PREREQUISITES', admin: branch.admin?.name || 'Not assigned', replacement: branch.replacements?.at(-1)?.status, usage: request?.siteVisitStatus || '—' };
      }),
    };
    return hospital && getHospitalRecord(hospital);
  }, [branchWorkflow.requests, hospital, onboarded]);
  if (!hospital && !onboarded)
    return (
      <DashboardContent>
        <Typography variant="h5">Hospital not found</Typography>
        <Button onClick={() => navigate('/super-admin/hospitals')}>Back to All Hospitals</Button>
      </DashboardContent>
    );
  const onboardingRequests = onboarded
    ? branchWorkflow.requests.filter((item) => item.hospitalId === onboarded.id)
    : [];
  const invitation = onboarded?.ownerInvitation;
  const eligibility = onboarded ? ownerInvitationEligibility(onboarded.id) : { eligible: false, branches: [] };
  const milestones = [
    [
      'Main Branch Registration',
      !!onboarded?.registeredBranches?.length,
      onboarded?.registeredBranches?.length
        ? `${onboarded.registeredBranches.length} branch record(s) registered.`
        : 'No branch has been registered yet.',
    ],
    [
      'Subscription Assignment',
      record.branches[0].plan !== 'Not Assigned',
      record.branches[0].plan === 'Not Assigned'
        ? 'No branch subscription has been assigned.'
        : `${record.branches[0].plan} plan assigned; activation is tracked separately.`,
    ],
    [
      'Hospital Owner Invitation',
      invitation?.status === 'ACCEPTED',
      invitation ? `Invitation status: ${invitation.status}.` : 'Owner invitation has not been sent.',
    ],
    [
      'Preferred Hospital Admin Details',
      !!onboarded?.registeredBranches?.length && onboarded.registeredBranches.every((branch) => branch.adminInvitation?.email || branch.admin?.email),
      'Preferred Hospital Admin details are recorded per branch when available.',
    ],
    [
      'Activation Authorization',
      onboardingRequests.length > 0 && onboardingRequests.every((request) => request.authorization?.status === 'AUTHORIZED'),
      'SUPER_ADMIN authorization is required before activation readiness.',
    ],
    [
      'First Login & Activation',
      record.branches.length > 0 && record.branches.every((branch) => branch.lifecycle === 'ACTIVE'),
      'Activation requires an eligible Hospital Admin first login and an active subscription.',
    ],
  ];
  const completed = milestones.filter((item) => item[1]).length;
  const activityHistory = [
    ...(onboarded?.audit || []).map((event) => ({
      id: event.id,
      at: event.at,
      actor: event.actor || 'SUPER_ADMIN',
      description: event.description || event.type,
    })),
    ...onboardingRequests.flatMap((request) =>
      (request.timeline || []).map((event) => ({
        id: event.id,
        at: event.at,
        actor: event.actor || 'SYSTEM',
        description: event.description || event.label || event.type,
      }))
    ),
  ].sort((first, second) => Date.parse(second.at || 0) - Date.parse(first.at || 0));
  return (
    <DashboardContent>
      <Grid container>
        <Grid size={{ xs: 12, lg: 5 }}>
          <Card className="hospital-card">
            <Typography variant="h6">Organization Information</Typography>
            <Divider />
            <Pair name="Hospital Name" value={onboarded?.hospitalName || hospital.name} />
            <Pair name="Hospital ID" value={onboarded?.id || hospital.id} />
            <Pair name="Hospital Code" value={record.code} />
            <Pair name="Status" value={record.status} />
            <Pair name="Owner" value={record.owner} />
            <Pair name="Owner Email" value={record.email} />
            <Pair name="Contact" value={record.contact} />
            <Pair name="Registered Date" value={record.registered} />
          </Card>
        </Grid>
      </Grid>
    </DashboardContent>
  );

  return (
    <DashboardContent>
      <Button onClick={() => navigate('/super-admin/hospitals')}>← All Hospitals</Button>
      <Box className="hospital-record-header">
        <Box>
          <Typography variant="h4">{onboarded?.hospitalName || hospital.name}</Typography>
          <Typography color="text.secondary">
            {record.code} · {onboarded?.city || hospital.company}, {record.state}
          </Typography>
        </Box>
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, flexWrap: 'wrap' }}>
          {label(record.status)}
          {eligibility.eligible && (
            <Button variant="contained" onClick={() => setInviteDialog(true)}>
              Send Owner Invitation
            </Button>
          )}
        </Box>
      </Box>
      <Grid container spacing={2} sx={{ mb: 3 }}>
        {[
          ['Total Branches', record.branches.length],
          [
            'Active Branches',
            record.branches.filter((branch) => branch.status === 'ACTIVE').length,
          ],
          ['Setup Pending', record.branches.filter((branch) => branch.status !== 'ACTIVE').length],
          ['Hospital Owner', record.owner],
        ].map(([name, value]) => (
          <Grid key={name} size={{ xs: 6, md: 3 }}>
            <Card className="hospital-kpi">
              <Typography variant="body2" color="text.secondary">
                {name}
              </Typography>
              <Typography variant="h5">{value}</Typography>
            </Card>
          </Grid>
        ))}
      </Grid>
      <Grid container spacing={3} sx={{ mb: 3 }}>
          <Grid size={{ xs: 12, lg: 5 }}>
            <Card className="hospital-card">
              <Typography variant="h6">Organization Information</Typography>
              <Divider />
              <Pair name="Hospital Name" value={onboarded?.hospitalName || hospital.name} />
              <Pair name="Hospital ID" value={onboarded?.id || hospital.id} />
              <Pair name="Hospital Code" value={record.code} />
              <Pair name="Status" value={record.status} />
              <Pair name="Owner" value={record.owner} />
              <Pair name="Owner Email" value={record.email} />
              <Pair name="Contact" value={record.contact} />
              <Pair name="Registered Date" value={record.registered} />
            </Card>
          </Grid>
          <Grid size={{ xs: 12, lg: 7 }}>
            <Card className="hospital-card">
              <Typography variant="h6">Your Hospital Setup</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
                Demo/read-only view — actual workflow state requires backend data.
              </Typography>
              <Typography variant="body2">
                {completed} of 5 milestones complete ({completed * 20}%)
              </Typography>
              {milestones.map(([name, complete, detail], index) => (
                <Accordion key={name} defaultExpanded={!complete && index === completed}>
                  <AccordionSummary expandIcon={<Iconify icon="eva:arrow-ios-downward-fill" />}>
                    <Box className="milestone-title">
                      <Iconify
                        icon={complete ? 'solar:check-circle-bold' : 'solar:clock-circle-bold'}
                        color={complete ? 'success.main' : 'warning.main'}
                      />
                      <Typography>{name}</Typography>
                    </Box>
                  </AccordionSummary>
                  <AccordionDetails>
                    <Typography variant="body2">{detail}</Typography>
                  </AccordionDetails>
                </Accordion>
              ))}
            </Card>
          </Grid>
      </Grid>
      <Card sx={{ mb: 3 }}>
          <TableContainer>
            <MinimalsTable>
              <TableHead>
                <TableRow>
                  {[
                    'Branch Name',
                    'Code',
                    'Type',
                    'City',
                    'Beds',
                    'Status',
                    'Subscription',
                    'Lifecycle',
                    'Admin',
                    '',
                  ].map((item) => (
                    <TableCell key={item}>{item}</TableCell>
                  ))}
                </TableRow>
              </TableHead>
              <TableBody>
                {record.branches.map((branch) => (
                  <TableRow key={branch.id}>
                    <TableCell>{branch.name}</TableCell>
                    <TableCell>{branch.code}</TableCell>
                    <TableCell>{branch.type}</TableCell>
                    <TableCell>{branch.city}</TableCell>
                    <TableCell>{branch.beds}</TableCell>
                    <TableCell>{label(branch.status)}</TableCell>
                    <TableCell>{branch.plan}</TableCell>
                    <TableCell>{label(branch.lifecycle)}</TableCell>
                    <TableCell>{branch.admin}{branch.replacement && <Typography variant="caption" display="block">Replacement: {branch.replacement}</Typography>}</TableCell>
                    <TableCell>
                      <Button
                        size="small"
                        onClick={() =>
                          navigate(`/super-admin/hospitals/${hospitalId}/branches/${branch.id}`)
                        }
                      >
                        View Details
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </MinimalsTable>
          </TableContainer>
      </Card>
      {!!onboarded?.emergencyIncidents?.length && (
        <Card className="hospital-card" sx={{ mb: 3 }}>
          <Typography variant="h6">Emergency Admin Incidents</Typography>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
            SUPER_ADMIN security controls. Applying or releasing a hold does not activate or close
            Admin recovery automatically.
          </Typography>
          {onboarded.emergencyIncidents.map((incident) => {
            const incidentBranch = onboarded.registeredBranches?.find(
              (branch) => branch.branchId === incident.branchId
            );
            const recovery = incidentBranch?.emergencyRecoveries?.find(
              (item) => item.incidentId === incident.id
            );
            return (
              <Box
                key={incident.id}
                sx={{ py: 1.5, borderBottom: '1px solid', borderColor: 'divider' }}
              >
                <Typography variant="subtitle2">
                  {incidentBranch?.name || incident.branchId} · {incident.status}
                </Typography>
                <Typography variant="body2" color="text.secondary">
                  Recovery: {recovery?.status || 'Not created'} · Security hold:{' '}
                  {incident.securityHold?.active
                    ? `ACTIVE (${incident.securityHold.reason})`
                    : 'None'}
                </Typography>
                <Typography variant="caption" color="text.secondary">
                  {incident.reason} — {incident.details}
                </Typography>
                <Stack direction="row" gap={1} flexWrap="wrap" sx={{ mt: 1 }}>
                  <Button
                    size="small"
                    onClick={() => openIncidentAction(incident, 'UNDER_REVIEW', 'Mark Under Review')}
                  >
                    Mark Under Review
                  </Button>
                  <Button
                    size="small"
                    onClick={() =>
                      openIncidentAction(
                        incident,
                        'REMEDIATION_REQUIRED',
                        'Mark Remediation Required'
                      )
                    }
                  >
                    Mark Remediation Required
                  </Button>
                  {!incident.securityHold?.active && (
                    <Button
                      size="small"
                      color="error"
                      onClick={() =>
                        openIncidentAction(incident, 'APPLY_HOLD', 'Apply Security Hold')
                      }
                    >
                      Apply Security Hold
                    </Button>
                  )}
                  {incident.securityHold?.active && (
                    <Button
                      size="small"
                      onClick={() => openIncidentAction(incident, 'RELEASE_HOLD', 'Release Hold')}
                    >
                      Release Hold
                    </Button>
                  )}
                  <Button
                    size="small"
                    onClick={() =>
                      openIncidentAction(incident, 'READY_FOR_CLOSURE', 'Mark Ready for Closure')
                    }
                  >
                    Mark Ready for Closure
                  </Button>
                  <Button
                    size="small"
                    onClick={() => openIncidentAction(incident, 'CLOSE', 'Close Incident')}
                  >
                    Close Incident
                  </Button>
                </Stack>
              </Box>
            );
          })}
        </Card>
      )}
      <Card className="hospital-card" sx={{ mb: 3 }}>
        <Typography variant="h6">Activity &amp; Audit History</Typography>
        {activityHistory.length ? activityHistory.map((event) => (
          <Box key={event.id} sx={{ py: 1, borderBottom: '1px solid', borderColor: 'divider' }}>
            <Typography variant="body2">{event.description}</Typography>
            <Typography variant="caption" color="text.secondary">
              {event.actor} · {event.at ? new Date(event.at).toLocaleString() : 'Timestamp unavailable'}
            </Typography>
          </Box>
        )) : (
          <Typography color="text.secondary">No persisted activity is available for this hospital.</Typography>
        )}
      </Card>
      <Dialog open={inviteDialog} onClose={() => setInviteDialog(false)} fullWidth maxWidth="sm">
        <DialogTitle>Send Owner Invitation?</DialogTitle>
        <DialogContent>
          This creates a demo invitation for {onboarded?.ownerEmail}. No email will be sent.
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setInviteDialog(false)}>Cancel</Button>
          <Button variant="contained" onClick={() => { sendOwnerInvitation(onboarded.id); setOnboarded(getOnboardedHospital(onboarded.id)); setInviteDialog(false); }}>Send Invitation</Button>
        </DialogActions>
      </Dialog>
      <Dialog open={!!incidentAction} onClose={() => setIncidentAction(null)} fullWidth maxWidth="sm"><DialogTitle>{incidentAction?.label}</DialogTitle><DialogContent><Typography sx={{ mb: 2 }}>SUPER_ADMIN security control. This does not activate or close Admin recovery automatically.</Typography><TextField autoFocus fullWidth required multiline minRows={3} label="Reason / investigation note" value={incidentReason} onChange={(event) => setIncidentReason(event.target.value)} />{incidentError && <Typography color="error" variant="body2" sx={{ mt: 1 }}>{incidentError}</Typography>}</DialogContent><DialogActions><Button onClick={() => setIncidentAction(null)}>Cancel</Button><Button variant="contained" onClick={() => { try { updateEmergencyIncident({ authenticated: true, role: 'SUPER_ADMIN', adminId: 'SUPER_ADMIN', organizationId: onboarded.organizationId }, onboarded.id, incidentAction.incident.id, incidentAction.action, { reason: incidentReason, confirmed: true }); setOnboarded(getOnboardedHospital(onboarded.id)); setIncidentAction(null); } catch (error) { setIncidentError(error.message); } }}>Confirm</Button></DialogActions></Dialog>
    </DashboardContent>
  );
}
export { HospitalRecordPage };
