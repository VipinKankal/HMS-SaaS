import './BranchRequestDetailsPage.css';

import { FileText } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Grid from '@mui/material/Grid';
import Radio from '@mui/material/Radio';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import MenuItem from '@mui/material/MenuItem';
import TextField from '@mui/material/TextField';
import RadioGroup from '@mui/material/RadioGroup';
import Typography from '@mui/material/Typography';
import DialogTitle from '@mui/material/DialogTitle';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';
import FormControlLabel from '@mui/material/FormControlLabel';

import { DashboardContent } from 'src/layouts/dashboard';
import { apiFetch } from 'src/services/apiClient';
import { Status } from 'src/roles/super-admin/components/branch-workflow/BranchWorkflowShell';
import { useBranchDemoState } from 'src/roles/super-admin/demo/branch-workflow/branchDemoStore';
import { InspectionReportDialog } from 'src/roles/super-admin/components/branch-workflow/InspectionReportDialog';
import {
  scheduleVisit,
  markVisitNotRequired,
  submitInspectionReport,
  authorizeOnboardingPlan,
  submitRevisedRecommendation,
  markInspectionReportNotInterested,
  publishReviewedInspectionRecommendation,
} from 'src/roles/super-admin/demo/branch-workflow/branchDemoService';

function BranchRequestDetailsPage() {
  const { requestId } = useParams();
  const navigate = useNavigate();
  const state = useBranchDemoState();
  const [persistedRequest, setPersistedRequest] = useState(null);
  const isPersistedId = /^[0-9a-f-]{36}$/i.test(requestId || '');
  useEffect(() => {
    if (!isPersistedId) return undefined;
    let active = true;
    apiFetch(`/api/v1/super-admin/onboarding/${requestId}`).then(async (response) => {
      const body = await response.json().catch(() => ({}));
      if (active && response.ok) setPersistedRequest(body.data || null);
    }).catch(() => undefined);
    return () => { active = false; };
  }, [isPersistedId, requestId]);
  const request = useMemo(
    () => persistedRequest || state.requests.find((item) => item.id === requestId),
    [requestId, state.requests, persistedRequest]
  );
  const siteVisit = useMemo(
    () => state.visits.find((item) => item.requestId === requestId),
    [requestId, state.visits]
  );
  const [isVisitDialogOpen, setIsVisitDialogOpen] = useState(false);
  const [isInspectionReportOpen, setIsInspectionReportOpen] = useState(false);
  const [isRequestViewOpen, setIsRequestViewOpen] = useState(false);
  const [visitDecision, setVisitDecision] = useState('REQUIRED');
  const [visitDate, setVisitDate] = useState('2026-11-01');
  const [visitTime, setVisitTime] = useState('10:30');
  const [inspector, setInspector] = useState('Dr. Meera Shah');
  const [notes, setNotes] = useState('');
  const [reason, setReason] = useState('');
  const [isRevisionOpen, setIsRevisionOpen] = useState(false);
  const [revisedPlan, setRevisedPlan] = useState('professional');
  const [revisedReason, setRevisedReason] = useState('');
  const [authorizationReason, setAuthorizationReason] = useState('');
  const [inspectionReviewReason, setInspectionReviewReason] = useState('');
  if (!request)
    return (
      <DashboardContent>
        <Typography>Branch request not found.</Typography>
        <Button onClick={() => navigate('/super-admin/branch-requests')}>Back</Button>
      </DashboardContent>
    );
  const saveSiteVisitDecision = () => {
    if (isPersistedId) {
      const endpoint = visitDecision === 'REQUIRED' ? 'schedule-visit' : 'waiver';
      const payload = visitDecision === 'REQUIRED'
        ? { visitDate: visitDate.substring(0, 10), notes, assignedVerificationPerson: inspector }
        : { reason };
      apiFetch(`/api/v1/super-admin/onboarding/${requestId}/${endpoint}`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(payload),
      }).then(async (response) => {
        if (!response.ok) { const body = await response.json().catch(() => ({})); throw new Error(body.message || 'Unable to save site visit decision.'); }
        setIsVisitDialogOpen(false);
      }).catch((error) => window.alert(error.message));
      return;
    }
    if (visitDecision === 'REQUIRED') {
      scheduleVisit(request.id, { date: visitDate, time: visitTime, inspector, notes });
    } else {
      markVisitNotRequired(request.id, { reason });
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
      <Grid container spacing={3}>
        <Grid size={{ xs: 12, md: 8 }}>
          <Card className="branch-detail-card">
            <Typography variant="h6">Owner Submitted Information</Typography>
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
            {request.source === 'SUPER_ADMIN_ONBOARDING' && (
              <Box sx={{ mt: 2 }}>
                <Typography variant="subtitle2">Final Plan Authorization</Typography>
                <Typography variant="body2" color="text.secondary">Provisional plan: {request.preferredPlan || 'Not selected'} · {request.authorization?.status || 'PENDING'}</Typography>
                {request.authorization?.status !== 'AUTHORIZED' && (
                  <>
                    <TextField fullWidth size="small" sx={{ mt: 1 }} label="Authorization Reason" value={authorizationReason} onChange={(event) => setAuthorizationReason(event.target.value)} />
                    <Button sx={{ mt: 1 }} variant="contained" disabled={!authorizationReason.trim() || (request.siteVisitRequired && request.inspectionReport?.status !== 'SUBMITTED')} onClick={() => authorizeOnboardingPlan(request.id, authorizationReason)}>
                      Authorize Plan
                    </Button>
                  </>
                )}
              </Box>
            )}
          </Card>
          {request.status === 'INSPECTION_REVIEW_READY' && request.inspectionReport?.status === 'SUBMITTED' && request.source !== 'SUPER_ADMIN_ONBOARDING' && (
            <Card className="branch-detail-card" sx={{ mt: 3 }}>
              <Typography variant="h6">SUPER_ADMIN Inspection Review</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>Review the submitted inspection findings, branch capacity and clinical facilities before notifying the Hospital Owner. This does not activate a subscription.</Typography>
              <TextField label="Review & Approval Reason" required fullWidth multiline minRows={2} value={inspectionReviewReason} onChange={(event) => setInspectionReviewReason(event.target.value)} />
              <Button variant="contained" sx={{ mt: 2 }} disabled={!inspectionReviewReason.trim()} onClick={() => { publishReviewedInspectionRecommendation(request.id, inspectionReviewReason); setInspectionReviewReason(''); }}>Approve Review & Notify Owner</Button>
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
                  time: request.submittedAt.slice(0, 16).replace('T', ' '),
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
                    siteVisit?.inspectionReport && (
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
      <Dialog fullWidth maxWidth="sm" open={isVisitDialogOpen} onClose={() => setIsVisitDialogOpen(false)}>
        <DialogTitle>Site Visit Decision</DialogTitle>
        <DialogContent className="site-visit-dialog-content">
          <RadioGroup
            row
            value={visitDecision}
            onChange={(event) => setVisitDecision(event.target.value)}
          >
            <FormControlLabel value="REQUIRED" control={<Radio />} label="Required" />
            <FormControlLabel value="NOT_REQUIRED" control={<Radio />} label="Not Required" />
          </RadioGroup>
          {visitDecision === 'REQUIRED' ? (
            <>
              <TextField
                fullWidth
                type="date"
                label="Date"
                value={visitDate}
                onChange={(event) => setVisitDate(event.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
              />
              <TextField
                fullWidth
                type="time"
                label="Time"
                value={visitTime}
                onChange={(event) => setVisitTime(event.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
              />
              <TextField
                fullWidth
                label="Inspector"
                value={inspector}
                onChange={(event) => setInspector(event.target.value)}
              />
              <TextField
                fullWidth
                multiline
                minRows={3}
                label="Notes"
                value={notes}
                onChange={(event) => setNotes(event.target.value)}
              />
            </>
          ) : (
            <TextField
              required
              fullWidth
              multiline
              minRows={3}
              label="Reason note"
              value={reason}
              onChange={(event) => setReason(event.target.value)}
            />
          )}
        </DialogContent>
        <DialogActions>
          <Button color="inherit" onClick={() => setIsVisitDialogOpen(false)}>
            Cancel
          </Button>
          <Button
            variant="contained"
            onClick={saveSiteVisitDecision}
            disabled={
              visitDecision === 'REQUIRED'
                ? !visitDate || !visitTime || !inspector
                : !reason
            }
          >
            Save Decision
          </Button>
        </DialogActions>
      </Dialog>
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
              ['Expected Doctors', 'Not specified'],
              ['Expected Staff', 'Not specified'],
              ['Expected Daily Patients', 'Not specified'],
              ['Expected Monthly Visits', 'Not specified'],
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
              ['OPD Facility', 'Yes'],
              ['IPD Facility', 'No'],
              ['Emergency Services', 'No'],
              ['Laboratory Facility', 'No'],
              ['Radiology Facility', 'No'],
              ['Operation Theatre', 'No'],
            ].map(([label, value]) => (
              <Box className="request-view-row" key={label}>
                <Typography color="text.secondary">{label}</Typography>
                <Typography>{value}</Typography>
              </Box>
            ))}
          </Box>
          <Box className="request-view-section">
            <Typography variant="h6">Subscription Plan</Typography>
            <Typography color="text.secondary">Not selected</Typography>
          </Box>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setIsRequestViewOpen(false)}>Close</Button>
        </DialogActions>
      </Dialog>
      <InspectionReportDialog
        open={isInspectionReportOpen}
        request={request}
        visit={siteVisit}
        onClose={() => setIsInspectionReportOpen(false)}
        onSubmit={(details) => submitInspectionReport(request.id, details)}
        onNotInterested={(notInterestedReason) =>
          markInspectionReportNotInterested(request.id, notInterestedReason)
        }
      />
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
          <Button variant="contained" disabled={!revisedReason.trim()} onClick={() => { submitRevisedRecommendation(request.id, { planId: revisedPlan, reason: revisedReason }); setIsRevisionOpen(false); }}>
            Submit Revised Recommendation
          </Button>
        </DialogActions>
      </Dialog>
    </DashboardContent>
  );
}
export { BranchRequestDetailsPage };
