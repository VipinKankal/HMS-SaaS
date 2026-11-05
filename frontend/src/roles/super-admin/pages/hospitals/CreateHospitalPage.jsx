import { useState } from 'react';
import { useNavigate } from 'react-router-dom';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Grid from '@mui/material/Grid';
import Step from '@mui/material/Step';
import Alert from '@mui/material/Alert';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import Stepper from '@mui/material/Stepper';
import MenuItem from '@mui/material/MenuItem';
import StepLabel from '@mui/material/StepLabel';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';

import { DashboardContent } from 'src/layouts/dashboard';
import { apiFetch } from 'src/services/apiClient';

import { Iconify } from 'src/components/iconify';

const steps = ['Hospital Information', 'Contact Information', 'Owner Details', 'Registration Successful'];

function SectionTitle({ children }) {
  return <Typography variant="h6">{children}</Typography>;
}

function CreateHospitalPage() {
  const navigate = useNavigate();
  const [activeStep, setActiveStep] = useState(0);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [registration, setRegistration] = useState(null);
  const [error, setError] = useState('');

  return (
    <DashboardContent maxWidth="md">
      <Box sx={{ mb: 5 }}>
        <Button color="inherit" onClick={() => navigate('/super-admin/hospitals')} sx={{ mb: 1 }}>
          Back to Hospitals
        </Button>
        <Typography variant="h4">Register New Hospital</Typography>
        <Typography variant="body2" sx={{ mt: 0.5, color: 'text.secondary' }}>
          Hospital registration · Form preview
        </Typography>
      </Box>

      <Card
        component="form"
        noValidate
        onSubmit={async (event) => {
          event.preventDefault();
          if (isSubmitting) return;
          const formData = Object.fromEntries(new FormData(event.currentTarget).entries());
          setIsSubmitting(true);
          try {
            const response = await apiFetch('/api/v1/super-admin/hospital-registrations', {
              method: 'POST', headers: { 'Content-Type': 'application/json', 'Idempotency-Key': crypto.randomUUID() },
              body: JSON.stringify(formData),
            });
            const body = await response.json().catch(() => ({}));
            if (!response.ok) throw new Error(body.message || 'Unable to register hospital.');
            const record = body.data;
            sessionStorage.setItem('hms-hospital-registration-preview', JSON.stringify(formData));
            setError('');
            setRegistration(record);
            setActiveStep(3);
          } catch (failure) {
            setError(failure.message || 'Unable to register hospital.');
            setIsSubmitting(false);
          }
        }}
        onReset={() => {
          setActiveStep(0);
          setIsSubmitting(false);
          setRegistration(null);
          setError('');
        }}
        sx={{ p: 3 }}
      >
        <Stack spacing={4}>
          <Stepper activeStep={activeStep} alternativeLabel>
            {steps.map((label) => (
              <Step key={label}>
                <StepLabel>{label}</StepLabel>
              </Step>
            ))}
          </Stepper>

          <Box sx={{ display: activeStep === 0 ? 'block' : 'none' }}>
            <SectionTitle>Hospital Information</SectionTitle>
            <Stack spacing={2} sx={{ mt: 1.5 }}>
              <Box sx={{ p: 2, border: '1px dashed', borderColor: 'divider', borderRadius: 1 }}>
                <Typography variant="subtitle2">Hospital Logo (Optional)</Typography>
                <Typography variant="body2" color="text.secondary">
                  Hospital Logo Upload · UI placeholder only — file upload not connected
                </Typography>
              </Box>
              <Grid container spacing={2}>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField fullWidth required label="Hospital Name" name="hospitalName" />
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    select
                    fullWidth
                    required
                    label="Hospital Type"
                    name="hospitalType"
                    defaultValue=""
                  >
                    <MenuItem value="" disabled>
                      Select type
                    </MenuItem>
                    <MenuItem value="GENERAL">General</MenuItem>
                    <MenuItem value="MULTI_SPECIALITY">Multi-speciality</MenuItem>
                    <MenuItem value="SPECIALITY">Speciality</MenuItem>
                  </TextField>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    fullWidth
                    type="number"
                    label="Established Year"
                    name="establishedYear"
                    inputProps={{ min: 1800, max: new Date().getFullYear() }}
                  />
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField fullWidth label="GSTIN (Optional)" name="gstin" />
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField fullWidth label="Registration / License Number" name="licenseNumber" />
                </Grid>
              </Grid>
            </Stack>
          </Box>

          <Box sx={{ display: activeStep === 1 ? 'block' : 'none' }}>
            <SectionTitle>Contact Information</SectionTitle>
            <Grid container spacing={2} sx={{ mt: 1.5 }}>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  required
                  type="email"
                  label="Official Email"
                  name="officialEmail"
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField fullWidth required label="Contact Number" name="contactNumber" />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField fullWidth label="Website (Optional)" name="website" />
              </Grid>
              <Grid size={{ xs: 12 }}>
                <TextField fullWidth required label="Full Address" name="address" />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField fullWidth required label="City" name="city" />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField fullWidth required label="State" name="state" />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField fullWidth required label="PIN Code" name="pinCode" />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField fullWidth label="Country" name="country" defaultValue="India" />
              </Grid>
            </Grid>
          </Box>

          <Box sx={{ display: activeStep === 2 ? 'block' : 'none' }}>
            <SectionTitle>Hospital Owner Details</SectionTitle>
            <Grid container spacing={2} sx={{ mt: 1.5 }}>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField fullWidth required label="Owner Full Name" name="ownerName" />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField fullWidth required type="email" label="Owner Email" name="ownerEmail" />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField fullWidth label="Owner Mobile Number" name="ownerMobile" />
              </Grid>
              <Grid size={{ xs: 12 }}>
                <TextField fullWidth multiline minRows={4} label="Additional Notes" name="notes" />
              </Grid>
            </Grid>
          </Box>

          {activeStep === 3 && registration && (
            <Box sx={{ textAlign: 'center' }}>
              <Iconify icon="solar:check-circle-bold" width={72} sx={{ color: 'success.main' }} />
              <Typography variant="h4" sx={{ mt: 2 }}>Hospital Registration Successful!</Typography>
              <Stack spacing={1} sx={{ mt: 3, textAlign: 'left' }}>
                <Typography><strong>Hospital:</strong> {registration.hospitalName}</Typography>
                <Typography><strong>Hospital ID:</strong> {registration.id}</Typography>
                <Typography><strong>Registration status:</strong> Successful</Typography>
                <Typography><strong>Setup status:</strong> Pending Setup</Typography>
              </Stack>
            </Box>
          )}

          {error && <Alert severity="error">{error}</Alert>}
          {activeStep !== 3 && <Stack direction="row" justifyContent="flex-end" spacing={1}>
            <Button type="reset" color="inherit">
              Reset
            </Button>
            {activeStep > 0 && <Button onClick={() => setActiveStep(activeStep - 1)}>Back</Button>}
            {activeStep < 2 ? (
              <Button variant="contained" onClick={() => setActiveStep(activeStep + 1)}>
                Next
              </Button>
            ) : (
              <Button type="submit" variant="contained" disabled={isSubmitting}>
                {isSubmitting ? 'Submitting…' : 'Submit'}
              </Button>
            )}
          </Stack>
          }
          {activeStep === 3 && registration && (
            <Stack direction="row" justifyContent="center" spacing={1}>
              <Button
                variant="contained"
                onClick={() => navigate(`/super-admin/branch-setup/register?hospitalId=${encodeURIComponent(registration.id)}`)}
              >
                Continue Setup
              </Button>
              <Button variant="outlined" onClick={() => navigate('/super-admin/hospitals')}>Close</Button>
            </Stack>
          )}
          <Typography variant="caption" color="text.secondary">
            Hospital registration is saved. Continue Setup to register the hospital branch,
            select a subscription, and complete the remaining onboarding steps.
          </Typography>
        </Stack>
      </Card>
    </DashboardContent>
  );
}

export { CreateHospitalPage };
