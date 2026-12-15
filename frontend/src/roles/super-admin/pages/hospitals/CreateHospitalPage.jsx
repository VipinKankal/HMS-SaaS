import { LockKeyhole } from 'lucide-react';
import { useRef, useState, useEffect, useCallback } from 'react';
import CalendarMonthIcon from '@mui/icons-material/CalendarMonth';
import { useParams, useLocation, useNavigate } from 'react-router-dom';
import {
  Box,
  Card,
  Grid,
  Step,
  Stack,
  Button,
  Dialog,
  Popover,
  Stepper,
  MenuItem,
  StepLabel,
  TextField,
  Typography,
  IconButton,
  DialogTitle,
  DialogActions,
  DialogContent,
  InputAdornment,
} from '@mui/material';

import { apiFetch } from '../../../../services/apiClient';
import { DashboardContent } from '../../../../layouts/dashboard';
import { toIndianPhoneDigits } from '../../../../components/IndianPhoneInput';
import { HospitalRegistrationSuccessPage } from './HospitalRegistrationSuccessPage';

const steps = ['Hospital Information', 'Contact Information', 'Owner Details', 'Review & Register', 'Hospital Registered'];
const currentYear = new Date().getFullYear();

const hospitalTypes = [
  { value: 'GENERAL', label: 'General' },
  { value: 'MULTI_SPECIALITY', label: 'Multi-speciality' },
  { value: 'SPECIALITY', label: 'Speciality' },
];

const initialFormValues = {
  hospitalName: '',
  hospitalType: '',
  establishedYear: String(currentYear),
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

export function buildHospitalRegistrationPayload(formValues) {
  return {
    hospitalName: formValues.hospitalName,
    hospitalType: formValues.hospitalType,
    establishedYear: formValues.establishedYear ? Number(formValues.establishedYear) : undefined,
    gstin: formValues.gstin || undefined,
    licenseNumber: formValues.licenseNumber || undefined,
    officialEmail: formValues.officialEmail,
    contactNumber: toIndianPhoneDigits(formValues.contactNumber),
    website: formValues.website || undefined,
    address: formValues.address,
    city: formValues.city,
    state: formValues.state,
    pinCode: formValues.pinCode,
    country: formValues.country || 'India',
    ownerName: formValues.ownerName,
    ownerEmail: formValues.ownerEmail,
    ownerMobile: toIndianPhoneDigits(formValues.ownerMobile) || undefined,
    notes: formValues.notes || undefined,
  };
}

export function buildOrganizationUpdatePayload(formValues, organizationMetadata) {
  return {
    name: formValues.hospitalName,
    email: formValues.officialEmail,
    phone: toIndianPhoneDigits(formValues.contactNumber) || undefined,
    addressLine1: formValues.address || undefined,
    city: formValues.city || undefined,
    state: formValues.state || undefined,
    country: formValues.country || 'India',
    postalCode: formValues.pinCode || undefined,
    timezone: organizationMetadata.timezone,
    currencyCode: organizationMetadata.currencyCode,
    status: organizationMetadata.status,
  };
}

export function getHospitalRegistrationErrorMessage(body, fallback = 'Unable to register hospital.') {
  const code = body?.error?.code;
  const friendlyMessages = {
    HOSPITAL_EMAIL_ALREADY_EXISTS: 'Email already registered.',
    HOSPITAL_SLUG_ALREADY_EXISTS: 'Hospital name already exists.',
    IDEMPOTENCY_KEY_REUSED: 'Request already used. Review Hospitals.',
    VALIDATION_ERROR: 'Please fix the highlighted fields.',
    INVALID_REQUEST: 'Invalid form data.',
    UNAUTHORIZED: 'Session expired. Sign in again.',
    FORBIDDEN: 'Permission denied.',
    RESOURCE_CONFLICT: 'Existing record conflict.',
  };
  return friendlyMessages[code] || body?.error?.message || body?.message || fallback;
}

const fieldStepByName = {
  hospitalName: 0, hospitalType: 0, establishedYear: 0, gstin: 0, licenseNumber: 0,
  officialEmail: 1, contactNumber: 1, website: 1, address: 1, city: 1, state: 1,
  pinCode: 1, country: 1, ownerName: 2, ownerEmail: 2, ownerMobile: 2, notes: 2,
};

const fieldNameAliases = {
  name: 'hospitalName', email: 'officialEmail', phone: 'contactNumber',
  addressLine1: 'address', postalCode: 'pinCode',
};

export function getHospitalFieldErrors(details = []) {
  return details.reduce((errors, detail) => {
    const [rawField, ...messageParts] = String(detail).split(':');
    const field = fieldNameAliases[rawField.trim()] || rawField.trim();
    const message = messageParts.join(':').trim();
    if (fieldStepByName[field] !== undefined && message) errors[field] = message;
    return errors;
  }, {});
}

export function getHospitalErrorStep(details = []) {
  const fieldErrors = getHospitalFieldErrors(details);
  return Object.keys(fieldErrors).reduce((step, field) => Math.min(step, fieldStepByName[field]), 3);
}

const requiredFieldsByStep = {
  0: ['hospitalName', 'hospitalType'],
  1: ['officialEmail', 'contactNumber', 'address', 'city', 'state', 'pinCode'],
  2: ['ownerName', 'ownerEmail'],
};

const fieldLabels = {
  hospitalName: 'Hospital name', hospitalType: 'Hospital type', officialEmail: 'Official email',
  contactNumber: 'Contact number', address: 'Address', city: 'City', state: 'State',
  pinCode: 'PIN code', ownerName: 'Owner name', ownerEmail: 'Owner email',
};

export function validateHospitalStep(formValues, step) {
  const details = (requiredFieldsByStep[step] || [])
    .filter((field) => !String(formValues[field] || '').trim())
    .map((field) => `${field}: ${fieldLabels[field]} is required.`);

  if (step === 1 && formValues.officialEmail && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formValues.officialEmail)) {
    details.push('officialEmail: Enter a valid email address.');
  }
  if (step === 0 && formValues.establishedYear) {
    const latestYear = new Date().getFullYear();
    const year = String(formValues.establishedYear);
    if (!/^\d{4}$/.test(year) || Number(year) < 1800 || Number(year) > latestYear) {
      details.push('establishedYear: Enter a valid 4-digit year.');
    }
  }
  if (step === 2 && formValues.ownerEmail && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formValues.ownerEmail)) {
    details.push('ownerEmail: Enter a valid email address.');
  }
  return details;
}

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
  const [organizationMetadata, setOrganizationMetadata] = useState({
    timezone: 'Asia/Kolkata',
    currencyCode: 'INR',
    status: 'ACTIVE',
  });
  const [yearPickerAnchor, setYearPickerAnchor] = useState(null);
  const [yearPickerStart, setYearPickerStart] = useState(currentYear - 10);
  const [idempotencyKey, setIdempotencyKey] = useState(() => crypto.randomUUID());
  const initialMountRef = useRef(true);
  const formValuesJson = JSON.stringify(formValues);
  const fieldErrors = getHospitalFieldErrors(errorDetails);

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
            setOrganizationMetadata({
              timezone: data.timezone || 'Asia/Kolkata',
              currencyCode: data.currencyCode || 'INR',
              status: data.status || 'ACTIVE',
            });
            setFormValues({
              hospitalName: data.name || '',
              hospitalType: data.hospitalType || 'GENERAL',
              establishedYear: data.establishedYear || '',
              gstin: data.gstin || '',
              licenseNumber: data.licenseNumber || data.registrationNumber || '',
              officialEmail: data.email || '',
              contactNumber: toIndianPhoneDigits(data.phone),
              website: data.website || '',
              address: data.addressLine1 || '',
              city: data.city || '',
              state: data.state || '',
              pinCode: data.postalCode || '',
              country: data.country || 'India',
              ownerName: data.ownerName || '',
              ownerEmail: data.ownerEmail || '',
              ownerMobile: toIndianPhoneDigits(data.ownerMobile),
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
    if (name === 'contactNumber' || name === 'ownerMobile') value = toIndianPhoneDigits(value);
    setFormValues((prev) => ({ ...prev, [name]: value }));
    setError('');
    setErrorDetails([]);
  }, []);

  const handleNext = useCallback(() => {
    const details = validateHospitalStep(formValues, activeStep);
    if (details.length > 0) {
      setErrorDetails(details);
      setError('Please complete the required fields.');
      return;
    }
    setError('');
    setErrorDetails([]);
    setActiveStep((prev) => prev + 1);
  }, [activeStep, formValues]);

  const handleBack = useCallback(() => {
    setError('');
    setActiveStep((prev) => prev - 1);
  }, []);

  const buildPayload = useCallback(
    () => (isEditMode
      ? buildOrganizationUpdatePayload(formValues, organizationMetadata)
      : buildHospitalRegistrationPayload(formValues)),
    [formValues, isEditMode, organizationMetadata]
  );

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
          ...(isEditMode ? {} : { 'Idempotency-Key': idempotencyKey }),
        },
        body: JSON.stringify(payload),
      });

      const body = await response.json().catch(() => ({}));

      if (!response.ok) {
        const details = body.error?.details || [];
        if (details.length > 0) {
          setErrorDetails(details);
          setActiveStep(getHospitalErrorStep(details));
          throw new Error(getHospitalRegistrationErrorMessage(body));
        }
        throw new Error(getHospitalRegistrationErrorMessage(body));
      }

      setError('');
      setRegistration(body.data || null);
      setIsSubmitting(false);
      setActiveStep(4);
    } catch (failure) {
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
    setYearPickerAnchor(null);
  };

  const yearPickerOpen = Boolean(yearPickerAnchor);
  const yearPickerYears = Array.from({ length: 12 }, (_, index) => yearPickerStart + index);

  const renderStepContent = () => {
    switch (activeStep) {
      case 4:
        return <HospitalRegistrationSuccessPage hospitalId={registration?.id} embedded />;
      case 0:
        return (
          <Box>
            <SectionTitle>Hospital Information</SectionTitle>
            <Stack spacing={2} sx={{ mt: 1.5 }}>
              <Grid container spacing={2}>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    fullWidth
                    size="small"
                    required
                    label="Hospital Name"
                    name="hospitalName"
                    value={formValues.hospitalName}
                    onChange={(e) => handleFieldChange('hospitalName', e.target.value)}
                    error={Boolean(fieldErrors.hospitalName)}
                    helperText={fieldErrors.hospitalName}
                  />
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    select
                    fullWidth
                    size="small"
                    required
                    label="Hospital Type"
                    name="hospitalType"
                    value={formValues.hospitalType}
                    onChange={(e) => handleFieldChange('hospitalType', e.target.value)}
                    error={Boolean(fieldErrors.hospitalType)}
                    helperText={fieldErrors.hospitalType}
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
                    size="small"
                    label="Established Year"
                    name="establishedYear"
                    value={formValues.establishedYear}
                    onClick={(event) => setYearPickerAnchor(event.currentTarget)}
                    InputProps={{
                      readOnly: true,
                      endAdornment: (
                        <InputAdornment position="end">
                          <IconButton
                            edge="end"
                            aria-label="Choose established year"
                            onClick={(event) => setYearPickerAnchor(event.currentTarget.closest('.MuiTextField-root'))}
                          >
                            <CalendarMonthIcon fontSize="small" color="action" />
                          </IconButton>
                        </InputAdornment>
                      ),
                    }}
                    InputLabelProps={{ shrink: true }}
                    error={Boolean(fieldErrors.establishedYear)}
                    helperText={fieldErrors.establishedYear}
                  />
                  <Popover
                    open={yearPickerOpen}
                    anchorEl={yearPickerAnchor}
                    onClose={() => setYearPickerAnchor(null)}
                    anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
                  >
                    <Box sx={{ width: 300, p: 1.5 }}>
                      <Stack direction="row" alignItems="center" justifyContent="space-between" sx={{ mb: 1 }}>
                        <IconButton
                          size="small"
                          aria-label="Previous years"
                          disabled={yearPickerStart <= 1800}
                          onClick={() => setYearPickerStart((year) => Math.max(1800, year - 12))}
                        >
                          ‹
                        </IconButton>
                        <Typography variant="subtitle2">
                          {yearPickerStart}-{yearPickerStart + 11}
                        </Typography>
                        <IconButton
                          size="small"
                          aria-label="Next years"
                          disabled={yearPickerStart + 11 >= currentYear}
                          onClick={() => setYearPickerStart((year) => Math.min(currentYear - 11, year + 12))}
                        >
                          ›
                        </IconButton>
                      </Stack>
                      <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 0.75 }}>
                        {yearPickerYears.map((year) => (
                          <Button
                            key={year}
                            size="small"
                            variant={String(year) === String(formValues.establishedYear) ? 'contained' : 'text'}
                            onClick={() => {
                              handleFieldChange('establishedYear', String(year));
                              setYearPickerAnchor(null);
                            }}
                          >
                            {year}
                          </Button>
                        ))}
                      </Box>
                    </Box>
                  </Popover>
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    fullWidth
                    size="small"
                    label="GSTIN (Optional)"
                    name="gstin"
                    value={formValues.gstin}
                    onChange={(e) => handleFieldChange('gstin', e.target.value)}
                    error={Boolean(fieldErrors.gstin)}
                    helperText={fieldErrors.gstin}
                  />
                </Grid>
                <Grid size={{ xs: 12, md: 6 }}>
                  <TextField
                    fullWidth
                    size="small"
                    label="Registration / License Number"
                    name="licenseNumber"
                    value={formValues.licenseNumber}
                    onChange={(e) => handleFieldChange('licenseNumber', e.target.value)}
                    error={Boolean(fieldErrors.licenseNumber)}
                    helperText={fieldErrors.licenseNumber}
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
                  size="small"
                  required
                  type="email"
                  label="Official Email"
                  name="officialEmail"
                  value={formValues.officialEmail}
                  onChange={(e) => handleFieldChange('officialEmail', e.target.value)}
                  error={Boolean(fieldErrors.officialEmail)}
                  helperText={fieldErrors.officialEmail}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  size="small"
                  required
                  label="Contact Number"
                  name="contactNumber"
                  value={formValues.contactNumber}
                  onChange={(e) => handleFieldChange('contactNumber', e.target.value)}
                  type="tel"
                  slotProps={{
                    input: { startAdornment: <InputAdornment position="start">+91</InputAdornment> },
                    htmlInput: { inputMode: 'numeric', maxLength: 16 },
                  }}
                  error={Boolean(fieldErrors.contactNumber)}
                  helperText={fieldErrors.contactNumber}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  size="small"
                  label="Website (Optional)"
                  name="website"
                  value={formValues.website}
                  onChange={(e) => handleFieldChange('website', e.target.value)}
                  error={Boolean(fieldErrors.website)}
                  helperText={fieldErrors.website}
                />
              </Grid>
              <Grid size={{ xs: 12 }}>
                <TextField
                  fullWidth
                  size="small"
                  required
                  label="Full Address"
                  name="address"
                  value={formValues.address}
                  onChange={(e) => handleFieldChange('address', e.target.value)}
                  error={Boolean(fieldErrors.address)}
                  helperText={fieldErrors.address}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField
                  fullWidth
                  size="small"
                  required
                  label="City"
                  name="city"
                  value={formValues.city}
                  onChange={(e) => handleFieldChange('city', e.target.value)}
                  error={Boolean(fieldErrors.city)}
                  helperText={fieldErrors.city}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField
                  fullWidth
                  size="small"
                  required
                  label="State"
                  name="state"
                  value={formValues.state}
                  onChange={(e) => handleFieldChange('state', e.target.value)}
                  error={Boolean(fieldErrors.state)}
                  helperText={fieldErrors.state}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 4 }}>
                <TextField
                  fullWidth
                  size="small"
                  required
                  label="PIN Code"
                  name="pinCode"
                  value={formValues.pinCode}
                  onChange={(e) => handleFieldChange('pinCode', e.target.value)}
                  error={Boolean(fieldErrors.pinCode)}
                  helperText={fieldErrors.pinCode}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  size="small"
                  label="Country"
                  name="country"
                  value={formValues.country}
                  onChange={(e) => handleFieldChange('country', e.target.value)}
                  error={Boolean(fieldErrors.country)}
                  helperText={fieldErrors.country}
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
                  size="small"
                  required
                  label="Owner Full Name"
                  name="ownerName"
                  value={formValues.ownerName}
                  onChange={(e) => handleFieldChange('ownerName', e.target.value)}
                  error={Boolean(fieldErrors.ownerName)}
                  helperText={fieldErrors.ownerName}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  size="small"
                  required
                  type="email"
                  label="Owner Email"
                  name="ownerEmail"
                  value={formValues.ownerEmail}
                  onChange={(e) => handleFieldChange('ownerEmail', e.target.value)}
                  error={Boolean(fieldErrors.ownerEmail)}
                  helperText={fieldErrors.ownerEmail}
                />
              </Grid>
              <Grid size={{ xs: 12, md: 6 }}>
                <TextField
                  fullWidth
                  size="small"
                  label="Owner Mobile Number"
                  name="ownerMobile"
                  value={formValues.ownerMobile}
                  onChange={(e) => handleFieldChange('ownerMobile', e.target.value)}
                  type="tel"
                  slotProps={{
                    input: { startAdornment: <InputAdornment position="start">+91</InputAdornment> },
                    htmlInput: { inputMode: 'numeric', maxLength: 16 },
                  }}
                  error={Boolean(fieldErrors.ownerMobile)}
                  helperText={fieldErrors.ownerMobile}
                />
              </Grid>
              <Grid size={{ xs: 12 }}>
                <TextField
                  fullWidth
                  size="small"
                  multiline
                  minRows={4}
                  label="Additional Notes"
                  name="notes"
                  value={formValues.notes}
                  onChange={(e) => handleFieldChange('notes', e.target.value)}
                  error={Boolean(fieldErrors.notes)}
                  helperText={fieldErrors.notes}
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
                {errorDetails.length > 0 && Object.keys(fieldErrors).length === 0 && (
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
      return null;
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
          <>
          <Button
            type="submit"
            variant="contained"
            disabled={isSubmitting}
            sx={{ mr: 1, display: 'none' }}
          >
            {isSubmitting ? 'Registering…' : 'Register Hospital'}
          </Button>
          <Button
            type="submit"
            variant="contained"
            disabled={isSubmitting}
            sx={{ mr: 1 }}
          >
            {isSubmitting ? 'Submitting...' : 'Confirm and Submit'}
          </Button>
          </>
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
          {errorDetails.length > 0 && Object.keys(fieldErrors).length === 0 && (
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

          {registration && activeStep !== 4 && (
            <Box sx={{ p: 2, borderRadius: 1, background: 'var(--mui-success-light)', marginTop: 2 }}>
              <Typography variant="h6" color="success">Hospital Registered</Typography>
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
                {registration.createdAt && (
                  <Grid size={{ xs: 12, md: 6 }}>
                    <Typography variant="body2">Registration Date:</Typography>
                    <Typography variant="body2" color="primary">{new Date(registration.createdAt).toLocaleDateString()}</Typography>
                  </Grid>
                )}
                {registration.hospitalUrl && (
                  <Grid size={{ xs: 12 }}>
                    <Stack direction="row" spacing={1} alignItems="center">
                      <LockKeyhole size={16} aria-hidden="true" />
                      <Typography variant="body2">Private Hospital URL:</Typography>
                    </Stack>
                    <Typography variant="body2" color="primary" sx={{ overflowWrap: 'anywhere', mt: 0.5 }}>
                      {registration.hospitalUrl}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      Reserved — Pending Activation. Login access becomes available after branch approval and owner account activation.
                    </Typography>
                  </Grid>
                )}
              </Grid>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 2 }}>
                Hospital registration is saved. Your hospital is registered with setup status Pending Setup.
                Use Branch Setup to register a branch when ready.
              </Typography>
            </Box>
          )}

          {renderNavigation()}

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
