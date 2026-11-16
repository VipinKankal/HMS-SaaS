import './BranchRequestDetailsPage.css';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Grid from '@mui/material/Grid';
import { FileText } from 'lucide-react';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import MenuItem from '@mui/material/MenuItem';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import { apiFetch } from 'src/services/apiClient';
import DialogTitle from '@mui/material/DialogTitle';
import { useMemo, useState, useEffect } from 'react';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';
import { DashboardContent } from 'src/layouts/dashboard';
import { useParams, useNavigate } from 'react-router-dom';
import { Status } from 'src/roles/super-admin/components/branch-workflow/BranchWorkflowShell';
import { SiteVisitReportDialog } from 'src/roles/super-admin/components/branch-workflow/SiteVisitReportDialog';

function BranchRequestDetailsPage() {
  const { requestId } = useParams();
  const navigate = useNavigate();
  const [persistedRequest, setPersistedRequest] = useState(null);
  const isPersistedId = /^[0-9a-f-]{36}$/i.test(requestId || '');
  useEffect(() => {
    if (!isPersistedId) return undefined;
    let active = true;
    apiFetch(`/api/v1/super-admin/onboarding/${requestId}`).then(async (response) => {
      const body = await response.json().catch(() => ({}));
      if (active && response.ok) {
        const item = body.data;
        setPersistedRequest(item ? {
          ...item,
          hospital: item.hospitalName || item.organizationId,
          hospitalCode: item.hospitalCode || '',
          owner: item.hospitalOwner || '',
          hospitalOwnerContact: item.hospitalOwnerContact || '',
          branch: item.branchName,
          branchCode: item.branchCode,
          city: item.city || '',
          state: item.state || '',
          email: item.branchEmail || item.adminEmail || '',
          phone: item.branchPhone || '',
          address: item.addressLine1 || '',
          pin: item.postalCode || '',
          source: item.requestSource,
          submittedAt: item.createdAt,
          siteVisitStatus: item.visitStatus,
          siteVisitRequired: item.visitRequired,
          timeline: [],
        } : null);
      }
    }).catch(() => undefined);
    return () => { active = false; };
  }, [isPersistedId, requestId]);
  const request = useMemo(() => persistedRequest, [persistedRequest]);
  const siteVisit = useMemo(
    () => request?.scheduledVisitDate ? { scheduledAt: `${request.scheduledVisitDate}T${request.scheduledVisitTime || '00:00'}`, status: request.visitStatus } : null,
    [request]
  );
  const [isVisitDialogOpen, setIsVisitDialogOpen] = useState(false);
  const [isInspectionReportOpen, setIsInspectionReportOpen] = useState(false);
  const [isRequestViewOpen, setIsRequestViewOpen] = useState(false);
  const [visitDate, setVisitDate] = useState('');
  const [visitTime, setVisitTime] = useState('');
  const [personName, setPersonName] = useState('');
  const [isRevisionOpen, setIsRevisionOpen] = useState(false);
  const [revisedPlan, setRevisedPlan] = useState('professional');
  const [revisedReason, setRevisedReason] = useState('');
  const [inspectionReviewReason, setInspectionReviewReason] = useState('');
  const [actionError, setActionError] = useState('');
  const [savingAction, setSavingAction] = useState(false);
  const [isCompleteVisitOpen, setIsCompleteVisitOpen] = useState(false);
  if (!request)
    return (
      <DashboardContent>
        <Typography>Branch request not found.</Typography>
        <Button onClick={() => navigate('/super-admin/branch-requests')}>Back</Button>
      </DashboardContent>
    );
  const changeRequestStatus = async (action, payload) => {
    setSavingAction(true);
    setActionError('');
    const response = await apiFetch(`/api/v1/super-admin/onboarding/${requestId}/${action}`, {
      method: 'POST',
      headers: payload ? { 'Content-Type': 'application/json' } : undefined,
      body: payload ? JSON.stringify(payload) : undefined,
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) {
      setActionError(body.message || 'Unable to update the branch request.');
      setSavingAction(false);
      return;
    }
    setPersistedRequest((current) => ({ ...current, ...body.data }));
    setSavingAction(false);
  };
  const saveSiteVisitDecision = () => {
    if (isPersistedId) {
      const endpoint = 'schedule-site-visit';
      const payload = { personName: personName.trim() || request.assignedVerificationPerson, visitDate: visitDate || request.scheduledVisitDate?.slice(0, 10), visitTime: visitTime || request.scheduledVisitTime?.slice(0, 5) || '10:30' };
      setSavingAction(true);
      setActionError('');
      apiFetch(`/api/v1/super-admin/onboarding/${requestId}/${endpoint}`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload),
      }).then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || 'Unable to save site visit decision.');
        setPersistedRequest((current) => ({ ...current, ...body.data }));
        setIsVisitDialogOpen(false);
        setSavingAction(false);
      }).catch((error) => { setActionError(error.message); setSavingAction(false); });
      return;
    }
    setIsVisitDialogOpen(false);
  };
  return (
    <DashboardContent>
      <Box className="branch-detail-heading">
        <Box>
          <Button onClick={() => navigate('/super-admin/branch-requests')}>
            ← Back to Branch Requests
          </Button>
          <Typography variant="h4">Branch Request {request.id}</Typography>
        </Box>
        <Status value={request.status} />
      </Box>
      {actionError && <Typography color="error" sx={{ mb: 2 }}>{actionError}</Typography>}
      {request.status === 'REJECTED' && (
        <Card className="branch-detail-card" sx={{ mb: 2 }}>
          <Typography variant="h6" color="error">Rejected Request</Typography>
          <Typography>Source: {request.rejectionSource?.replaceAll('_', ' ') || 'Super Admin'}</Typography>
          <Typography>Reason: {request.rejectionReason || '—'}</Typography>
          <Typography>Time: {request.rejectedAt ? new Date(request.rejectedAt).toLocaleString('en-IN') : '—'}</Typography>
        </Card>
      )}
      <Grid container spacing={3}>
        <Grid size={{ xs: 12, md: 8 }}>
          <Card className="branch-detail-card">
            <Typography variant="h6">{request.source === 'SUPER_ADMIN_ONBOARDING' ? 'Super Admin Submitted Information' : 'Owner Submitted Information'}</Typography>
            {[
              ['Hospital', request.hospital],
              ['Request Source', request.source?.replaceAll('_', ' ') || 'HOSPITAL OWNER'],
              ['Hospital Owner', request.owner],
              ['Proposed Branch', request.branch],
              ['Branch Code', request.branchCode],
              ['Email', request.email],
              ['Contact', request.phone],
              ['Address', request.address],
              ['City / State', `${request.city}, ${request.state}`],
              ['PIN Code', request.pin],
            ].map(([label, value]) => (
              <Box className="detail-item" key={label}>
                <Typography color="text.secondary">{label}</Typography>
                <Typography>{value}</Typography>
              </Box>
            ))}
            {request.source !== 'SUPER_ADMIN_ONBOARDING' && ['PENDING_APPROVAL', 'PENDING_REVIEW', 'UNDER_REVIEW', 'INSPECTION_REVIEW_READY'].includes(request.status) && (
              <Box sx={{ mt: 2, display: 'flex', gap: 1 }}>
                <Button variant="contained" disabled={savingAction} onClick={() => changeRequestStatus('approve')}>
                  Approve Request
                </Button>
                <Button color="error" disabled={savingAction} onClick={() => {
                  const rejectionReason = window.prompt('Enter the rejection reason');
                  if (rejectionReason?.trim()) changeRequestStatus('reject', { reason: rejectionReason.trim() });
                }}>
                  Reject Request
                </Button>
              </Box>
            )}
          </Card>
          <Card className="branch-detail-card" sx={{ mt: 3 }}>
            <Typography variant="h6">Schedule Site Visit</Typography>
            <Box className="detail-item"><Typography color="text.secondary">Status</Typography><Status value={request.visitStatus || 'NOT_SCHEDULED'} /></Box>
            <Box className="detail-item"><Typography color="text.secondary">Visit Date & Time</Typography><Typography>{request.scheduledVisitDate ? `${request.scheduledVisitDate} ${request.scheduledVisitTime || ''}` : 'Not scheduled'}</Typography></Box>
            <Box sx={{ display: 'flex', gap: 1, flexWrap: 'wrap' }}>
              {request.visitStatus !== 'COMPLETED' && <Button variant="contained" onClick={() => setIsVisitDialogOpen(true)}>{request.scheduledVisitDate ? 'Reschedule Site Visit' : 'Schedule Site Visit'}</Button>}
              {request.scheduledVisitDate && <Button variant="outlined" onClick={() => setIsVisitDialogOpen(true)}>View Scheduled Visit</Button>}
            </Box>
          </Card>
          {request.scheduledVisitDate && request.visitStatus !== 'COMPLETED' && (
            <Card className="branch-detail-card" sx={{ mt: 3 }}>
              <Typography variant="h6">Complete Site Visit</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                Submit the report and one subscription recommendation after conducting the physical visit.
              </Typography>
              <Button variant="contained" onClick={() => setIsCompleteVisitOpen(true)}>Complete Site Visit</Button>
            </Card>
          )}
          {request.source === 'SUPER_ADMIN_ONBOARDING' && request.siteVisitRequired && request.status === 'PENDING_APPROVAL' && (
            <Card className="branch-detail-card" sx={{ mt: 3 }}>
              <Typography variant="h6">Super Admin Final Review</Typography>
              <Typography>Site Visit: {request.visitStatus || 'PENDING'}</Typography>
              <Typography>Owner Decision: {request.ownerPlanDecision || 'PENDING'}</Typography>
              {request.verificationReport && <Typography sx={{ whiteSpace: 'pre-wrap', mt: 1 }}>Report: {request.verificationReport}</Typography>}
              {request.recommendedPlanSnapshot && <Typography sx={{ mt: 1 }}>Recommended plan: {request.recommendedPlanSnapshot.name}</Typography>}
              <Box sx={{ mt: 2, display: 'flex', gap: 1 }}>
                <Button variant="contained" disabled={savingAction || request.ownerPlanDecision !== 'ACCEPT' || request.visitStatus !== 'COMPLETED'}
                  onClick={() => changeRequestStatus('approve')}>Approve Request</Button>
                <Button color="error" disabled={savingAction || request.ownerPlanDecision !== 'ACCEPT'} onClick={() => {
                  const reason = window.prompt('Enter the final rejection reason');
                  if (reason?.trim()) changeRequestStatus('reject', { reason: reason.trim() });
                }}>Reject Request</Button>
              </Box>
            </Card>
          )}
          {request.status === 'INSPECTION_REVIEW_READY' && request.inspectionReport?.status === 'SUBMITTED' && request.source !== 'SUPER_ADMIN_ONBOARDING' && (
            <Card className="branch-detail-card" sx={{ mt: 3 }}>
              <Typography variant="h6">SUPER_ADMIN Inspection Review</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                Review the submitted inspection findings, branch capacity and clinical facilities before notifying the Hospital Owner. This does not activate a subscription.
              </Typography>
              <TextField label="Review & Approval Reason" required fullWidth multiline minRows={2} value={inspectionReviewReason} onChange={(event) => setInspectionReviewReason(event.target.value)} />
              <Button variant="contained" sx={{ mt: 2 }} disabled={!inspectionReviewReason.trim()} onClick={() => {
                apiFetch(`/api/v1/super-admin/onboarding/${requestId}/publish-review`, {
                  method: 'POST',
                  headers: { 'Content-Type': 'application/json' },
                  body: JSON.stringify({ reason: inspectionReviewReason }),
                }).then(async (res) => {
                  const b = await res.json().catch(() => ({}));
                  if (!res.ok) throw new Error(b.message || 'Unable to publish review.');
                  setPersistedRequest((current) => ({ ...current, ...b.data }));
                  setInspectionReviewReason('');
                }).catch((err) => setActionError(err.message || 'Unable to publish review.'));
              }}>
                Approve Review & Notify Owner
              </Button>
            </Card>
          )}
          {request.inspectionReport?.planChange && (
            <Card className="branch-detail-card" sx={{ mt: 3 }}>
              <Typography variant="h6">Owner Requested Plan Change</Typography>
              {[
                ['Change Type', request.inspectionReport.planChange.changeType],
                ['Preferred Plan', request.inspectionReport.planChange.preferredPlan || 'No plan preference'],
                ['Reason', request.inspectionReport.planChange.reason],
                ['Requested', request.inspectionReport.planChange.requestedAt.slice(0, 16).replace('T', ' ')],
              ].map(([label, value]) => (
                <Box className="detail-item" key={label}>
                  <Typography color="text.secondary">{label}</Typography>
                  <Typography>{value}</Typography>
                </Box>
              ))}
              <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
                Current recommendation version: {request.inspectionReport.recommendations?.at(-1)?.version || 1}
              </Typography>
              <Button sx={{ mt: 1 }} variant="outlined" onClick={() => setIsRevisionOpen(true)}>
                Review & Submit Revised Recommendation
              </Button>
            </Card>
          )}
        </Grid>
        <Grid size={{ xs: 12, md: 4 }}>
          <Card className="branch-progress-card">
            <Typography variant="h6">Request Timeline</Typography>
            <Box className="request-timeline">
              {[
                {
                  time: request.submittedAt?.slice(0, 16).replace('T', ' ') || '—',
                  activity: 'Owner submitted branch request',
                },
                {
                  time: siteVisit?.scheduledAt.slice(0, 16).replace('T', ' ') || 'Pending',
                  activity: 'Site visit scheduled',
                },
                {
                  time:
                    siteVisit?.status === 'COMPLETED'
                      ? siteVisit.scheduledAt.slice(0, 16).replace('T', ' ')
                      : 'Pending',
                    activity:
                      siteVisit?.status === 'COMPLETED'
                        ? 'Inspector completed site visit and submitted inspection report'
                        : 'Inspector site visit pending',
                },
              ].map(({ time, activity }) => (
                <Box className="request-timeline-item" key={activity}>
                  <Typography variant="caption" color="text.secondary">
                    {time}
                  </Typography>
                  <Typography variant="body2">{activity}</Typography>
                  {activity === 'Owner submitted branch request' && (
                    <Button
                      size="small"
                      className="schedule-site-visit-button"
                      onClick={() => setIsRequestViewOpen(true)}
                    >
                      View
                    </Button>
                  )}
                  {activity === 'Site visit scheduled' && (
                    <Button
                      size="small"
                      className="schedule-site-visit-button"
                      onClick={() => setIsVisitDialogOpen(true)}
                    >
                      Schedule Site Visit
                    </Button>
                  )}
                  {activity === 'Inspector completed site visit and submitted inspection report' &&
                    request.inspectionReport && (
                      <Button
                        size="small"
                        startIcon={<FileText size={16} />}
                        className="schedule-site-visit-button"
                        onClick={() => setIsInspectionReportOpen(true)}
                      >
                        {request.inspectionReport?.status === 'SUBMITTED' ? 'View Inspection Report' : 'Add Inspection Report'}
                      </Button>
                    )}
                </Box>
              ))}
              {request.timeline.slice(1).map((event) => (
                <Box className="request-timeline-item" key={`${event.at}-${event.label}`}>
                  <Typography variant="caption" color="text.secondary">
                    {event.at.slice(0, 16).replace('T', ' ')}
                  </Typography>
                  <Typography variant="body2">{event.label}</Typography>
                </Box>
              ))}
            </Box>
          </Card>
        </Grid>
      </Grid>
      <Dialog fullWidth maxWidth="xs" open={isVisitDialogOpen} onClose={() => setIsVisitDialogOpen(false)}
        slotProps={{ paper: { sx: { borderRadius: 3, width: 'calc(100% - 32px)', maxWidth: 440, p: { xs: 1, sm: 2 } } } }}>
        <DialogTitle sx={{ textAlign: 'center', fontWeight: 700, pt: 3 }}>Schedule Site Visit</DialogTitle>
        <DialogContent className="site-visit-dialog-content">
          <TextField fullWidth required label="Person Name" value={personName || request.assignedVerificationPerson || ''}
            onChange={(event) => setPersonName(event.target.value)} inputProps={{ maxLength: 200 }} />
          <TextField fullWidth required type="date" label="Schedule Date" value={visitDate || request.scheduledVisitDate?.slice(0, 10) || ''}
            onChange={(event) => setVisitDate(event.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
          <TextField fullWidth required type="time" label="Schedule Time" value={visitTime || request.scheduledVisitTime?.slice(0, 5) || '10:30'}
            onChange={(event) => setVisitTime(event.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 3, flexDirection: { xs: 'column-reverse', sm: 'row' }, gap: 1, '& > :not(style) ~ :not(style)': { ml: 0 } }}>
          <Button color="inherit" onClick={() => setIsVisitDialogOpen(false)}>Cancel</Button>
          <Button variant="contained" disabled={!(personName.trim() || request.assignedVerificationPerson) || !(visitDate || request.scheduledVisitDate) || !(visitTime || request.scheduledVisitTime) || savingAction} onClick={saveSiteVisitDecision}>
            {savingAction ? 'Scheduling…' : 'Schedule Site Visit'}
          </Button>
        </DialogActions>
      </Dialog>
      <SiteVisitReportDialog open={isCompleteVisitOpen} onClose={() => setIsCompleteVisitOpen(false)} request={request} onSubmitted={(item) => { setPersistedRequest((current) => ({ ...current, ...item })); setIsCompleteVisitOpen(false); }} />
      <Dialog
        className="request-view-dialog"
        fullWidth
        maxWidth="sm"
        open={isRequestViewOpen}
        onClose={() => setIsRequestViewOpen(false)}
      >
        <DialogTitle>Branch Request Details</DialogTitle>
        <DialogContent dividers className="request-view-dialog-content">
          <Box className="request-view-section">
            <Typography variant="h6">Capacity & Workforce</Typography>
            {[
              ['Expected Doctors', request.expectedDoctors ?? 'Not specified'],
              ['Expected Staff', request.expectedStaff ?? 'Not specified'],
              ['Expected Daily Patients', 'Not specified'],
              ['Expected Monthly Visits', request.monthlyVisitsEstimate ?? 'Not specified'],
            ].map(([label, value]) => (
              <Box className="request-view-row" key={label}>
                <Typography color="text.secondary">{label}</Typography>
                <Typography>{value}</Typography>
              </Box>
            ))}
          </Box>
          <Box className="request-view-section">
            <Typography variant="h6">Clinical Facilities</Typography>
            {[
              ['Configured Facilities', request.facilities || 'Not specified'],
            ].map(([label, value]) => (
              <Box className="request-view-row" key={label}>
                <Typography color="text.secondary">{label}</Typography>
                <Typography>{value}</Typography>
              </Box>
            ))}
          </Box>
          <Box className="request-view-section">
            <Typography variant="h6">Subscription Plan</Typography>
            <Typography color="text.secondary">{request.planName || request.planId || 'Not selected'}</Typography>
          </Box>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setIsRequestViewOpen(false)}>Close</Button>
        </DialogActions>
      </Dialog>
      <Dialog
        className="request-view-dialog"
        fullWidth
        maxWidth="sm"
        open={isInspectionReportOpen}
        onClose={() => setIsInspectionReportOpen(false)}
      >
        <DialogTitle>Inspection Report</DialogTitle>
        <DialogContent>
          <Typography variant="body2">Inspection report details for {request.branch}.</Typography>
          <TextField
            fullWidth
            multiline
            minRows={4}
            label="Inspection Findings"
            value={request.inspectionReport?.findings || ''}
            onChange={(event) => {
              apiFetch(`/api/v1/super-admin/onboarding/${requestId}/inspection-report`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ findings: event.target.value }),
              }).catch((err) => setActionError(err.message || 'Unable to submit inspection report.'));
            }}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setIsInspectionReportOpen(false)}>Close</Button>
        </DialogActions>
      </Dialog>
      <Dialog fullWidth maxWidth="sm" open={isRevisionOpen} onClose={() => setIsRevisionOpen(false)}>
        <DialogTitle>Review & Submit Revised Recommendation</DialogTitle>
        <DialogContent className="site-visit-dialog-content">
          <TextField select fullWidth label="Recommended Plan" value={revisedPlan} onChange={(event) => setRevisedPlan(event.target.value)}>
            <MenuItem value="basic">Basic Plan — ₹4,999 / Month</MenuItem>
            <MenuItem value="professional">Professional Plan — ₹9,999 / Month</MenuItem>
            <MenuItem value="enterprise">Enterprise Plan — Custom pricing</MenuItem>
          </TextField>
          <TextField required fullWidth multiline minRows={3} label="Recommendation Reason" value={revisedReason} onChange={(event) => setRevisedReason(event.target.value)} helperText="Previous recommendation is preserved in the request history." />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setIsRevisionOpen(false)}>Cancel</Button>
          <Button variant="contained" disabled={!revisedReason.trim()} onClick={() => {
            apiFetch(`/api/v1/super-admin/onboarding/${requestId}/revised-recommendation`, {
              method: 'POST',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({ planId: revisedPlan, reason: revisedReason }),
            }).then(async (res) => {
              const b = await res.json().catch(() => ({}));
              if (!res.ok) throw new Error(b.message || 'Unable to submit revised recommendation.');
              setPersistedRequest((current) => ({ ...current, ...b.data }));
              setIsRevisionOpen(false);
            }).catch((err) => setActionError(err.message || 'Unable to submit revised recommendation.'));
          }}>
            Submit Revised Recommendation
          </Button>
        </DialogActions>
      </Dialog>
    </DashboardContent>
  );
}

export { BranchRequestDetailsPage };
