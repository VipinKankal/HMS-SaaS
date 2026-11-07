import { useState } from 'react';
import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Grid from '@mui/material/Grid';
import Stack from '@mui/material/Stack';
import Radio from '@mui/material/Radio';
import Button from '@mui/material/Button';
import Divider from '@mui/material/Divider';
import MenuItem from '@mui/material/MenuItem';
import Checkbox from '@mui/material/Checkbox';
import { useNavigate } from 'react-router-dom';
import TextField from '@mui/material/TextField';
import FormLabel from '@mui/material/FormLabel';
import Typography from '@mui/material/Typography';
import RadioGroup from '@mui/material/RadioGroup';
import { apiFetch } from 'src/services/apiClient';
import FormControl from '@mui/material/FormControl';
import { DashboardContent } from 'src/layouts/dashboard';
import FormControlLabel from '@mui/material/FormControlLabel';

const defaultModules = [
  'OPD',
  'IPD',
  'Appointments',
  'Billing',
  'Laboratory',
  'Radiology',
  'Reports',
];

function SectionTitle({ children }) {
  return <Typography variant="h6">{children}</Typography>;
}

function CreateSubscriptionPlanPage() {
  const navigate = useNavigate();
  const [billingCycle, setBillingCycle] = useState('MONTHLY');
  const [modules, setModules] = useState(defaultModules);
  const [newModule, setNewModule] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState('');

  const addModule = () => {
    const moduleName = newModule.trim();
    if (moduleName && !modules.includes(moduleName)) {
      setModules([...modules, moduleName]);
    }
    setNewModule('');
  };
  const toggleModule = (moduleName) => {
    setModules(
      modules.includes(moduleName)
        ? modules.filter((item) => item !== moduleName)
        : [...modules, moduleName]
    );
  };

  const save = async (event) => {
    event.preventDefault();
    setError('');
    setIsSubmitting(true);
    try {
      const companyResponse = await apiFetch('/api/v1/companies/current');
      const companyBody = await companyResponse.json();
      if (!companyResponse.ok || !companyBody.data?.id) {
        throw new Error('Current company could not be resolved.');
      }
      const durationMonths = billingCycle === 'CUSTOM' ? 1 : billingCycle === 'YEARLY' ? 12 : 1;
      const response = await apiFetch('/api/v1/plans', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          companyId: companyBody.data.id,
          name: document.querySelector('input[name="planName"]')?.value || '',
          code: document.querySelector('input[name="planCode"]')?.value || '',
          description: document.querySelector('textarea[name="description"]')?.value || null,
          billingCycle,
          durationMonths,
          price: Number(document.querySelector('input[name="monthlyPrice"]')?.value || 0),
          yearlyPrice: document.querySelector('input[name="yearlyPrice"]')?.value ? Number(document.querySelector('input[name="yearlyPrice"]')?.value) : null,
          currencyCode: document.querySelector('select[name="currency"]')?.value || 'INR',
          trialDays: Number(document.querySelector('input[name="trialDays"]')?.value || 0),
          monthlyVisitLimit: Number(document.querySelector('input[name="visitsPerMonth"]')?.value || 0),
          userLimit: Number(document.querySelector('input[name="maxUsers"]')?.value || 0),
          storageLimitGb: 1,
          category: 'STANDARD',
          setupFee: 0,
          discountPercent: 0,
          taxPercent: 0,
          gracePeriodDays: 0,
          status: 'ACTIVE',
          modules,
        }),
      });
      const body = await response.json();
      if (!response.ok) throw new Error(body.message || 'Unable to create plan.');
      navigate('/super-admin/plans');
    } catch (saveError) {
      setError(saveError.message || 'Unable to create plan.');
      setIsSubmitting(false);
    }
  };

  return (
    <DashboardContent maxWidth="md">
      <Box sx={{ mb: 5 }}>
        <Typography variant="h4">Create Subscription Plan</Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
          Create and manage subscription plans
        </Typography>
      </Box>

      {error && <Box sx={{ mb: 2 }}><Typography color="error">{error}</Typography></Box>}

      <Card
        component="form"
        onSubmit={save}
        sx={{ p: 3 }}
      >
        <Stack spacing={4}>
          <Typography variant="h6">Create Subscription Plan</Typography>

          <Box>
            <SectionTitle>1. Basic Information</SectionTitle>
            <Grid container spacing={2} sx={{ mt: 0.5 }}>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField fullWidth required label="Plan Name" name="planName" />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField fullWidth label="Plan Code" name="planCode" />
              </Grid>
            </Grid>
          </Box>

          <Divider />

          <Box>
            <SectionTitle>2. Subscription Pricing</SectionTitle>
            <Grid container spacing={2} sx={{ mt: 0.5 }}>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  required
                  type="number"
                  label="Monthly Price"
                  name="monthlyPrice"
                  inputProps={{ min: 0 }}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  type="number"
                  label="Yearly Price"
                  name="yearlyPrice"
                  inputProps={{ min: 0 }}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField select fullWidth label="Currency" name="currency" defaultValue="INR">
                  <MenuItem value="INR">INR (₹)</MenuItem>
                  <MenuItem value="USD">USD ($)</MenuItem>
                </TextField>
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  select
                  fullWidth
                  required
                  label="Billing Cycle"
                  name="billingCycle"
                  value={billingCycle}
                  onChange={(event) => setBillingCycle(event.target.value)}
                >
                  <MenuItem value="MONTHLY">Monthly – 1 Month</MenuItem>
                  <MenuItem value="QUARTERLY">Quarterly – 3 Months</MenuItem>
                  <MenuItem value="HALF_YEARLY">Half Yearly – 6 Months</MenuItem>
                  <MenuItem value="YEARLY">Yearly – 12 Months</MenuItem>
                  <MenuItem value="CUSTOM">Custom</MenuItem>
                </TextField>
              </Grid>
              {billingCycle === 'CUSTOM' && (
                <>
                  <Grid size={{ xs: 12, md: 6 }}>
                    <TextField
                      fullWidth
                      type="number"
                      label="Years"
                      name="customYears"
                      inputProps={{ min: 0 }}
                    />
                  </Grid>
                  <Grid size={{ xs: 12, md: 6 }}>
                    <TextField
                      fullWidth
                      type="number"
                      label="Months"
                      name="customMonths"
                      inputProps={{ min: 0, max: 11 }}
                    />
                  </Grid>
                </>
              )}
            </Grid>
          </Box>

          <Divider />

          <Box>
            <SectionTitle>3. Plan Limits</SectionTitle>
            <Grid container spacing={2} sx={{ mt: 0.5 }}>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField
                  fullWidth
                  type="number"
                  label="Visits / Month"
                  name="visitsPerMonth"
                  inputProps={{ min: 0 }}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField
                  fullWidth
                  type="number"
                  label="Max Users"
                  name="maxUsers"
                  inputProps={{ min: 0 }}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField
                  fullWidth
                  type="number"
                  label="Trial Days"
                  name="trialDays"
                  inputProps={{ min: 0 }}
                />
              </Grid>
            </Grid>
          </Box>

          <Divider />

          <Box>
            <SectionTitle>4. Included Modules</SectionTitle>
            <Stack direction="row" flexWrap="wrap" sx={{ mt: 1 }}>
              {defaultModules
                .concat(modules.filter((moduleName) => !defaultModules.includes(moduleName)))
                .map((moduleName) => (
                  <FormControlLabel
                    key={moduleName}
                    control={
                      <Checkbox
                        checked={modules.includes(moduleName)}
                        onChange={() => toggleModule(moduleName)}
                      />
                    }
                    label={moduleName}
                  />
                ))}
            </Stack>
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1} sx={{ mt: 1.5 }}>
              <TextField
                fullWidth
                label="Add Module"
                value={newModule}
                onChange={(event) => setNewModule(event.target.value)}
              />
              <Button type="button" variant="outlined" onClick={addModule}>
                Add Module
              </Button>
            </Stack>
          </Box>

          <Divider />

          <Box>
            <FormControl>
              <FormLabel>5. Plan Status</FormLabel>
              <RadioGroup row name="status" defaultValue="ACTIVE">
                <FormControlLabel value="ACTIVE" control={<Radio />} label="Active" />
                <FormControlLabel value="INACTIVE" control={<Radio />} label="Inactive" />
                <FormControlLabel value="DRAFT" control={<Radio />} label="Draft" />
              </RadioGroup>
            </FormControl>
          </Box>

          <Divider />

          <Box>
            <SectionTitle>6. Description</SectionTitle>
            <TextField
              fullWidth
              multiline
              minRows={4}
              label="Plan Description"
              name="description"
              sx={{ mt: 1.5 }}
            />
          </Box>

          <Stack direction="row" justifyContent="flex-end" spacing={1}>
            <Button color="inherit" onClick={() => navigate('/super-admin/plans')}>
              Cancel
            </Button>
            <Button type="submit" variant="contained" disabled={isSubmitting}>
              {isSubmitting ? 'Creating…' : 'Create Subscription Plan'}
            </Button>
          </Stack>
        </Stack>
      </Card>
    </DashboardContent>
  );
}

export { CreateSubscriptionPlanPage };
