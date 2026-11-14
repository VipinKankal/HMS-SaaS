import './InspectionReportDialog.css';

import toast from 'react-hot-toast';
import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Chip from '@mui/material/Chip';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import { X, FileText } from 'lucide-react';
import Divider from '@mui/material/Divider';
import Checkbox from '@mui/material/Checkbox';
import MenuItem from '@mui/material/MenuItem';
import TextField from '@mui/material/TextField';
import { useTheme } from '@mui/material/styles';
import IconButton from '@mui/material/IconButton';
import Typography from '@mui/material/Typography';
import DialogTitle from '@mui/material/DialogTitle';
import { useMemo, useState, useEffect } from 'react';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';
import useMediaQuery from '@mui/material/useMediaQuery';
import FormControlLabel from '@mui/material/FormControlLabel';

const plans = [
  {
    id: 'basic',
    name: 'Basic Plan',
    price: '₹4,999 / Month',
    billing: 'Monthly',
    coverage: '1 branch',
    users: '10 accounts',
    visits: '2,000 monthly visits',
    support: 'Business hours',
    reporting: 'Standard reports',
    modules: 'OPD, Billing, Patients',
    benefits: 'Email support and essential dashboards',
  },
  {
    id: 'professional',
    name: 'Professional Plan',
    price: '₹9,999 / Month',
    billing: 'Monthly',
    coverage: '1 branch',
    users: '30 accounts',
    visits: '10,000 monthly visits',
    support: 'Priority support',
    reporting: 'Advanced operational reports',
    modules: 'OPD, IPD, Diagnostics, Billing, Pharmacy',
    benefits: 'Priority support, advanced dashboards and exports',
  },
  {
    id: 'enterprise',
    name: 'Enterprise Plan',
    price: 'Custom pricing',
    billing: 'Annual agreement',
    coverage: 'Multi-branch',
    users: 'Custom accounts',
    visits: 'Custom visit allowance',
    support: 'Dedicated success manager',
    reporting: 'Custom and executive reports',
    modules: 'All modules and enterprise integrations',
    benefits: 'Dedicated onboarding, integrations and custom reporting',
  },
];

const planFields = [
  ['Price', 'price'],
  ['Billing Period', 'billing'],
  ['Branch Coverage', 'coverage'],
  ['User Accounts', 'users'],
  ['Monthly Visits', 'visits'],
  ['Support Type', 'support'],
  ['Reporting Features', 'reporting'],
  ['Included Modules', 'modules'],
  ['Plan Benefits', 'benefits'],
];

function PlanCard({ plan, title, provisional = false }) {
  return (
    <Card className="inspection-plan-card">
      <Box className="inspection-plan-card-heading">
        <Box>
          <Typography variant="subtitle1">{title}</Typography>
          <Typography variant="h6">{plan.name}</Typography>
        </Box>
        {provisional && <Chip size="small" label="Provisional" color="warning" />}
      </Box>
      <Typography color="primary.main" variant="subtitle1">
        {plan.price}
      </Typography>
      <Box className="inspection-plan-grid">
        {planFields.map(([label, key]) => (
          <Box key={key}>
            <Typography variant="caption" color="text.secondary">
              {label}
            </Typography>
            <Typography variant="body2">{plan[key]}</Typography>
          </Box>
        ))}
      </Box>
    </Card>
  );
}

function InspectionReportDialog({ open, request, visit, onClose, onSubmit, onNotInterested }) {
  const theme = useTheme();
  const fullScreen = useMediaQuery(theme.breakpoints.down('sm'));
  const storedReport = request?.inspectionReport;
  const readOnly = storedReport?.status === 'SUBMITTED' || storedReport?.status === 'NOT_INTERESTED';
  const ownerPlan = useMemo(
    () => plans.find((plan) => plan.id === storedReport?.ownerPlanId || plan.id === request?.ownerPlanId) || plans[1],
    [request?.ownerPlanId, storedReport?.ownerPlanId]
  );
  const inspection = storedReport?.checklist ? storedReport : visit?.inspectionReport;
  const [recommendDifferent, setRecommendDifferent] = useState(false);
  const [recommendedPlanId, setRecommendedPlanId] = useState('');
  const [notInterestedOpen, setNotInterestedOpen] = useState(false);
  const [notInterestedReason, setNotInterestedReason] = useState('');
  const [discardOpen, setDiscardOpen] = useState(false);
  const [checklist, setChecklist] = useState([]);
  const [siteVisitNote, setSiteVisitNote] = useState('');
  const [recommendationReason, setRecommendationReason] = useState('');

  useEffect(() => {
    if (!open) return;
    setRecommendDifferent(!!storedReport?.recommendedPlanId);
    setRecommendedPlanId(storedReport?.recommendedPlanId || '');
    setNotInterestedReason('');
    setNotInterestedOpen(false);
    setDiscardOpen(false);
    setChecklist(inspection?.checklist || []);
    setRecommendationReason(storedReport?.recommendationReason || '');
    setSiteVisitNote(
      inspection?.note === 'Inspection identified items requiring correction before onboarding can proceed.'
        ? ''
        : inspection?.note || ''
    );
  }, [
    open,
    request?.id,
    storedReport?.recommendedPlanId,
    storedReport?.recommendationReason,
    inspection?.checklist,
    inspection?.note,
  ]);

  const recommendedPlan = plans.find((plan) => plan.id === recommendedPlanId);
  const isDirty = !readOnly && (recommendDifferent || recommendedPlanId || recommendationReason.trim() || siteVisitNote !== (inspection?.note || ''));
  const closeWithGuard = () => {
    if (isDirty) setDiscardOpen(true);
    else onClose();
  };
  const submit = () => {
    if (!inspection || visit?.status !== 'COMPLETED') {
      toast.error('Inspector report is not available for submission.');
      return;
    }
    if (recommendDifferent && (!recommendedPlan || !recommendationReason.trim())) {
      toast.error('Select a recommended subscription and provide a reason.');
      return;
    }
    onSubmit({
      ownerPlanId: ownerPlan.id,
      recommendedPlanId: recommendDifferent ? recommendedPlan.id : null,
      recommendationReason: recommendationReason.trim(),
      checklist,
      note: siteVisitNote,
    });
    onClose();
  };
  const submitNotInterested = () => {
    if (!notInterestedReason.trim()) return;
    onNotInterested(notInterestedReason.trim());
    setNotInterestedOpen(false);
    onClose();
  };

  return (
    <>
      <Dialog
        fullScreen={fullScreen}
        fullWidth
        maxWidth="md"
        open={open}
        onClose={closeWithGuard}
        PaperProps={{ className: 'inspection-report-dialog' }}
        aria-labelledby="inspection-report-title"
      >
        <DialogTitle id="inspection-report-title" className="inspection-report-title">
          <Box>
            <Typography variant="h5">Inspection Report</Typography>
            <Typography variant="body2" color="text.secondary">
              {request?.id} · {request?.hospital} · {request?.branch}
            </Typography>
          </Box>
          <IconButton aria-label="Close inspection report" onClick={closeWithGuard}>
            <X />
          </IconButton>
        </DialogTitle>
        <DialogContent dividers className="inspection-report-content">
          {!inspection ? (
            <Box className="inspection-report-empty">
              <FileText size={32} />
              <Typography variant="h6">Inspector report unavailable</Typography>
              <Typography color="text.secondary">
                This report becomes available only after the inspector submits the completed site visit.
              </Typography>
            </Box>
          ) : (
            <>
              <Box className="inspection-report-meta">
                <Chip size="small" label={`Inspector: ${visit.inspector}`} />
                <Chip size="small" label={`Inspection: ${visit.scheduledAt.slice(0, 10)}`} />
                <Chip
                  size="small"
                  color={readOnly ? 'success' : 'info'}
                  label={`Report: ${storedReport?.status || 'Available'}`}
                />
              </Box>

              <section className="inspection-section">
                <Typography variant="h6">1. Owner Selected Subscription</Typography>
                <PlanCard plan={ownerPlan} title="Owner selected subscription" provisional />
              </section>

              <section className="inspection-section">
                <Typography variant="h6">2. SUPER_ADMIN Recommended Subscription</Typography>
                {readOnly ? (
                  <Typography color="text.secondary">
                    {storedReport?.recommendedPlanId
                      ? `Recommended: ${plans.find((plan) => plan.id === storedReport.recommendedPlanId)?.name}`
                      : 'Keep Owner Selected Subscription'}
                  </Typography>
                ) : (
                  <>
                    <FormControlLabel
                      control={
                        <Checkbox
                          checked={recommendDifferent}
                          onChange={(event) => {
                            setRecommendDifferent(event.target.checked);
                          }}
                        />
                      }
                      label="Recommend a different subscription"
                    />
                    {!recommendDifferent ? (
                      <Typography color="text.secondary">Keep Owner Selected Subscription</Typography>
                    ) : (
                      <Box className="inspection-recommendation-form">
                        <TextField
                          select
                          fullWidth
                          label="Select Recommended Subscription"
                          value={recommendedPlanId}
                          onChange={(event) => setRecommendedPlanId(event.target.value)}
                        >
                          {plans
                            .filter((plan) => plan.id !== ownerPlan.id)
                            .map((plan) => (
                              <MenuItem key={plan.id} value={plan.id}>
                                {plan.name}
                              </MenuItem>
                            ))}
                        </TextField>
                        <TextField
                          required
                          fullWidth
                          multiline
                          minRows={3}
                          label="Recommendation Reason"
                          value={recommendationReason}
                          onChange={(event) => setRecommendationReason(event.target.value)}
                        />
                      </Box>
                    )}
                  </>
                )}
                {recommendedPlan && (
                  <Box className="inspection-plan-comparison-cards">
                    <PlanCard plan={ownerPlan} title="Old plan" />
                    <PlanCard plan={recommendedPlan} title="New recommended plan" />
                  </Box>
                )}
                {readOnly && storedReport?.recommendationReason && (
                  <Typography className="inspection-readonly-note">Reason: {storedReport.recommendationReason}</Typography>
                )}
              </section>

              <section className="inspection-section">
                <Typography variant="h6">3. Site Visit Checklist</Typography>
                <Card className="inspection-checklist-card">
                  {checklist.map(([item, result], index) => (
                    <Box className="inspection-checklist-row" key={item}>
                      <Box sx={{ display: 'flex', alignItems: 'center', gap: 1 }}>
                        <Checkbox
                          checked={result === 'VERIFIED'}
                          color={result === 'VERIFIED' ? 'success' : 'default'}
                          disableRipple
                          disabled={readOnly}
                          inputProps={{ 'aria-label': `${item}: ${result.replaceAll('_', ' ')}` }}
                          onChange={(event) =>
                            setChecklist((current) =>
                              current.map((entry, entryIndex) =>
                                entryIndex === index
                                  ? [entry[0], event.target.checked ? 'VERIFIED' : 'NOT_VERIFIED']
                                  : entry
                              )
                            )
                          }
                        />
                        <Typography>{item}</Typography>
                      </Box>
                      <Chip
                        size="small"
                        color={result === 'VERIFIED' ? 'success' : result === 'NOT_APPLICABLE' ? 'default' : 'error'}
                        label={result.replaceAll('_', ' ')}
                      />
                    </Box>
                  ))}
                  <Divider />
                  <Typography variant="body2" color="text.secondary">
                    Overall checklist summary: {visit.result.replaceAll('_', ' ')}
                  </Typography>
                </Card>
              </section>

              <section className="inspection-section">
                <Typography variant="h6">4. Site Visit Note</Typography>
                <Card className="inspection-note-card inspection-email-note">
                  <Box className="inspection-email-line">
                    <Typography color="text.secondary">To</Typography>
                    <Typography>{request.hospital} · {request.hospitalId}</Typography>
                  </Box>
                  <Divider />
                  {readOnly ? (
                    <Typography whiteSpace="pre-wrap">
                      {storedReport?.note || 'No site visit note supplied.'}
                    </Typography>
                  ) : (
                    <TextField
                      fullWidth
                      multiline
                      minRows={5}
                      placeholder="Write the site visit note..."
                      value={siteVisitNote}
                      onChange={(event) => setSiteVisitNote(event.target.value)}
                      variant="standard"
                    />
                  )}
                </Card>
              </section>
            </>
          )}
        </DialogContent>
        {inspection && !readOnly && (
          <DialogActions className="inspection-report-actions">
            <Button color="error" onClick={() => setNotInterestedOpen(true)}>
              Not Interested
            </Button>
            <Button variant="contained" onClick={submit}>
              Submit
            </Button>
          </DialogActions>
        )}
      </Dialog>

      <Dialog open={notInterestedOpen} onClose={() => setNotInterestedOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle>Mark request not interested?</DialogTitle>
        <DialogContent>
          <TextField
            required
            fullWidth
            multiline
            minRows={3}
            label="Reason"
            value={notInterestedReason}
            onChange={(event) => setNotInterestedReason(event.target.value)}
            sx={{ mt: 1 }}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setNotInterestedOpen(false)}>Cancel</Button>
          <Button color="error" disabled={!notInterestedReason.trim()} onClick={submitNotInterested}>
            Confirm Not Interested
          </Button>
        </DialogActions>
      </Dialog>

      <Dialog open={discardOpen} onClose={() => setDiscardOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle>Discard unsaved changes?</DialogTitle>
        <DialogActions>
          <Button onClick={() => setDiscardOpen(false)}>Keep editing</Button>
          <Button color="error" onClick={() => { setDiscardOpen(false); onClose(); }}>
            Discard
          </Button>
        </DialogActions>
      </Dialog>
    </>
  );
}

export { InspectionReportDialog };
