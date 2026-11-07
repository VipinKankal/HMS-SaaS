import { useState, useEffect } from 'react';
import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Grid from '@mui/material/Grid';
import Step from '@mui/material/Step';
import Alert from '@mui/material/Alert';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import Stepper from '@mui/material/Stepper';
import MenuItem from '@mui/material/MenuItem';
import { useLocation } from 'react-router-dom';
import { useParams } from 'react-router-dom';
import StepLabel from '@mui/material/StepLabel';
import TextField from '@mui/material/TextField';
import { Iconify } from 'src/components/iconify';
import Typography from '@mui/material/Typography';
import { apiFetch } from 'src/services/apiClient';
import { DashboardContent } from 'src/layouts/dashboard';
import { useNavigate } from 'react-router-dom';

const steps = ['Hospital Information', 'Contact Information', 'Owner Details', 'Review Changes'];

function SectionTitle({ children }) {
  return <Typography variant="h6">{children}</Typography>;
}

const emailRegex = /^\S+@\S+\.\S+$/;
const pinCodeRegex = /^\d{6}$/;
const phoneRegex = /^\d{10,}$/;
const currentYear = new Date().getFullYear();

const stepFields = {
  0: ['hospitalName', 'hospitalType', 'establishedYear', 'gstin', 'licenseNumber'],
  1: ['officialEmail', 'contactNumber', 'website', 'address', 'city', 'state', 'pinCode', 'country'],
  2: ['ownerName', 'ownerEmail', 'ownerMobile', 'notes'],
};

function validateField(name, value, originalValue) {
  const trimmed = String(value ?? '').trim();
  const origTrimmed = String(originalValue ?? '').trim();
  switch (name) {
    case 'hospitalName':
      return trimmed ? null : 'Hospital Name is required.';
    case 'hospitalType':
      return trimmed ? null : 'Hospital Type is required.';
    case 'establishedYear': {
      const year = Number(value);
      if (!trimmed) return 'Established Year is required.';
      if (!Number.isInteger(year) || year < 1800 || year > currentYear)
        return `Enter a valid year between 1800 and ${currentYear}.`;
      return null;
    }
    case 'gstin':
    case 'licenseNumber':
    case 'website':
    case 'ownerMobile':
    case 'notes':
    case 'country':
      return null;
    case 'officialEmail':
      if (!trimmed) return 'Official Email is required.';
      if (!emailRegex.test(trimmed)) return 'Enter a valid Official Email.';
      if (origTrimmed !== trimmed) return 'Official Email has been modified.';
      return null;
    case 'contactNumber': {
      const digits = String(value ?? '').replace(/\D/g, '');
      if (!digits) return 'Contact Number is required.';
      if (!phoneRegex.test(digits)) return 'Enter a valid Contact Number (at least 10 digits).';
      return null;
    }
    case 'address':
      return trimmed ? null : 'Full Address is required.';
    case 'city':
      return trimmed ? null : 'City is required.';
    case 'state':
      return trimmed ? null : 'State is required.';
    case 'pinCode':
      if (!trimmed) return 'PIN Code is required.';
      if (!pinCodeRegex.test(trimmed)) return 'Enter a valid 6-digit PIN Code.';
      return null;
    case 'ownerName':
      return trimmed ? null : 'Owner Full Name is required.';
    case 'ownerEmail':
      if (!trimmed) return 'Owner Email is required.';
      if (!emailRegex.test(trimmed)) return 'Enter a valid Owner Email.';
      return null;
    default:
      return null;
  }
}

function validateStep(step, formData, originalData) {
  return stepFields[step]
    .map((name) => validateField(name, formData[name], originalData[name]))
    .filter(Boolean);
}

function validateForm(formData, originalData) {
  const errors = [];
  for (const step of Object.keys(stepFields)) {
    errors.push(...validateStep(Number(step), formData, originalData));
  }
  return errors;
}

function CreateHospitalPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { hospitalId } = useParams();
  const isEditMode = Boolean(hospitalId || location.key === 'edit');

  const [activeStep, setActiveStep] = useState(0);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [registration, setRegistration] = useState(null);
  const [error, setError] = useState('');
  const [hospitalData, setHospitalData] = useState(null);
  const [formValues, setFormValues] = useState({
    hospitalName: '',
    hospitalType: '',
    establishedYear: '',
    gstin: '',
    licenseNumber: '',
    officialEmail: '',
    contactNumber: '',
    website: '',
    address: '',
    city: '',
    state: '',
    pinCode: '',
    country: '',
    ownerName: '',
    ownerEmail: '',
    ownerMobile: '',
    notes: '',
  });

  const [previousFormValues, setPreviousFormValues] = useState(null);
  const [modifiedFields, setModifiedFields] = useState({});
  const [showUnsavedWarning, setShowUnsavedWarning] = useState(false);

  const formRef = useRef<HTMLFormElement>(null);

  useEffect(() => {
    if (isEditMode && !hospitalData) {
      apiFetch(`/api/v1/organizations/${hospitalId}`)
        .then(async (response) => {
          const body = await response.json().catch(() => ({}));
          if (response.ok) {
            setHospitalData(body.data || null);
            setFormValues({
              hospitalName: body.data?.name || '',
              hospitalType: body.data?.hospitalType || '',
              establishedYear: body.data?.establishedYear || '',
              gstin: body.data?.gstin || '',
              licenseNumber: body.data?.licenseNumber || '',
              officialEmail: body.data?.officialEmail || '',
              contactNumber: body.data?.contactNumber || '',
              website: body.data?.website || '',
              address: body.data?.address || '',
              city: body.data?.city || '',
              state: body.data?.state || '',
              pinCode: body.data?.pinCode || '',
              country: body.data?.country || 'India',
              ownerName: body.data?.ownerName || '',
              ownerEmail: body.data?.ownerEmail || '',
              ownerMobile: body.data?.ownerMobile || '',
              notes: body.data?.notes || '',
            });
            setPreviousFormValues({
              hospitalName: body.data?.name || '',
              hospitalType: body.data?.hospitalType || '',
              establishedYear: body.data?.establishedYear || '',
              gstin: body.data?.gstin || '',
              licenseNumber: body.data?.licenseNumber || '',
              officialEmail: body.data?.officialEmail || '',
              contactNumber: body.data?.contactNumber || '',
              website: body.data?.website || '',
              address: body.data?.address || '',
              city: body.data?.city || '',
              state: body.data?.state || '',
              pinCode: body.data?.pinCode || '',
              country: body.data?.country || 'India',
              ownerName: body.data?.ownerName || '',
              ownerEmail: body.data?.ownerEmail || '',
              ownerMobile: body.data?.ownerMobile || '',
              notes: body.data?.notes || '',
            });
          }
        })
        .catch((err) => {
          console.error('Failed to load hospital data for edit:', err);
          setError('Unable to load hospital data.');
        });
    }
  }, [hospitalId, isEditMode]);

  const computeModifiedFields = () => {
    const current = formValues;
    const previous = previousFormValues || {};
    const modified = {};
    Object.keys(current).forEach((key) => {
      if (current[key] !== previous[key]) {
        modified[key] = {
          previous: previous[key],
          current: current[key],
        };
      }
    });
    setModifiedFields(modified);
  };

  useEffect(() => {
    computeModifiedFields();
  }, [formValues, previousFormValues]);

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (isSubmitting) return;
    const formData = Object.fromEntries(new FormData(event.currentTarget).entries());
    formData.establishedYear = formData.establishedYear ? Number(formData.establishedYear) : undefined;
    const validationErrors = validateForm(formData, previousFormValues);
    if (validationErrors.length > 0) {
      setError(validationErrors.join(' '));
      setIsSubmitting(false);
      return;
    }
    setIsSubmitting(true);
    try {
      const method = isEditMode ? 'PUT' : 'POST';
      const url = isEditMode ? `/api/v1/organizations/${hospitalId}` : '/api/v1/super-admin/hospital-registrations';
      const response = await apiFetch(url, {
        method,
        headers: { 'Content-Type': 'application/json', 'Idempotency-Key': crypto.randomUUID() },
        body: JSON.stringify(formData),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Unable to save hospital.');
      const record = body.data;
      setError('');
      setRegistration(record);
      if (!isEditMode) setActiveStep(3);
    } catch (failure) {
      setError(failure.message || 'Unable to save hospital.');
      setIsSubmitting(false);
    }
  };

  return (
    <DashboardContent maxWidth="md">
      <Box sx={{ mb: 5 }}>
        <Button color="inherit" onClick={() => navigate('/super-admin/hospitals')} sx={{ mb: 1 }}>
          Back to Hospitals
        </Button>
        {isEditMode ? (
          <Typography variant="h4">Edit Hospital</Typography>
        ) : (
          <Typography variant="h4">Register New Hospital</Typography>
        )}
      </Box>

      {isEditMode && previousFormValues && (
        <Box sx={{ mb: 2, p: 1, borderRadius: 1, background: 'var(--mui-surface)', marginBottom: 2 }}>
          <Typography variant="body2" color="text.secondary">
            Modified fields: {Object.keys(modifiedFields).length}
          </Typography>
          {Object.entries(modifiedFields).length > 0 && (
            <Box sx={{ mt: 1 }}>
              {Object.entries(modifiedFields).map(([key, { previous, current }]) => (
                <div key={key} sx={{ mb: 0.5, p: 0.5, borderRadius: 1, background: 'var(--mui-outline)' }}>
                  <Typography variant="caption" color="text.secondary" sx={{ mr: 1 }}>
                    {key.replace(/([A-Z])/g, ' $1').trim()}: 
                  </Typography>
                  <Typography variant="body2" sx={{ flex: 1 }}>
                    <Typography color="text.secondary">Previous:</Typography> {previous}
                    <Typography sx={{ marginLeft: 1, color: 'primary' }}>Updated:</Typography> {current}
                  </Typography>
                </div>
              ))}
            </Box>
          )}
          {Object.entries(modifiedFields).length > 0 && (
            <Typography variant="body2" color="text.error" sx={{ mt: 1 }}>
              Changes will be saved to the hospital record.
            </Typography>
          )}
          {modifiedFields.ownerEmail && (
            <Typography variant="body2" color="text.warning" sx={{ mt: 1 }}>
              ⚠ Owner Email change may affect hospital administrator identity. Verify with the hospital owner.
            </Typography>
          )}
        </Box>
      )}

      <Card
        component="form"
        ref={formRef}
        noValidate
        onSubmit={handleSubmit}
        onReset={() => {
          setActiveStep(0);
          setIsSubmitting(false);
          setRegistration(null);
          setError('');
          setShowUnsavedWarning(false);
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

          {activeStep === 3 && (
            <Box sx={{ p: 2, borderRadius: 1, background: 'var(--mui-surface)', marginTop: 2 }}>
              {Object.keys(modifiedFields).length > 0 ? (
                <Typography variant="h6">Review Changes</Typography>
              ) : (
                <Typography variant="h6">Review Changes (no modifications)</Typography>
              )}
              <Typography variant="body2" color="text.secondary">
                The following fields have been modified:
              </Typography>
              {Object.keys(modifiedFields).length > 0 ? (
                <Box sx={{ mt: 1 }}>
                  {Object.entries(modifiedFields).map(([key, { previous, current }]) => (
                    <div key={key} sx={{ mb: 0.5, p: 0.5, borderRadius: 1, background: 'var(--mui-outline)' }}>
                      <Typography variant="caption" color="text.secondary" sx={{ mr: 1 }}>
                        {key.replace(/([A-Z])/g, ' $1').trim()}: 
                      </Typography>
                      <Typography variant="body2" sx={{ flex: 1 }}>
                        <Typography color="text.secondary">Previous:</Typography> {previous}
                        <Typography sx={{ marginLeft: 1, color: 'primary' }}>Updated:</Typography> {current}
                      </Typography>
                    </div>
                  ))}
                </Box>
              ) : (
                <Typography variant="body2" color="text.secondary">No fields modified.</Typography>
              )}
              {modifiedFields.ownerEmail && (
                <Typography variant="body2" color="text.warning" sx={{ mt: 1 }}>
                  ⚠ Owner Email change may affect hospital administrator identity. Verify with the hospital owner.
                </Typography>
              )}
            </Box>
          )}

          {activeStep !== 3 && <Stack direction="row" justifyContent="flex-end" spacing={1}>
            <Button type="reset" color="inherit" onClick={() => setShowUnsavedWarning(true)}>
              Cancel
            </Button>
            {activeStep > 0 && <Button onClick={() => setActiveStep(activeStep - 1)}>Back</Button>}
            {activeStep < 2 ? (
              <Button
                variant="contained"
                onClick={() => {
                  const formData = formRef.current
                    ? Object.fromEntries(new FormData(formRef.current).entries())
                    : {};
                  const stepErrors = validateStep(activeStep, formData, previousFormValues);
                  if (stepErrors.length > 0) {
                    setError(stepErrors.join('\n'));
                    return;
                  }
                  setError('');
                  setActiveStep(activeStep + 1);
                }}
              >
                Next
              </Button>
            ) : (
              <Button
                type="submit"
                variant="contained"
                disabled={Object.keys(modifiedFields).length === 0 || isSubmitting}
                sx={{ mr: 1 }}
              >
                {isSubmitting ? 'Submitting…' : 'Save Changes'}
              </Button>
            )}
            {isEditMode && (
              <Button
                variant="outlined"
                onClick={() => navigate(`/super-admin/hospitals/${hospitalId}/archive`)}
                sx={{ mr: 1 }}
                disabled={isSubmitting}
              >
                Remove
              </Button>
            )}
          </Stack>}
          {activeStep === 3 && registration && (
            <Stack direction="row" justifyContent="center" spacing={1}>
              <Button
                variant="outlined"
                onClick={() => navigate('/super-admin/hospitals')}
              >
                Close
              </Button>
            </Stack>
          )}
          {showUnsavedWarning && (
            <Dialog open={true} onClose={() => setShowUnsavedWarning(false)} fullWidth maxWidth="md">
              <DialogTitle>Unsaved Changes</DialogTitle>
              <DialogContent>
                <Typography variant="body1">
                  You have unsaved changes. Are you sure you want to discard them?
                </Typography>
              </DialogContent>
              <DialogActions>
                <Button onClick={() => setShowUnsavedWarning(false)}>Keep Changes</Button>
                <Button variant="contained" onClick={() => {
                  setShowUnsavedWarning(false);
                  navigate('/super-admin/hospitals');
                }}>
                  Discard Changes
                </Button>
              </DialogActions>
            </Dialog>
          )}
          <Typography variant="caption" color="text.secondary">
            Hospital registration is saved. Your hospital is registered with status REGISTERED and setup
            status Pending Setup. Use Branch Setup to register a branch when ready.
          </Typography>
        </Stack>
      </Card>
    </DashboardContent>
  );
}

export { CreateHospitalPage };