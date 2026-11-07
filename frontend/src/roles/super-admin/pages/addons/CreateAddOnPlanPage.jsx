import { useState } from 'react';
import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Grid from '@mui/material/Grid';
import Stack from '@mui/material/Stack';
import Radio from '@mui/material/Radio';
import Button from '@mui/material/Button';
import Switch from '@mui/material/Switch';
import Divider from '@mui/material/Divider';
import MenuItem from '@mui/material/MenuItem';
import { useNavigate } from 'react-router-dom';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import RadioGroup from '@mui/material/RadioGroup';
import { apiFetch } from 'src/services/apiClient';
import { DashboardContent } from 'src/layouts/dashboard';
import FormControlLabel from '@mui/material/FormControlLabel';

const Field = ({ children }) => <Grid size={{ xs: 12, md: 6 }}>{children}</Grid>;
const Title = ({ children }) => <Typography variant="h6">{children}</Typography>;

function CreateAddOnPlanPage() {
  const navigate = useNavigate();
  const [pricingType, setPricingType] = useState('RECURRING');
  const [status, setStatus] = useState('ACTIVE');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState('');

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
      const response = await apiFetch('/api/v1/add-ons', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          companyId: companyBody.data.id,
          name: document.querySelector('input[name="addonName"]')?.value || '',
          category: document.querySelector('select[name="category"]')?.value || 'Visits',
          entitlement: document.querySelector('input[name="entitlement"]')?.value || '',
          planCategory: document.querySelector('select[name="planCategory"]')?.value || 'STANDARD',
          description: document.querySelector('textarea[name="description"]')?.value || null,
          pricingType,
          customDurationMonths: pricingType === 'CUSTOM' ? Number(document.querySelector('input[name="customDurationMonths"]')?.value || 1) : null,
          setupFee: document.querySelector('input[name="setupFee"]')?.value ? Number(document.querySelector('input[name="setupFee"]')?.value) : null,
          discountPercent: document.querySelector('input[name="discountPercent"]')?.value ? Number(document.querySelector('input[name="discountPercent"]')?.value) : null,
          taxPercent: document.querySelector('input[name="taxPercent"]')?.value ? Number(document.querySelector('input[name="taxPercent"]')?.value) : null,
          entitlementQuantity: document.querySelector('input[name="entitlementQuantity"]')?.value ? Number(document.querySelector('input[name="entitlementQuantity"]')?.value) : null,
          entitlementUnit: document.querySelector('select[name="entitlementUnit"]')?.value || null,
          price: Number(document.querySelector('input[name="price"]')?.value || 0),
          billing: pricingType,
          status,
          eligiblePlanCodes: [],
        }),
      });
      const body = await response.json();
      if (!response.ok) throw new Error(body.message || 'Unable to create add-on.');
      navigate('/super-admin/plans/add-ons');
    } catch (saveError) {
      setError(saveError.message || 'Unable to create add-on.');
      setIsSubmitting(false);
    }
  };

  return (
    <DashboardContent maxWidth="md">
      <Box sx={{ mb: 5 }}>
        <Typography variant="h4">Create Add-on Plan</Typography>
      </Box>

      {error && <Box sx={{ mb: 2 }}><Typography color="error">{error}</Typography></Box>}

      <Card component="form" onSubmit={save} sx={{ p: 3 }}>
        <Stack spacing={3}>
          <Box>
            <Title>1. Basic Information</Title>
            <Grid container spacing={2} sx={{ mt: 1 }}>
              <Field>
                <TextField fullWidth required label="Add-on Name" name="addonName" />
              </Field>
              <Field>
                <TextField select fullWidth required label="Category" name="category" defaultValue="Visits">
                  <MenuItem value="" disabled>
                    Select category
                  </MenuItem>
                  <MenuItem value="VISITS">Visits</MenuItem>
                  <MenuItem value="USERS">Users</MenuItem>
                  <MenuItem value="STORAGE">Storage</MenuItem>
                  <MenuItem value="MODULE">Module</MenuItem>
                </TextField>
              </Field>
              <Field>
                <TextField
                  fullWidth
                  multiline
                  minRows={3}
                  label="Description"
                  name="description"
                  sx={{ mt: 1 }}
                />
              </Field>
            </Grid>
          </Box>
          <Divider />
          <Box>
            <Title>2. Pricing</Title>
            <Grid container spacing={2} sx={{ mt: 1 }}>
              <Field>
                <TextField fullWidth required type="number" label="Price" inputProps={{ min: 0 }} name="price" />
              </Field>
              <Field>
                <TextField select fullWidth required label="Currency" name="currency" defaultValue="INR">
                  <MenuItem value="INR">INR (₹)</MenuItem>
                  <MenuItem value="USD">USD ($)</MenuItem>
                </TextField>
              </Field>
              <Grid size={{ xs: 12 }}>
                <RadioGroup
                  row
                  value={pricingType}
                  onChange={(event) => setPricingType(event.target.value)}
                >
                  <FormControlLabel value="ONE_TIME" control={<Radio />} label="One-time" />
                  <FormControlLabel value="RECURRING" control={<Radio />} label="Recurring" />
                </RadioGroup>
              </Grid>
              {pricingType === 'RECURRING' && (
                <>
                  <Field>
                    <TextField select fullWidth label="Billing Cycle" name="billingCycle" defaultValue="MONTHLY">
                      <MenuItem value="MONTHLY">Monthly</MenuItem>
                      <MenuItem value="YEARLY">Yearly</MenuItem>
                      <MenuItem value="CUSTOM">Custom</MenuItem>
                    </TextField>
                  </Field>
                  <Field>
                    <TextField
                      fullWidth
                      type="number"
                      label="Custom Duration (Months)"
                      name="customDurationMonths"
                      inputProps={{ min: 1 }}
                    />
                  </Field>
                </>
              )}
            </Grid>
          </Box>
          <Divider />
          <Box>
            <Title>3. Limits</Title>
            <Grid container spacing={2} sx={{ mt: 1 }}>
              <Field>
                <TextField fullWidth type="number" label="Extra Visits" name="extraVisits" inputProps={{ min: 0 }} />
              </Field>
              <Field>
                <TextField fullWidth type="number" label="Extra Users" name="extraUsers" inputProps={{ min: 0 }} />
              </Field>
              <Field>
                <TextField
                  fullWidth
                  type="number"
                  label="Extra Storage (GB)"
                  name="extraStorage"
                  inputProps={{ min: 0 }}
                />
              </Field>
              <Field>
                <TextField
                  fullWidth
                  type="number"
                  label="Warning Threshold (%)"
                  name="warningThreshold"
                  inputProps={{ min: 0, max: 100 }}
                />
              </Field>
            </Grid>
          </Box>
          <Divider />
          <Box>
            <Title>4. Eligibility</Title>
            <Grid container spacing={2} sx={{ mt: 1 }}>
              <Field>
                <TextField fullWidth label="Extra Modules" name="extraModules" placeholder="OPD, Billing" />
              </Field>
              <Field>
                <TextField
                  fullWidth
                  label="Applicable Base Plans"
                  name="applicableBasePlans"
                  placeholder="Basic, Professional"
                />
              </Field>
              <Field>
                <TextField select fullWidth label="Reset Policy" name="resetPolicy" defaultValue="BILLING_CYCLE">
                  <MenuItem value="BILLING_CYCLE">Each billing cycle</MenuItem>
                  <MenuItem value="NEVER">Never</MenuItem>
                </TextField>
              </Field>
              <Field>
                <TextField select fullWidth label="Start Policy" name="startPolicy" defaultValue="IMMEDIATE">
                  <MenuItem value="IMMEDIATE">Immediate</MenuItem>
                  <MenuItem value="NEXT_CYCLE">Next billing cycle</MenuItem>
                </TextField>
              </Field>
              <Field>
                <TextField fullWidth type="number" label="Min Quantity" name="minQuantity" inputProps={{ min: 1 }} />
              </Field>
              <Field>
                <TextField fullWidth type="number" label="Max Quantity" name="maxQuantity" inputProps={{ min: 1 }} />
              </Field>
            </Grid>
          </Box>
          <Divider />
          <Box>
            <Title>5. Validity & Status</Title>
            <Stack spacing={1} sx={{ mt: 1 }}>
              <FormControlLabel control={<Switch />} label="Stackable" />
              <FormControlLabel control={<Switch />} label="Carry Forward" />
              <FormControlLabel control={<Switch />} label="Auto Renewal" />
              <RadioGroup row value={status} onChange={(event) => setStatus(event.target.value)}>
                <FormControlLabel value="ACTIVE" control={<Radio />} label="Active" />
                <FormControlLabel value="INACTIVE" control={<Radio />} label="Inactive" />
                <FormControlLabel value="DRAFT" control={<Radio />} label="Draft" />
              </RadioGroup>
            </Stack>
          </Box>
          <Divider />
          <Box>
            <Title>6. Description</Title>
            <TextField fullWidth multiline minRows={4} label="Description" sx={{ mt: 1 }} />
          </Box>
          <Stack direction="row" justifyContent="flex-end" spacing={1}>
            <Button color="inherit" onClick={() => navigate('/super-admin/add-on-plans')}>
              Cancel
            </Button>
            <Button type="submit" variant="contained" disabled={isSubmitting}>
              {isSubmitting ? 'Creating…' : 'Create Add-on Plan'}
            </Button>
          </Stack>
        </Stack>
      </Card>
    </DashboardContent>
  );
}

export { CreateAddOnPlanPage };
