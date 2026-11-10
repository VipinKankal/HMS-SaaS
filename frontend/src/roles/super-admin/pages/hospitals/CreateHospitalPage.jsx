import { apiFetch } from 'src/services/apiClient';
import { DashboardContent } from 'src/layouts/dashboard';
import { useRef, useState, useEffect, useCallback } from 'react';
import { useParams, useLocation, useNavigate } from 'react-router-dom';
import {
  Box,
  Card,
  Grid,
  Step,
  Stack,
  Button,
  Dialog,
  Stepper,
  MenuItem,
  StepLabel,
  TextField,
  Typography,
  DialogTitle,
  DialogActions,
  DialogContent,
} from '@mui/material';

const steps = ['Hospital Information', 'Contact Information', 'Owner Details', 'Review & Register'];

const hospitalTypes = [
  { value: 'GENERAL', label: 'General' },
  { value: 'MULTI_SPECIALITY', label: 'Multi-speciality' },
  { value: 'SPECIALITY', label: 'Speciality' },
];

const initialFormValues = {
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
  country: 'India',
  ownerName: '',
  ownerEmail: '',
  ownerMobile: '',
  notes: '',
};

function SectionTitle({ children }) {
  return <Typography variant="h6">{children}</Typography>;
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
  const [errorDetails, setErrorDetails] = useState([]);
  const [showUnsavedWarning, setShowUnsavedWarning] = useState(false);
  const [formValues, setFormValues] = useState({ ...initialFormValues });
  const [idempotencyKey, setIdempotencyKey] = useState(() => crypto.randomUUID());
  const initialMountRef = useRef(true);
  const formValuesJson = JSON.stringify(formValues);

  useEffect(() => {
    if (initialMountRef.current) {
      initialMountRef.current = false;
      return;
    }
    // Regenerate idempotency key when form values intentionally change
    // after a failed attempt, to avoid IDEMPOTENCY_KEY_REUSED 409 on retry.
    setIdempotencyKey(crypto.randomUUID());
  }, [formValuesJson]);

  useEffect(() => {
    if (isEditMode && hospitalId) {
      apiFetch(`/api/v1/organizations/${hospitalId}`)
        .then(async (response) => {
          const body = await response.json().catch(() => ({}));
          if (response.ok) {
            const data = body.data || {};
            setFormValues({
              hospitalName: data.name || '',
              hospitalType: data.hospitalType || '',
              establishedYear: data.establishedYear || '',
              gstin: data.gstin || '',
              licenseNumber: data.licenseNumber || '',
              officialEmail: data.officialEmail || '',
              contactNumber: data.contactNumber || '',
              website: data.website || '',
              address: data.address || '',
              city: data.city || '',
              state: data.state || '',
              pinCode: data.pinCode || '',
              country: data.country || 'India',
              ownerName: data.ownerName || '',
              ownerEmail: data.ownerEmail || '',
              ownerMobile: data.ownerMobile || '',
              notes: data.notes || '',
            });
          }
        })
        .catch(() => {
          setError('Unable to load hospital data.');
        });
    }
  }, [hospitalId, isEditMode]);

  const handleFieldChange = useCallback((name, value) => {
    setFormValues((prev) => ({ ...prev, [name]: value }));
    setError('');
    setErrorDetails([]);
  }, []);

  const handleNext = useCallback(() => {
    setError('');
    setErrorDetails([]);
    setActiveStep((prev) => prev + 1);
  }, []);

  const handleBack = useCallback(() => {
    setError('');
    setActiveStep((prev) => prev - 1);
  }, []);

  const buildPayload = useCallback(() => ({
    hospitalName: formValues.hospitalName,
    hospitalType: formValues.hospitalType,
    establishedYear: formValues.establishedYear ? Number(formValues.establishedYear) : undefined,
    gstin: formValues.gstin || undefined,
    licenseNumber: formValues.licenseNumber || undefined,
    officialEmail: formValues.officialEmail,
    contactNumber: formValues.contactNumber,
    website: formValues.website || undefined,
    address: formValues.address,
    city: formValues.city,
    state: formValues.state,
    pinCode: formValues.pinCode,
    country: formValues.country || 'India',
    ownerName: formValues.ownerName,
    ownerEmail: formValues.ownerEmail,
    ownerMobile: formValues.ownerMobile || undefined,
    notes: formValues.notes || undefined,
  }), [formValues]);

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (isSubmitting) return;

    setError('');

    const payload = buildPayload();

    setIsSubmitting(true);

    try {
      const method = isEditMode ? 'PUT' : 'POST';
      const url = isEditMode
        ? `/api/v1/organizations/${hospitalId}`
        : '/api/v1/super-admin/hospital-registrations';

      const response = await apiFetch(url, {
        method,
        headers: {
          'Content-Type': 'application/json',
          'Idempotency-Key': idempotencyKey,
        },
        body: JSON.stringify(payload),
      });

      const body = await response.json().catch(() => ({}));

      if (!response.ok) {
        const details = body.error?.details || [];
        if (details.length > 0) {
          setErrorDetails(details);
          throw new Error(details.join(' '));
        }
        throw new Error(body.message || 'Unable to register hospital.');
      }

      setError('');
      setRegistration(body.data || null);
      setActiveStep(3);
    } catch (failure) {
      setErrorDetails([]);
      setError(failure.message || 'Unable to register hospital.');
      setIsSubmitting(false);
    }
  };

  const handleCancel = () => {
    const hasValues = Object.values(formValues).some((v) => v !== '' && v !== 'India');
    if (hasValues) {
      setShowUnsavedWarning(true);
    } else {
      navigate('/super-admin/hospitals');
    }
  };

  const handleDiscard = () => {
    setShowUnsavedWarning(false);
    navigate('/super-admin/hospitals');
  };

  const handleReset = () => {
    setFormValues({ ...initialFormValues });
    setActiveStep(0);
    setError('');
    setErrorDetails([]);
    setRegistration(null);
    setIsSubmitting(false);
    setIdempotencyKey(crypto.randomUUID());
  };

  const renderStepContent = () => {
    switch (activeStep) {
      case 0:
        return (
          <Box>
            <SectionTitle>Hospital Information</SectionTitle>
            <Stack spacing={2} sx={{ mt: 1.5 }}>
              <Grid container spacing={2}>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    fullWidth
                    required
                    label="Hospital Name"
                    name="hospitalName"
                    value={formValues.hospitalName}
                    onChange={(e) => handleFieldChange('hospitalName', e.target.value)}
                  />
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    select
                    fullWidth
                    required
                    label="Hospital Type"
                    name="hospitalType"
                    value={formValues.hospitalType}
                    onChange={(e) => handleFieldChange('hospitalType', e.target.value)}
                  >
                    <MenuItem value="" disabled>
                      Select type
                    </MenuItem>
                    {hospitalTypes.map((type) => (
                      <MenuItem key={type.value} value={type.value}>
                        {type.label}
                      </MenuItem>
                    ))}
                  </TextField>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    fullWidth
                    type="number"
                    label="Established Year"
                    name="establishedYear"
                    value={formValues.establishedYear}
                    onChange={(e) => handleFieldChange('establishedYear', e.target.value)}
                    inputProps={{ min: 1800, max: new Date().getFullYear() }}
                  />
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    fullWidth
                    label="GSTIN (Optional)"
                    name="gstin"
                    value={formValues.gstin}
                    onChange={(e) => handleFieldChange('gstin', e.target.value)}
                  />
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    fullWidth
                    label="Registration / License Number"
                    name="licenseNumber"
                    value={formValues.licenseNumber}
                    onChange={(e) => handleFieldChange('licenseNumber', e.target.value)}
                  />
                </Grid>
              </Grid>
            </Stack>
          </Box>
        );
      case 1:
        return (
          <Box>
            <SectionTitle>Contact Information</SectionTitle>
            <Grid container spacing={2} sx={{ mt: 1.5 }}>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  required
                  type="email"
                  label="Official Email"
                  name="officialEmail"
                  value={formValues.officialEmail}
                  onChange={(e) => handleFieldChange('officialEmail', e.target.value)}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  required
                  label="Contact Number"
                  name="contactNumber"
                  value={formValues.contactNumber}
                  onChange={(e) => handleFieldChange('contactNumber', e.target.value)}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  label="Website (Optional)"
                  name="website"
                  value={formValues.website}
                  onChange={(e) => handleFieldChange('website', e.target.value)}
                />
              </Grid>
              <Grid size={{ xs: 12 }}>
                <TextField
                  fullWidth
                  required
                  label="Full Address"
                  name="address"
                  value={formValues.address}
                  onChange={(e) => handleFieldChange('address', e.target.value)}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField
                  fullWidth
                  required
                  label="City"
                  name="city"
                  value={formValues.city}
                  onChange={(e) => handleFieldChange('city', e.target.value)}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField
                  fullWidth
                  required
                  label="State"
                  name="state"
                  value={formValues.state}
                  onChange={(e) => handleFieldChange('state', e.target.value)}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField
                  fullWidth
                  required
                  label="PIN Code"
                  name="pinCode"
                  value={formValues.pinCode}
                  onChange={(e) => handleFieldChange('pinCode', e.target.value)}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  label="Country"
                  name="country"
                  value={formValues.country}
                  onChange={(e) => handleFieldChange('country', e.target.value)}
                />
              </Grid>
            </Grid>
          </Box>
        );
      case 2:
        return (
          <Box>
            <SectionTitle>Hospital Owner Details</SectionTitle>
            <Grid container spacing={2} sx={{ mt: 1.5 }}>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  required
                  label="Owner Full Name"
                  name="ownerName"
                  value={formValues.ownerName}
                  onChange={(e) => handleFieldChange('ownerName', e.target.value)}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  required
                  type="email"
                  label="Owner Email"
                  name="ownerEmail"
                  value={formValues.ownerEmail}
                  onChange={(e) => handleFieldChange('ownerEmail', e.target.value)}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  label="Owner Mobile Number"
                  name="ownerMobile"
                  value={formValues.ownerMobile}
                  onChange={(e) => handleFieldChange('ownerMobile', e.target.value)}
                />
              </Grid>
              <Grid size={{ xs: 12 }}>
                <TextField
                  fullWidth
                  multiline
                  minRows={4}
                  label="Additional Notes"
                  name="notes"
                  value={formValues.notes}
                  onChange={(e) => handleFieldChange('notes', e.target.value)}
                />
              </Grid>
            </Grid>
          </Box>
        );
      case 3:
        return (
          <Box sx={{ p: 2, borderRadius: 1, background: 'var(--mui-surface)', marginTop: 2 }}>
            <Typography variant="h6">Review & Register</Typography>
            <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
              Please review the entered information before registering the hospital.
            </Typography>

            <Box sx={{ mt: 2 }}>
              <Typography variant="subtitle1" color="text.secondary" sx={{ mb: 1 }}>
                Hospital Information
              </Typography>
              <Grid container spacing={2}>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Hospital Name:</Typography>
                  <Typography variant="body2" color="primary">{formValues.hospitalName}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Hospital Type:</Typography>
                  <Typography variant="body2" color="primary">
                    {
                      hospitalTypes.find(
                        (t) => t.value === formValues.hospitalType
                      )?.label || formValues.hospitalType
                    }
                  </Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Established Year:</Typography>
                  <Typography variant="body2" color="primary">{formValues.establishedYear}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">GSTIN:</Typography>
                  <Typography variant="body2" color="primary">{formValues.gstin || '—'}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Registration / License Number:</Typography>
                  <Typography variant="body2" color="primary">{formValues.licenseNumber || '—'}</Typography>
                </Grid>
              </Grid>
            </Box>

            <Box sx={{ mt: 2 }}>
              <Typography variant="subtitle1" color="text.secondary" sx={{ mb: 1 }}>
                Contact Information
              </Typography>
              <Grid container spacing={2}>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Official Email:</Typography>
                  <Typography variant="body2" color="primary">{formValues.officialEmail}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Contact Number:</Typography>
                  <Typography variant="body2" color="primary">{formValues.contactNumber}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Website:</Typography>
                  <Typography variant="body2" color="primary">{formValues.website || '—'}</Typography>
                </Grid>
                <Grid size={{ xs: 12 }}>
                  <Typography variant="body2">Full Address:</Typography>
                  <Typography variant="body2" color="primary">{formValues.address}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 4 }}>
                  <Typography variant="body2">City:</Typography>
                  <Typography variant="body2" color="primary">{formValues.city}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 4 }}>
                  <Typography variant="body2">State:</Typography>
                  <Typography variant="body2" color="primary">{formValues.state}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 4 }}>
                  <Typography variant="body2">PIN Code:</Typography>
                  <Typography variant="body2" color="primary">{formValues.pinCode}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Country:</Typography>
                  <Typography variant="body2" color="primary">{formValues.country}</Typography>
                </Grid>
              </Grid>
            </Box>

            <Box sx={{ mt: 2 }}>
              <Typography variant="subtitle1" color="text.secondary" sx={{ mb: 1 }}>
                Hospital Owner Details
              </Typography>
              <Grid container spacing={2}>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Owner Full Name:</Typography>
                  <Typography variant="body2" color="primary">{formValues.ownerName}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Owner Email:</Typography>
                  <Typography variant="body2" color="primary">{formValues.ownerEmail}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Owner Mobile Number:</Typography>
                  <Typography variant="body2" color="primary">{formValues.ownerMobile || '—'}</Typography>
                </Grid>
                <Grid size={{ xs: 12 }}>
                  <Typography variant="body2">Additional Notes:</Typography>
                  <Typography variant="body2" color="primary">{formValues.notes || '—'}</Typography>
                </Grid>
              </Grid>
            </Box>

            {error && (
              <Box
                sx={{ mt: 2, p: 1, borderRadius: 1, background: 'var(--mui-error-light)', color: 'var(--mui-error-dark)' }}
              >
                <Typography variant="body2">{error}</Typography>
                {errorDetails.length > 0 && (
                  <Box sx={{ mt: 1 }}>
                    <Typography variant="caption" sx={{ mb: 0.5 }}>
                      Please correct the following:
                    </Typography>
                    <Box sx={{ ml: 2, mb: 0 }}>
                      {errorDetails.map((detail, idx) => (
                        <Typography key={idx} variant="body2" sx={{ mb: 0.25 }}>
                          • {detail}
                        </Typography>
                      ))}
                    </Box>
                  </Box>
                )}
              </Box>
            )}
          </Box>
        );
      default:
        return null;
    }
  };

  const renderNavigation = () => {
    if (registration) {
      return (
        <Stack direction="row" justifyContent="center" spacing={1} sx={{ mt: 2 }}>
          <Button variant="outlined" onClick={() => navigate(`/super-admin/hospitals/${registration.id}`)}>
            View Hospital
          </Button>
          <Button variant="outlined" onClick={() => navigate('/super-admin/hospitals')}>
            Back to Hospitals
          </Button>
        </Stack>
      );
    }

    return (
      <Stack direction="row" justifyContent="flex-end" spacing={1}>
        <Button type="reset" color="inherit" onClick={handleCancel}>
          Cancel
        </Button>
        {activeStep > 0 && (
          <Button onClick={handleBack}>Back</Button>
        )}
        {activeStep < 3 ? (
          <Button variant="contained" onClick={handleNext}>
            Next
          </Button>
        ) : (
          <Button
            type="submit"
            variant="contained"
            disabled={isSubmitting}
            sx={{ mr: 1 }}
          >
            {isSubmitting ? 'Registering…' : 'Register Hospital'}
          </Button>
        )}
      </Stack>
    );
  };

  return (
    <DashboardContent maxWidth="md">
      <Box sx={{ mb: 5 }}>
        <Button color="inherit" onClick={() => navigate('/super-admin/hospitals')} sx={{ mb: 1 }}>
          Back to Hospitals
        </Button>
        <Typography variant="h4">
          {isEditMode ? 'Edit Hospital' : 'Register New Hospital'}
        </Typography>
      </Box>

      {error && !registration && (
        <Box sx={{ mt: 1, mb: 2, p: 1, borderRadius: 1, background: 'var(--mui-error-light)', color: 'var(--mui-error-dark)' }}>
          <Typography variant="body2">{error}</Typography>
          {errorDetails.length > 0 && (
            <Box sx={{ mt: 1 }}>
              <Typography variant="caption" sx={{ mb: 0.5 }}>
                Please correct the following:
              </Typography>
              <Box sx={{ ml: 2, mb: 0 }}>
                {errorDetails.map((detail, idx) => (
                  <Typography key={idx} variant="body2" sx={{ mb: 0.25 }}>
                    • {detail}
                  </Typography>
                ))}
              </Box>
            </Box>
          )}
        </Box>
      )}

      <Card component="form" noValidate onSubmit={handleSubmit} onReset={handleReset} sx={{ p: 3 }}>
        <Stack spacing={4}>
          <Stepper activeStep={activeStep} alternativeLabel>
            {steps.map((label) => (
              <Step key={label}>
                <StepLabel>{label}</StepLabel>
              </Step>
            ))}
          </Stepper>

          {renderStepContent()}

          {registration && (
            <Box sx={{ p: 2, borderRadius: 1, background: 'var(--mui-success-light)', marginTop: 2 }}>
              <Typography variant="h6" color="success">Hospital Registered Successfully</Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
                Your hospital has been registered with the backend.
              </Typography>
              <Grid container spacing={2} sx={{ mt: 2 }}>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Hospital Name:</Typography>
                  <Typography variant="body2" color="primary">{registration.hospitalName}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Hospital Code:</Typography>
                  <Typography variant="body2" color="primary">{registration.hospitalCode}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Registration Status:</Typography>
                  <Typography variant="body2" color="primary">{registration.registrationStatus}</Typography>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <Typography variant="body2">Setup Status:</Typography>
                  <Typography variant="body2" color="primary">{registration.setupStatus}</Typography>
                </Grid>
                {registration.createdAt && (
                  <Grid size={{ xs: 12, md: 6 }}>
                    <Typography variant="body2">Registration Date:</Typography>
                    <Typography variant="body2" color="primary">{new Date(registration.createdAt).toLocaleDateString()}</Typography>
                  </Grid>
                )}
              </Grid>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 2 }}>
                Hospital registration is saved. Your hospital is registered with setup status Pending Setup.
                Use Branch Setup to register a branch when ready.
              </Typography>
            </Box>
          )}

          {!registration && renderNavigation()}

          {showUnsavedWarning && (
            <Dialog
              open
              onClose={() => setShowUnsavedWarning(false)}
              fullWidth
              maxWidth="md"
            >
              <DialogTitle>Unsaved Changes</DialogTitle>
              <DialogContent>
                <Typography variant="body1">
                  You have unsaved changes. Are you sure you want to discard them?
                </Typography>
              </DialogContent>
              <DialogActions>
                <Button onClick={() => setShowUnsavedWarning(false)}>Keep Changes</Button>
                <Button variant="contained" onClick={handleDiscard}>
                  Discard Changes
                </Button>
              </DialogActions>
            </Dialog>
          )}
        </Stack>
      </Card>
    </DashboardContent>
  );
}

export { CreateHospitalPage };
