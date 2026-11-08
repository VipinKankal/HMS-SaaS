import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Grid from '@mui/material/Grid';
import Step from '@mui/material/Step';
import Alert from '@mui/material/Alert';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import Stepper from '@mui/material/Stepper';
import Checkbox from '@mui/material/Checkbox';
import StepLabel from '@mui/material/StepLabel';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import { apiFetch } from 'src/services/apiClient';
import { useMemo, useState, useEffect } from 'react';
import { DashboardContent } from 'src/layouts/dashboard';
import FormControlLabel from '@mui/material/FormControlLabel';
import { useParams, useNavigate, useSearchParams } from 'react-router-dom';

const steps = [
  'Branch Structure',
  'Register Branch',
  'Subscription Selection',
  'Owner Invitation',
  'Preferred Admin Emails',
];
function PlanCard({ plan, selectedPlan, onSelect }) {
  return (
    <Card
      variant="outlined"
      sx={{
        p: 2,
        flex: 1,
        minWidth: 180,
        borderColor: selectedPlan === plan.id ? 'primary.main' : 'divider',
      }}
    >
      <Typography variant="subtitle1">{plan.name}</Typography>
      <Typography variant="h6" sx={{ my: 1 }}>
        {plan.currencyCode || 'INR'} {plan.price}
        <Typography component="span" variant="body2">
          {' '}
          / month
        </Typography>
      </Typography>
      <Typography variant="caption" display="block">
        Visits / Month: 3,000
      </Typography>
      <Typography variant="caption" display="block">
        Max Users: {plan.userLimit ?? 'Not specified'}
      </Typography>
      <Typography variant="caption" display="block">
        Trial Days: {plan.trialDays}
      </Typography>
      <Typography variant="caption" display="block" sx={{ mt: 1 }}>
        OPD Â· IPD Â· Appointments Â· Billing Â· Reports
      </Typography>
      <Button
        fullWidth
        size="small"
        variant={selectedPlan === plan.id ? 'contained' : 'outlined'}
        onClick={() => onSelect(plan.id)}
        sx={{ mt: 2 }}
      >
        {selectedPlan === plan.id ? 'Selected' : 'Select Plan'}
      </Button>
    </Card>
  );
}

function BranchOnboardingPage() {
  const navigate = useNavigate();
  const { branchId } = useParams();
  const [search] = useSearchParams();
  const hospitalId = search.get('hospitalId');
  const [persistedHospital, setPersistedHospital] = useState(null);
  const onboardingHospital = useMemo(() => persistedHospital || null, [persistedHospital]);
  useEffect(() => {
    if (!hospitalId || !/^[0-9a-f-]{36}$/i.test(hospitalId)) return undefined;
    let active = true;
    apiFetch(`/api/v1/organizations/${hospitalId}`).then(async (response) => {
      const body = await response.json().catch(() => ({}));
      if (active && response.ok && body.data) setPersistedHospital({ ...body.data, id: body.data.id, hospitalName: body.data.name, hospitalCode: body.data.code, officialEmail: body.data.email, contactNumber: body.data.phone, address: body.data.addressLine1, pinCode: body.data.postalCode });
    }).catch(() => undefined);
    return () => { active = false; };
  }, [hospitalId]);
  const branch = branchId ? onboardingHospital?.registeredBranches?.find((item) => item.branchId === branchId) || null : null;
  const branchHospitalName = onboardingHospital?.hospitalName || branch?.hospital;
  const [activeStep, setActiveStep] = useState(0);
  const [structure, setStructure] = useState('single');
  const [selectedPlan, setSelectedPlan] = useState('');
  const [planOptions, setPlanOptions] = useState([]);
  const [plansError, setPlansError] = useState('');
  const [ownerEmail, setOwnerEmail] = useState(onboardingHospital?.officialEmail || '');
  const [invitationSent, setInvitationSent] = useState(false);
  const [extraBranches, setExtraBranches] = useState([]);
  const [mainVisitRequired, setMainVisitRequired] = useState(true);
  const [mainSameAddress, setMainSameAddress] = useState(false);
  const [mainHospital, setMainHospital] = useState({
    id: onboardingHospital ? `${onboardingHospital.id}-main` : 'main-branch',
    name: onboardingHospital?.hospitalName || '',
    code: onboardingHospital?.hospitalCode || '',
    contact: onboardingHospital?.contactNumber || '',
    email: onboardingHospital?.officialEmail || '',
    address: onboardingHospital?.address || '',
    city: onboardingHospital?.city || '',
    state: onboardingHospital?.state || '',
    pin: onboardingHospital?.pinCode || '',
    waiverReason: '',
    waiverAuthorized: false,
  });
  const setupIdentity = branch
    ? `${branchHospitalName} Â· ${branch.name} (${branch.code})`
    : onboardingHospital
      ? `${onboardingHospital.hospitalName} Â· ${mainHospital.name} (${mainHospital.code})`
      : null;
  const isSingleBranch = structure === 'single';
  const workflowSteps = steps;
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [submissionError, setSubmissionError] = useState('');

  useEffect(() => {
    let active = true;
    apiFetch('/api/v1/plans?status=ACTIVE&size=100')
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok || !body.success) throw new Error(body.message || 'Unable to load active plans.');
        if (active) setPlanOptions(body.data?.content || []);
      })
      .catch((error) => { if (active) setPlansError(error.message || 'Unable to load active plans.'); });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!ownerEmail && onboardingHospital?.officialEmail) setOwnerEmail(onboardingHospital.officialEmail);
  }, [onboardingHospital, ownerEmail]);

  const goNext = () => {
    if (activeStep === 1 && !validateBranches()) return;
    if (activeStep === 2 && !selectedPlan) {
      setSubmissionError('Select a subscription plan before continuing.');
      return;
    }
    if (activeStep === 3 && !invitationSent) {
      setSubmissionError('Send the owner invitation before continuing.');
      return;
    }
    setSubmissionError('');
    const nextStep = Math.min(activeStep + 1, steps.length - 1);
    setActiveStep(nextStep);
  };
  const sendOwnerInvitation = async () => {
    if (!onboardingHospital || !/^\S+@\S+\.\S+$/.test(ownerEmail)) {
      setSubmissionError('Enter a valid owner email before sending the invitation.');
      return;
    }
    setIsSubmitting(true);
    setSubmissionError('');
    try {
      const response = await apiFetch('/api/v1/invitations', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ organizationId: onboardingHospital.id, email: ownerEmail, roleCode: 'HOSPITAL_OWNER' }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok || !body.success) throw new Error(body.message || 'Unable to send owner invitation.');
      setInvitationSent(true);
    } catch (error) { setSubmissionError(error.message || 'Unable to send owner invitation.'); }
    finally { setIsSubmitting(false); }
  };
  const selectStructure = (nextStructure) => {
    setStructure(nextStructure);
    if (nextStructure === 'single' && extraBranches.length && !window.confirm('Keep additional branch drafts for later? Select Cancel to keep Multiple Branches.')) return;
  };
  const updateMainHospital = (field) => (event) =>
    setMainHospital((current) => ({ ...current, [field]: event.target.value }));
  const setMainAddressFromHospital = (checked) => {
    setMainSameAddress(checked);
    if (checked && onboardingHospital)
      setMainHospital((current) => ({
        ...current,
        address: onboardingHospital.address || '',
        city: onboardingHospital.city || '',
        state: onboardingHospital.state || '',
        pin: onboardingHospital.pinCode || '',
      }));
  };
  const validateBranches = () => {
    const branchEntries = [mainHospital, ...extraBranches];
    const hasInvalidBranch = branchEntries.some((item, index) => {
      const isMain = index === 0;
      const visitRequired = isMain ? mainVisitRequired : item.visitRequired;
      const requiredFields = !item.name || !item.code || !item.contact || !item.email || !/^\S+@\S+\.\S+$/.test(item.email) || !item.address || !item.city || !item.state || !item.pin;
      const waiverRequired = !visitRequired && (!item.waiverReason?.trim() || !item.waiverAuthorized);
      return requiredFields || waiverRequired;
    });
    const codes = branchEntries.map((item) => item.code.trim().toLowerCase()).filter(Boolean);
    if (hasInvalidBranch) {
      setSubmissionError('Complete every branch field and confirm each Site Visit Not Required waiver.');
      return false;
    }
    if (codes.length !== new Set(codes).size) {
      setSubmissionError('Branch codes must be unique within the selected hospital.');
      return false;
    }
    setSubmissionError('');
    return true;
  };
  const submitRegistration = async () => {
    if (isSubmitting) return;
    if (!onboardingHospital) {
      setSubmissionError('Select a registered hospital before submitting branch registration.');
      return;
    }
    if (!validateBranches()) return;
    setIsSubmitting(true);
    try {
      const branchEntries = [mainHospital, ...extraBranches].map((item) => ({
        name: item.name, phone: item.contact, email: item.email, address: item.address,
        city: item.city, state: item.state, pin: item.pin, country: 'India',
        visitRequired: item.visitRequired !== false, waiverReason: item.waiverReason || null,
      }));
      const response = await apiFetch('/api/v1/super-admin/branch-registrations', {
        method: 'POST', headers: { 'Content-Type': 'application/json', 'Idempotency-Key': crypto.randomUUID() },
        body: JSON.stringify({ organizationId: onboardingHospital.id, planId: selectedPlan, branches: branchEntries }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Unable to register branches.');
      const selected = body.data?.branches?.find((item) => item.id === branchId) || body.data?.branches?.[0];
      if (!selected?.id && !selected?.branchId) throw new Error('Branch registration returned no persisted branch.');
      setSubmissionError('');
      navigate(`/super-admin/branch-registration-success/${selected.id || selected.branchId}?hospitalId=${encodeURIComponent(onboardingHospital.id)}`);
    } catch (failure) {
      setSubmissionError(failure.message);
    } finally {
      setIsSubmitting(false);
    }
  };

  if (hospitalId && !onboardingHospital)
    return <DashboardContent maxWidth="lg"><Alert severity="error" action={<Button color="inherit" onClick={() => navigate('/super-admin/hospitals')}>Back to Hospitals</Button>}>The selected hospital could not be found. Return to Hospitals and choose Continue Setup again.</Alert></DashboardContent>;

  return (
    <DashboardContent maxWidth="lg">
      <Box sx={{ mb: 5 }}>
        <Button
          color="inherit"
          onClick={() => navigate('/super-admin/branch-setup')}
          sx={{ mb: 1 }}
        >
          Back to Branch Setup
        </Button>
        <Typography variant="h4">{onboardingHospital || branch ? 'Hospital Onboarding' : 'Register Branch'}</Typography>
        {setupIdentity && (
          <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
            {setupIdentity}
          </Typography>
        )}
        {onboardingHospital && (
          <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 0.5 }}>
            Hospital ID: {onboardingHospital.id}
          </Typography>
        )}
      </Box>

      <Card sx={{ p: 3 }}>
        <Stack spacing={4}>
          <Stepper activeStep={activeStep} alternativeLabel>
            {workflowSteps.map((label) => (
              <Step key={label}>
                <StepLabel>{label}</StepLabel>
              </Step>
            ))}
          </Stepper>

          {activeStep === 0 && (
            <Box>
              <Typography variant="h6">Choose Hospital Branch Structure</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                Select how this hospital will operate. You can continue with one main branch or
                register additional branches.
              </Typography>
              <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mt: 2 }}>
                <Card
                  variant="outlined"
                  onClick={() => selectStructure('single')}
                  sx={{
                    p: 2,
                    flex: 1,
                    cursor: 'pointer',
                    borderColor: structure === 'single' ? 'primary.main' : 'divider',
                  }}
                >
                  <Typography variant="subtitle1">Single Branch</Typography>
                  <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                    One hospital location will be registered and assigned one subscription plan.
                  </Typography>
                  <Typography
                    variant="caption"
                    color={structure === 'single' ? 'primary.main' : 'text.secondary'}
                    sx={{ display: 'block', mt: 2 }}
                  >
                    {structure === 'single' ? 'Selected' : 'Select Single Branch'}
                  </Typography>
                </Card>
                <Card
                  variant="outlined"
                  onClick={() => selectStructure('multiple')}
                  sx={{
                    p: 2,
                    flex: 1,
                    cursor: 'pointer',
                    borderColor: structure === 'multiple' ? 'primary.main' : 'divider',
                  }}
                >
                  <Typography variant="subtitle1">Multiple Branches</Typography>
                  <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                    Register Main Branch and additional branches. Each branch can receive its own
                    subscription plan.
                  </Typography>
                  <Typography
                    variant="caption"
                    color={structure === 'multiple' ? 'primary.main' : 'text.secondary'}
                    sx={{ display: 'block', mt: 2 }}
                  >
                    {structure === 'multiple' ? 'Selected' : 'Select Multiple Branches'}
                  </Typography>
                </Card>
              </Stack>
            </Box>
          )}

          {activeStep === 1 && (
            <Box>
              <Stack direction="row" alignItems="flex-start" justifyContent="space-between" gap={2} flexWrap="wrap">
                <Box>
                  <Typography variant="h6">Register Branch</Typography>
                  <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                    Enter the main branch registration details for the selected hospital.
                  </Typography>
                  <Stack direction="row" spacing={2} flexWrap="wrap" sx={{ mt: 1 }}>
                    <FormControlLabel
                      control={<Checkbox checked={mainSameAddress} onChange={(event) => setMainAddressFromHospital(event.target.checked)} />}
                      label="Same address as registered hospital"
                    />
                    <FormControlLabel
                      control={
                        <Checkbox
                          checked={mainVisitRequired}
                          onChange={(event) => setMainVisitRequired(event.target.checked)}
                        />
                      }
                      label="Site Visit Required"
                    />
                  </Stack>
                </Box>
              </Stack>
              <Grid container spacing={2} sx={{ mt: 0.5 }}>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    fullWidth
                    required
                    label="Branch Name"
                    value={mainHospital.name}
                    onChange={updateMainHospital('name')}
                  />
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField fullWidth required label="Contact Number" value={mainHospital.contact} onChange={updateMainHospital('contact')} />
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    fullWidth
                    required
                    type="email"
                    label="Branch Email"
                    value={mainHospital.email}
                    onChange={updateMainHospital('email')}
                  />
                </Grid>
                <Grid size={{ xs: 12 }}>
                  <TextField
                    fullWidth
                    required
                    label="Branch Address"
                    value={mainHospital.address}
                    onChange={updateMainHospital('address')}
                  />
                </Grid>
                <Grid size={{ xs: 12, md: 4 }}>
                  <TextField fullWidth required label="City" value={mainHospital.city} onChange={updateMainHospital('city')} />
                </Grid>
                <Grid size={{ xs: 12, md: 4 }}>
                  <TextField fullWidth required label="State" value={mainHospital.state} onChange={updateMainHospital('state')} />
                </Grid>
                <Grid size={{ xs: 12, md: 4 }}>
                  <TextField fullWidth required label="PIN Code" value={mainHospital.pin} onChange={updateMainHospital('pin')} />
                </Grid>
              </Grid>
              {!mainVisitRequired && (
                <Stack spacing={1} sx={{ mt: 2 }}>
                  <TextField
                    fullWidth
                    required
                    label="Site Visit waiver justification"
                    value={mainHospital.waiverReason}
                    onChange={updateMainHospital('waiverReason')}
                  />
                  <FormControlLabel
                    control={<Checkbox checked={mainHospital.waiverAuthorized} onChange={(event) => setMainHospital((current) => ({ ...current, waiverAuthorized: event.target.checked }))} />}
                    label="I confirm this Site Visit Not Required decision is authorized."
                  />
                </Stack>
              )}
              {extraBranches.map((extraBranch, index) => (
                <Card key={extraBranch.id} variant="outlined" sx={{ p: 2, mt: 2 }}>
                  <Stack direction="row" alignItems="center" justifyContent="space-between">
                    <Box>
                      <Typography variant="subtitle2">Additional Branch {index + 1}</Typography>
                      <Typography variant="caption" color="text.secondary">
                        Separate location details are required for this branch.
                      </Typography>
                    </Box>
                    <Stack direction="row" alignItems="center" spacing={1}>
                      <FormControlLabel
                        control={<Checkbox checked={!!extraBranch.sameAddress} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? {
                          ...item,
                          sameAddress: event.target.checked,
                          ...(event.target.checked && onboardingHospital ? {
                            address: onboardingHospital.address || '', city: onboardingHospital.city || '', state: onboardingHospital.state || '', pin: onboardingHospital.pinCode || '',
                          } : {}),
                        } : item))} />}
                        label="Same address"
                      />
                      <FormControlLabel control={<Checkbox checked={extraBranch.visitRequired ?? true} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? { ...item, visitRequired: event.target.checked } : item))} />} label="Site Visit Required" />
                      <Button
                        type="button"
                        color="error"
                        size="small"
                        onClick={() =>
                          setExtraBranches((currentBranches) =>
                            currentBranches.filter((item) => item.id !== extraBranch.id)
                          )
                        }
                      >
                        Remove
                      </Button>
                    </Stack>
                  </Stack>
                  <Grid container spacing={2} sx={{ mt: 0.5 }}>
                    <Grid size={{ xs: 12, md: 6 }}>
                      <TextField fullWidth required label="Branch Name" value={extraBranch.name || ''} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? { ...item, name: event.target.value } : item))} />
                    </Grid>
                    <Grid size={{ xs: 12, md: 6 }}>
                      <TextField fullWidth required label="Contact Number" value={extraBranch.contact || ''} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? { ...item, contact: event.target.value } : item))} />
                    </Grid>
                    <Grid size={{ xs: 12, md: 6 }}>
                      <TextField fullWidth required type="email" label="Branch Email" value={extraBranch.email || ''} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? { ...item, email: event.target.value } : item))} />
                    </Grid>
                    <Grid size={{ xs: 12 }}>
                      <TextField fullWidth required label="Branch Address" value={extraBranch.address || ''} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? { ...item, address: event.target.value } : item))} />
                    </Grid>
                    <Grid size={{ xs: 12, md: 4 }}>
                      <TextField fullWidth required label="City" value={extraBranch.city || ''} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? { ...item, city: event.target.value } : item))} />
                    </Grid>
                    <Grid size={{ xs: 12, md: 4 }}>
                      <TextField fullWidth required label="State" value={extraBranch.state || ''} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? { ...item, state: event.target.value } : item))} />
                    </Grid>
                    <Grid size={{ xs: 12, md: 4 }}>
                      <TextField fullWidth required label="PIN Code" value={extraBranch.pin || ''} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? { ...item, pin: event.target.value } : item))} />
                    </Grid>
                  </Grid>
                  {!extraBranch.visitRequired && (
                    <Stack spacing={1} sx={{ mt: 2 }}>
                      <TextField fullWidth required label="Site Visit waiver justification" value={extraBranch.waiverReason || ''} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? { ...item, waiverReason: event.target.value } : item))} />
                      <FormControlLabel control={<Checkbox checked={!!extraBranch.waiverAuthorized} onChange={(event) => setExtraBranches((current) => current.map((item) => item.id === extraBranch.id ? { ...item, waiverAuthorized: event.target.checked } : item))} />} label="I confirm this Site Visit Not Required decision is authorized." />
                    </Stack>
                  )}
                </Card>
              ))}
              {structure === 'multiple' && (
                <Button
                  type="button"
                  variant="outlined"
                  onClick={() =>
                    setExtraBranches((currentBranches) => [
                      ...currentBranches,
                      { id: crypto.randomUUID(), name: '', code: '', contact: '', email: '', address: '', city: '', state: '', pin: '', sameAddress: false, visitRequired: true, waiverReason: '', waiverAuthorized: false, plan: '' },
                    ])
                  }
                  sx={{ mt: 2 }}
                >
                  Add Another Branch
                </Button>
              )}
            </Box>
          )}

          {activeStep === 2 && (
            <Box>
              <Typography variant="h6">
                {isSingleBranch ? 'Hospital' : 'Branch-wise'} Subscription Selection
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                Select a plan for {branch?.name || (isSingleBranch ? 'the hospital' : 'the main branch')}.
              </Typography>
              <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mt: 2 }}>
                {planOptions.map((plan) => (
                  <PlanCard
                    key={plan.id}
                    plan={plan}
                    selectedPlan={selectedPlan}
                    onSelect={setSelectedPlan}
                  />
                ))}
              </Stack>
              {plansError && <Alert severity="error" sx={{ mt: 2 }}>{plansError}</Alert>}
              {!plansError && planOptions.length === 0 && <Alert severity="info" sx={{ mt: 2 }}>No active plans are available for this registration.</Alert>}
              <Card variant="outlined" sx={{ p: 2, mt: 2, borderStyle: 'dashed' }}>
                <Typography variant="subtitle2">Custom Customer Plan</Typography>
                <Typography variant="body2" color="text.secondary">
                  Custom pricing, duration, limits and modules can be configured here.
                </Typography>
                <Button type="button" size="small" sx={{ mt: 1 }}>
                  Create Custom Plan
                </Button>
              </Card>
            </Box>
          )}

          {activeStep === 3 && (
            <Box>
              <Typography variant="h6">Hospital Owner Invitation</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                Confirm the owner email before sending the secure invitation.
              </Typography>
              <TextField
                fullWidth
                required
                type="email"
                label="Owner Email"
                value={ownerEmail}
                onChange={(event) => setOwnerEmail(event.target.value)}
                disabled={isSubmitting || invitationSent}
                sx={{ mt: 2 }}
              />
              <Button variant="contained" disabled={isSubmitting || invitationSent} onClick={sendOwnerInvitation} sx={{ mt: 2 }}>
                {invitationSent ? 'Invitation sent' : 'Send owner invitation'}
              </Button>
              {invitationSent && <Alert severity="success" sx={{ mt: 2 }}>Owner invitation sent successfully.</Alert>}
            </Box>
          )}

          {activeStep === 4 && (
            <Box>
              <Typography variant="h6">Hospital Admin Setup</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                Hospital Admin access is provisioned after the owner completes activation. This
                registration does not collect or store an admin email without an authorized
                backend invitation workflow.
              </Typography>
              <Alert severity="info" sx={{ mt: 2 }}>
                Submit the branch registration to continue. The owner invitation has already
                been sent in the previous step.
              </Alert>
            </Box>
          )}

          {submissionError && <Alert severity="error">{submissionError}</Alert>}

          <Stack direction="row" justifyContent="flex-end" spacing={1}>
            {activeStep > 0 && <Button onClick={() => { const previous = activeStep - 1; setActiveStep(previous); }}>Back</Button>}
            {activeStep < steps.length - 1 ? (
              <Button variant="contained" onClick={goNext}>
                {activeStep === 1 ? 'Continue to Subscription' : activeStep === 2 ? 'Continue to Owner Invitation' : 'Next'}
              </Button>
            ) : (
              <Button variant="contained" disabled={isSubmitting} onClick={submitRegistration}>{isSubmitting ? 'Submittingâ€¦' : 'Submit'}</Button>
            )}
          </Stack>
        </Stack>
      </Card>
    </DashboardContent>
  );
}

export { BranchOnboardingPage };
