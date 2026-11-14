import { Plus } from 'lucide-react';
import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Grid from '@mui/material/Grid';
import Step from '@mui/material/Step';
import Alert from '@mui/material/Alert';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import Divider from '@mui/material/Divider';
import Stepper from '@mui/material/Stepper';
import Checkbox from '@mui/material/Checkbox';
import MenuItem from '@mui/material/MenuItem';
import StepLabel from '@mui/material/StepLabel';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import { apiFetch } from 'src/services/apiClient';
import DialogTitle from '@mui/material/DialogTitle';
import { useMemo, useState, useEffect } from 'react';
import DialogContent from '@mui/material/DialogContent';
import DialogActions from '@mui/material/DialogActions';
import { DashboardContent } from 'src/layouts/dashboard';
import FormControlLabel from '@mui/material/FormControlLabel';
import { useParams, useNavigate, useSearchParams } from 'react-router-dom';
import { BranchSetupResume } from 'src/components/branch-setup/BranchSetupResume';


const steps = [
  'Branch Structure',
  'Register Branch',
  'Subscription Selection',
  'Owner Invitation',
  'Branch Setup Completed',
];

const defaultPlanModules = ['OPD', 'IPD', 'Appointments', 'Billing', 'Laboratory', 'Radiology', 'Reports'];

function buildBranchRegistrationRequest(
  organizationId,
  planId,
  mainHospital,
  extraBranches,
  mainVisitRequired
) {
  const branches = [mainHospital, ...extraBranches].map((item, index) => ({
    name: item.name,
    phone: item.contact,
    email: item.email,
    address: item.address,
    city: item.city,
    state: item.state,
    pin: item.pin,
    country: 'India',
    mainBranch: index === 0,
    visitRequired: index === 0 ? mainVisitRequired : item.visitRequired !== false,
    waiverReason: item.waiverReason || null,
  }));

  return { organizationId, planId, branches };
}

function PlanCard({ plan, selectedPlan, onSelect }) {
  return (
    <Card
      variant="outlined"
      sx={{
        p: 2,
        flex: '1 1 220px',
        minWidth: 220,
        borderColor: selectedPlan === plan.id ? 'primary.main' : 'divider',
        backgroundColor: selectedPlan === plan.id ? 'action.selected' : 'background.paper',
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

function CustomPlanDialog({ hospitalName, open, onClose, onCreated }) {
  const defaultPlanName = hospitalName ? `${hospitalName} Custom Plan` : 'Custom Plan';
  const [billingCycle, setBillingCycle] = useState('MONTHLY');
  const [modules, setModules] = useState(defaultPlanModules);
  const [newModule, setNewModule] = useState('');
  const [planName, setPlanName] = useState(defaultPlanName);
  const currency = 'INR';
  const [monthlyPrice, setMonthlyPrice] = useState('');
  const [visitsPerMonth, setVisitsPerMonth] = useState('');
  const [maxUsers, setMaxUsers] = useState('');
  const [trialDays, setTrialDays] = useState('');
  const [storageLimitGb, setStorageLimitGb] = useState('1');
  const [setupFee, setSetupFee] = useState('0');
  const [discountPercent, setDiscountPercent] = useState('0');
  const [taxPercent, setTaxPercent] = useState('0');
  const [gracePeriodDays, setGracePeriodDays] = useState('0');
  const [isSaving, setIsSaving] = useState(false);
  const [error, setError] = useState('');

  const addModule = () => {
    const moduleName = newModule.trim();
    if (moduleName && !modules.includes(moduleName)) setModules((current) => [...current, moduleName]);
    setNewModule('');
  };

  const toggleModule = (moduleName) => {
    setModules((current) => current.includes(moduleName)
      ? current.filter((item) => item !== moduleName)
      : [...current, moduleName]);
  };

  const save = async (event) => {
    event.preventDefault();
    setError('');
    setIsSaving(true);
    try {
      const form = new FormData(event.currentTarget);
      const customYears = Number(form.get('customYears') || 0);
      const customMonths = Number(form.get('customMonths') || 0);
      const durationMonths = billingCycle === 'CUSTOM'
        ? Math.max(1, customYears * 12 + customMonths)
        : billingCycle === 'YEARLY' ? 12 : billingCycle === 'QUARTERLY' ? 3 : 1;
      const response = await apiFetch('/api/v1/plans', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          name: form.get('planName')?.toString().trim() || '',
          code: form.get('planCode')?.toString().trim() || '',
          description: form.get('description')?.toString().trim() || null,
          billingCycle,
          durationMonths,
          price: Number(form.get('monthlyPrice') || 0),
          yearlyPrice: form.get('yearlyPrice') ? Number(form.get('yearlyPrice')) : null,
          currencyCode: 'INR',
          trialDays: Number(form.get('trialDays') || 0),
          monthlyVisitLimit: Number(form.get('visitsPerMonth') || 0),
          userLimit: Number(form.get('maxUsers') || 0),
          storageLimitGb: Number(form.get('storageLimitGb') || 1),
          category: 'CUSTOM',
          setupFee: Number(form.get('setupFee') || 0),
          discountPercent: Number(form.get('discountPercent') || 0),
          taxPercent: Number(form.get('taxPercent') || 0),
          gracePeriodDays: Number(form.get('gracePeriodDays') || 0),
          status: 'ACTIVE',
          modules,
        }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to create custom plan.');
      onCreated();
    } catch (saveError) {
      setError(saveError.message || 'Unable to create custom plan.');
    } finally {
      setIsSaving(false);
    }
  };

  return (
    <Dialog open={open} onClose={isSaving ? undefined : onClose} fullWidth maxWidth="md">
      <DialogTitle>
        <Typography variant="h6">Create Custom Plan</Typography>
        <Typography variant="body2" color="text.secondary">{hospitalName || 'Hospital'}</Typography>
      </DialogTitle>
      <DialogContent dividers>
        {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
        <Box
          component="form"
          id="custom-plan-form"
          onSubmit={save}
          sx={{
            '& .MuiTextField-root .MuiOutlinedInput-root': { minHeight: 40 },
            '& .MuiTextField-root .MuiInputBase-input': { py: 1 },
          }}
        >
          <Grid container spacing={3} alignItems="flex-start">
            <Grid size={{ xs: 12, md: 12 }}>
              <Stack spacing={2.5}>
            <Typography variant="subtitle1">Basic Information</Typography>
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, md: 6 }}><TextField fullWidth required label="Plan Name" name="planName" value={planName} onChange={(event) => setPlanName(event.target.value)} /></Grid>
              <Grid size={{ xs: 12, md: 6 }}><TextField fullWidth label="Plan Code" name="planCode" /></Grid>
              <Grid size={{ xs: 12 }}><TextField fullWidth multiline minRows={3} label="Plan Description" name="description" /></Grid>
            </Grid>
            <Divider />
            <Typography variant="subtitle1">Subscription Pricing</Typography>
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, md: 6 }}><TextField fullWidth required type="number" label="Monthly Price" name="monthlyPrice" value={monthlyPrice} onChange={(event) => setMonthlyPrice(event.target.value)} inputProps={{ min: 0 }} /></Grid>
              <Grid size={{ xs: 12, md: 6 }}><TextField fullWidth type="number" label="Yearly Price" name="yearlyPrice" inputProps={{ min: 0 }} /></Grid>
              <Grid size={{ xs: 12, md: 6 }}><TextField fullWidth label="Currency" name="currency" value="INR" InputProps={{ readOnly: true }} /></Grid>
              <Grid size={{ xs: 12, md: 6 }}><TextField select fullWidth required label="Billing Cycle" name="billingCycle" value={billingCycle} onChange={(event) => setBillingCycle(event.target.value)}><MenuItem value="MONTHLY">Monthly – 1 Month</MenuItem><MenuItem value="QUARTERLY">Quarterly – 3 Months</MenuItem><MenuItem value="YEARLY">Yearly – 12 Months</MenuItem><MenuItem value="CUSTOM">Custom</MenuItem></TextField></Grid>
              {billingCycle === 'CUSTOM' && <><Grid size={{ xs: 12, md: 6 }}><TextField fullWidth type="number" label="Years" name="customYears" inputProps={{ min: 0 }} /></Grid><Grid size={{ xs: 12, md: 6 }}><TextField fullWidth type="number" label="Months" name="customMonths" inputProps={{ min: 0, max: 11 }} /></Grid></>}
            </Grid>
            <Divider />
            <Typography variant="subtitle1">Plan Limits</Typography>
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, md: 4 }}><TextField fullWidth type="number" label="Visits / Month" name="visitsPerMonth" value={visitsPerMonth} onChange={(event) => setVisitsPerMonth(event.target.value)} inputProps={{ min: 0 }} /></Grid>
              <Grid size={{ xs: 12, md: 4 }}><TextField fullWidth type="number" label="Max Users" name="maxUsers" value={maxUsers} onChange={(event) => setMaxUsers(event.target.value)} inputProps={{ min: 0 }} /></Grid>
              <Grid size={{ xs: 12, md: 4 }}><TextField fullWidth type="number" label="Trial Days" name="trialDays" value={trialDays} onChange={(event) => setTrialDays(event.target.value)} inputProps={{ min: 0 }} /></Grid>
              <Grid size={{ xs: 12, md: 4 }}><TextField fullWidth type="number" label="Storage Limit (GB)" name="storageLimitGb" value={storageLimitGb} onChange={(event) => setStorageLimitGb(event.target.value)} inputProps={{ min: 1 }} /></Grid>
              <Grid size={{ xs: 12, md: 4 }}><TextField fullWidth type="number" label="Setup Fee" name="setupFee" value={setupFee} onChange={(event) => setSetupFee(event.target.value)} inputProps={{ min: 0 }} /></Grid>
              <Grid size={{ xs: 12, md: 4 }}><TextField fullWidth type="number" label="Discount (%)" name="discountPercent" value={discountPercent} onChange={(event) => setDiscountPercent(event.target.value)} inputProps={{ min: 0, max: 100 }} /></Grid>
              <Grid size={{ xs: 12, md: 4 }}><TextField fullWidth type="number" label="Tax (%)" name="taxPercent" value={taxPercent} onChange={(event) => setTaxPercent(event.target.value)} inputProps={{ min: 0, max: 100 }} /></Grid>
              <Grid size={{ xs: 12, md: 4 }}><TextField fullWidth type="number" label="Grace Period (Days)" name="gracePeriodDays" value={gracePeriodDays} onChange={(event) => setGracePeriodDays(event.target.value)} inputProps={{ min: 0 }} /></Grid>
            </Grid>
            <Divider />
            <Typography variant="subtitle1">Included Modules</Typography>
            <Stack direction="row" flexWrap="wrap">
              {defaultPlanModules.concat(modules.filter((item) => !defaultPlanModules.includes(item))).map((moduleName) => (
                <FormControlLabel key={moduleName} control={<Checkbox checked={modules.includes(moduleName)} onChange={() => toggleModule(moduleName)} />} label={moduleName} />
              ))}
            </Stack>
            <Stack direction="row" spacing={1} alignItems="flex-start">
              <TextField fullWidth label="Add Module" value={newModule} onChange={(event) => setNewModule(event.target.value)} />
              <Button type="button" variant="outlined" onClick={addModule} sx={{ whiteSpace: 'nowrap', minHeight: 40 }}>Add Module</Button>
            </Stack>
              </Stack>
            </Grid>
            <Grid size={{ xs: 12, md: 5 }} sx={{ display: 'none' }}>
              <Card variant="outlined" sx={{ p: 3, backgroundColor: 'background.default' }}>
                <Typography variant="overline" color="text.secondary">PLAN PREVIEW</Typography>
                <Typography variant="h5" sx={{ mt: 1 }}>{planName || 'Custom Plan'}</Typography>
                <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>{hospitalName || 'Hospital'}</Typography>
                <Typography variant="h4" sx={{ mt: 3 }}>
                  {currency} {monthlyPrice || '0'}
                  <Typography component="span" variant="body2" color="text.secondary"> / {billingCycle.toLowerCase()}</Typography>
                </Typography>
                <Divider sx={{ my: 2 }} />
                <Grid container spacing={2}>
                  <Grid size={{ xs: 6 }}><Typography variant="caption" color="text.secondary">Monthly visits</Typography><Typography variant="subtitle2">{visitsPerMonth || '—'}</Typography></Grid>
                  <Grid size={{ xs: 6 }}><Typography variant="caption" color="text.secondary">Max users</Typography><Typography variant="subtitle2">{maxUsers || '—'}</Typography></Grid>
                  <Grid size={{ xs: 6 }}><Typography variant="caption" color="text.secondary">Trial days</Typography><Typography variant="subtitle2">{trialDays || '0'}</Typography></Grid>
                  <Grid size={{ xs: 6 }}><Typography variant="caption" color="text.secondary">Category</Typography><Typography variant="subtitle2">CUSTOM</Typography></Grid>
                </Grid>
                <Divider sx={{ my: 2 }} />
                <Typography variant="subtitle2">Included modules ({modules.length})</Typography>
                <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>{modules.join(' · ')}</Typography>
              </Card>
            </Grid>
          </Grid>
        </Box>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={isSaving}>Cancel</Button>
        <Button type="submit" form="custom-plan-form" variant="contained" disabled={isSaving}>{isSaving ? 'Creating…' : 'Create Custom Plan'}</Button>
      </DialogActions>
    </Dialog>
  );
}

function InitialBranchOnboardingPage() {
  const navigate = useNavigate();
  const { branchId } = useParams();
  const [search] = useSearchParams();
  const hospitalId = search.get('hospitalId');
  const [persistedHospital, setPersistedHospital] = useState(null);
  const [hospitalLoading, setHospitalLoading] = useState(Boolean(hospitalId));
  const [hospitalLoadError, setHospitalLoadError] = useState('');
  const onboardingHospital = useMemo(() => persistedHospital || null, [persistedHospital]);
  useEffect(() => {
    if (!hospitalId || !/^[0-9a-f-]{36}$/i.test(hospitalId)) {
      setHospitalLoading(false);
      return undefined;
    }
    let active = true;
    apiFetch(`/api/v1/organizations/${hospitalId}`).then(async (response) => {
      const body = await response.json().catch(() => ({}));
      if (!response.ok || !body.data) throw new Error(body.message || 'The selected hospital could not be found.');
      if (active) setPersistedHospital({ ...body.data, id: body.data.id, hospitalName: body.data.name, hospitalCode: body.data.code, officialEmail: body.data.email, contactNumber: body.data.phone, address: body.data.addressLine1, pinCode: body.data.postalCode, ownerName: body.data.ownerName, ownerEmail: body.data.ownerEmail, ownerMobile: body.data.ownerMobile });
    }).catch((failure) => {
      if (active) setHospitalLoadError(failure.message || 'Unable to load the selected hospital.');
    }).finally(() => {
      if (active) setHospitalLoading(false);
    });
    return () => { active = false; };
  }, [hospitalId]);
  const branch = branchId ? onboardingHospital?.registeredBranches?.find((item) => item.branchId === branchId) || null : null;
  const branchHospitalName = onboardingHospital?.hospitalName || branch?.hospital;
  const [activeStep, setActiveStep] = useState(0);
  const [structure, setStructure] = useState('single');
  const [selectedPlan, setSelectedPlan] = useState('');
  const [planOptions, setPlanOptions] = useState([]);
  const [plansError, setPlansError] = useState('');
  const [plansLoading, setPlansLoading] = useState(false);
  const [planLoadAttempt, setPlanLoadAttempt] = useState(0);
  const [customPlanOpen, setCustomPlanOpen] = useState(false);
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
    const loadPlans = async () => {
      setPlansLoading(true);
      setPlansError('');
      try {
        const response = await apiFetch('/api/v1/plans?status=ACTIVE&size=100');
        const body = await response.json().catch(() => ({}));
        if (!response.ok || !body.success) {
          throw new Error(body.message || 'Unable to load active plans.');
        }
        if (active) setPlanOptions(body.data?.content || []);
      } catch (error) {
        if (active) setPlansError(error.message || 'Unable to load active plans.');
      } finally {
        if (active) setPlansLoading(false);
      }
    };

    loadPlans();
    return () => {
      active = false;
    };
  }, [planLoadAttempt]);

  useEffect(() => {
    if (!onboardingHospital) return;
    setMainHospital((current) => ({
      ...current,
      name: current.name || onboardingHospital.hospitalName || '',
      code: current.code || onboardingHospital.hospitalCode || '',
      contact: current.contact || onboardingHospital.contactNumber || '',
      email: current.email || onboardingHospital.officialEmail || '',
      address: current.address || onboardingHospital.address || '',
      city: current.city || onboardingHospital.city || '',
      state: current.state || onboardingHospital.state || '',
      pin: current.pin || onboardingHospital.pinCode || '',
    }));
  }, [onboardingHospital]);

  const goNext = () => {
    if (activeStep === 1 && !validateBranches()) return;
    if (activeStep === 2 && !selectedPlan) {
      setSubmissionError('Select a subscription plan before continuing.');
      return;
    }
    setSubmissionError('');
    const nextStep = Math.min(activeStep + 1, steps.length - 1);
    setActiveStep(nextStep);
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
      const requiredFields = !item.name || !item.contact || !item.email || !/^\S+@\S+\.\S+$/.test(item.email) || !item.address || !item.city || !item.state || !item.pin;
      const waiverRequired = !visitRequired && (!item.waiverReason?.trim() || !item.waiverAuthorized);
      return requiredFields || waiverRequired;
    });
    if (hasInvalidBranch) {
      setSubmissionError('Complete every branch field and confirm each Site Visit Not Required waiver.');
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
      const response = await apiFetch('/api/v1/super-admin/branch-registrations', {
        method: 'POST', headers: { 'Content-Type': 'application/json', 'Idempotency-Key': crypto.randomUUID() },
        body: JSON.stringify(buildBranchRegistrationRequest(
          onboardingHospital.id,
          selectedPlan,
          mainHospital,
          extraBranches,
          mainVisitRequired
        )),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Unable to register branches.');
      const selected = body.data?.branches?.find((item) => item.id === branchId) || body.data?.branches?.[0];
      if (!selected?.id && !selected?.branchId) throw new Error('Branch registration returned no persisted branch.');
      setSubmissionError('');
      navigate(`/super-admin/hospitals/${onboardingHospital.id}?branchSetup=${encodeURIComponent(selected.id || selected.branchId)}`);
    } catch (failure) {
      setSubmissionError(failure.message);
    } finally {
      setIsSubmitting(false);
    }
  };

  if (hospitalLoading)
    return <DashboardContent maxWidth="lg"><Typography>Loading hospital...</Typography></DashboardContent>;

  if (hospitalId && (hospitalLoadError || !onboardingHospital))
    return <DashboardContent maxWidth="lg"><Alert severity="error" action={<Button color="inherit" onClick={() => navigate('/super-admin/hospitals')}>Back to Hospitals</Button>}>{hospitalLoadError || 'The selected hospital could not be found. Return to Hospitals and choose Continue Setup again.'}</Alert></DashboardContent>;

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
              {plansLoading && <Alert severity="info" sx={{ mt: 2 }}>Loading active plans...</Alert>}
              {plansError && (
                <Alert
                  severity="error"
                  action={<Button color="inherit" size="small" onClick={() => setPlanLoadAttempt((attempt) => attempt + 1)}>Retry</Button>}
                  sx={{ mt: 2 }}
                >
                  {plansError}
                </Alert>
              )}
              {!plansLoading && !plansError && planOptions.length === 0 && (
                <Alert severity="info" sx={{ mt: 2 }}>No active plans are available for this registration.</Alert>
              )}
              {!plansLoading && !plansError && planOptions.length > 0 && (
                <>
                  <Typography variant="subtitle2" sx={{ mt: 2, mb: 1 }}>
                    Available Subscriptions
                  </Typography>
                  <Stack direction="row" flexWrap="wrap" useFlexGap spacing={2}>
                  {planOptions.map((plan) => (
                    <PlanCard
                      key={plan.id}
                      plan={plan}
                      selectedPlan={selectedPlan}
                      onSelect={setSelectedPlan}
                    />
                  ))}
                    <Card
                      variant="outlined"
                      sx={{
                        p: 2,
                        flex: '1 1 220px',
                        minWidth: 220,
                        minHeight: 238,
                        borderStyle: 'dashed',
                        display: 'flex',
                        flexDirection: 'column',
                        alignItems: 'center',
                        justifyContent: 'center',
                        textAlign: 'center',
                      }}
                    >
                      <Plus size={28} aria-hidden="true" />
                      <Typography variant="subtitle1" sx={{ mt: 1 }}>
                        Custom Plan
                      </Typography>
                      <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                        Configure custom pricing, duration, limits and modules.
                      </Typography>
                      <Button type="button" size="small" sx={{ mt: 1 }} onClick={() => setCustomPlanOpen(true)}>
                        Create Custom Plan
                      </Button>
                    </Card>
                  </Stack>
                </>
              )}
              {!plansLoading && !plansError && planOptions.length === 0 && (
                <Card
                  variant="outlined"
                  sx={{
                    p: 2,
                    mt: 2,
                    borderStyle: 'dashed',
                    display: 'flex',
                    alignItems: 'center',
                    gap: 1.5,
                  }}
                >
                  <Plus size={24} aria-hidden="true" />
                  <Box sx={{ flex: 1 }}>
                    <Typography variant="subtitle2">Custom Plan</Typography>
                    <Typography variant="body2" color="text.secondary">
                      Configure custom pricing, duration, limits and modules.
                    </Typography>
                  </Box>
                  <Button type="button" size="small" onClick={() => setCustomPlanOpen(true)}>
                    Create Custom Plan
                  </Button>
                </Card>
              )}
            </Box>
          )}

          <CustomPlanDialog
            hospitalName={onboardingHospital?.hospitalName || branchHospitalName}
            open={customPlanOpen}
            onClose={() => setCustomPlanOpen(false)}
            onCreated={() => {
              setCustomPlanOpen(false);
              setPlanLoadAttempt((attempt) => attempt + 1);
            }}
          />

          {activeStep === 3 && (
            <Box>
              <Typography variant="h6">Hospital Owner Invitation</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                The registered hospital owner receives a secure invitation after branch registration
                is saved. This final submission creates the branches, pending subscriptions, and the
                owner invitation in one backend workflow.
              </Typography>
              <Card variant="outlined" sx={{ mt: 2, p: 2 }}>
                <Typography variant="subtitle1">Hospital Owner Details</Typography>
                <Grid container spacing={2} sx={{ mt: 0.5 }}>
                  <Grid size={{ xs: 12, md: 4 }}>
                    <Typography variant="caption" color="text.secondary">Owner name</Typography>
                    <Typography>{onboardingHospital?.ownerName || 'Not available'}</Typography>
                  </Grid>
                  <Grid size={{ xs: 12, md: 4 }}>
                    <Typography variant="caption" color="text.secondary">Owner email</Typography>
                    <Typography>{onboardingHospital?.ownerEmail || 'Not available'}</Typography>
                  </Grid>
                  <Grid size={{ xs: 12, md: 4 }}>
                    <Typography variant="caption" color="text.secondary">Owner mobile</Typography>
                    <Typography>{onboardingHospital?.ownerMobile || 'Not available'}</Typography>
                  </Grid>
                </Grid>
              </Card>
              <Alert severity="info" sx={{ mt: 2 }}>
                To change the owner email, update the hospital registration before submitting this
                branch workflow.
              </Alert>
            </Box>
          )}

          {submissionError && <Alert severity="error">{submissionError}</Alert>}

          {activeStep < 4 && <Stack direction="row" justifyContent="flex-end" spacing={1}>
            {activeStep > 0 && <Button onClick={() => { const previous = activeStep - 1; setActiveStep(previous); }}>Back</Button>}
            {activeStep < 3 ? (
              <Button variant="contained" onClick={goNext}>
                {activeStep === 1 ? 'Continue to Subscription' : activeStep === 2 ? 'Continue to Owner Invitation' : 'Next'}
              </Button>
            ) : (
              <Button variant="contained" disabled={isSubmitting} onClick={submitRegistration}>{isSubmitting ? 'Submittingâ€¦' : 'Submit'}</Button>
            )}
          </Stack>}
        </Stack>
      </Card>
    </DashboardContent>
  );
}

function BranchOnboardingPage() {
  const { branchId } = useParams();
  return branchId ? <DashboardContent><BranchSetupResume branchId={branchId} /></DashboardContent>
    : <InitialBranchOnboardingPage />;
}

export { BranchOnboardingPage, buildBranchRegistrationRequest };
