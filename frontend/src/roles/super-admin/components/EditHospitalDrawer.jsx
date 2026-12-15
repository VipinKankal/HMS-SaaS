import CloseIcon from '@mui/icons-material/Close';
import { useRef, useMemo, useState, useEffect } from 'react';
import {
  Box,
  Chip,
  Alert,
  Stack,
  Button,
  Dialog,
  Drawer,
  Divider,
  MenuItem,
  TextField,
  IconButton,
  Typography,
  InputAdornment,
} from '@mui/material';

import { apiFetch } from '../../../services/apiClient';
import { toIndianPhoneDigits } from '../../../components/IndianPhoneInput';
import { HospitalUrlControls } from '../pages/hospitals/hospital-url/HospitalUrlPage';

const currentYear = new Date().getFullYear();
const emptyForm = {
  name: '', hospitalType: '', establishedYear: '', gstin: '', registrationNumber: '',
  email: '', phone: '', website: '', addressLine1: '', addressLine2: '', city: '', state: '',
  postalCode: '', country: 'India', ownerName: '', ownerMobile: '', registrationNotes: '',
};

const toForm = (data = {}) => ({
  name: data.name || '', hospitalType: data.hospitalType || '', establishedYear: data.establishedYear == null ? '' : String(data.establishedYear),
  gstin: data.gstin || '', registrationNumber: data.registrationNumber || '', email: data.email || '',
  phone: toIndianPhoneDigits(data.phone), website: data.website || '', addressLine1: data.addressLine1 || '',
  addressLine2: data.addressLine2 || '', city: data.city || '', state: data.state || '',
  postalCode: data.postalCode || '', country: data.country || 'India', ownerName: data.ownerName || '',
  ownerMobile: toIndianPhoneDigits(data.ownerMobile), registrationNotes: data.registrationNotes || '',
});

const parseErrors = (body) => (body?.error?.details || []).reduce((result, detail) => {
  const [field, ...message] = String(detail).split(':');
  if (field && message.length) result[field.trim()] = message.join(':').trim();
  return result;
}, {});

function Field({ name, label, form, errors, onChange, indianPhone = false, ...props }) {
  const phoneSlotProps = indianPhone
    ? {
      ...props.slotProps,
      input: { ...props.slotProps?.input, startAdornment: <InputAdornment position="start">+91</InputAdornment> },
      htmlInput: { ...props.slotProps?.htmlInput, inputMode: 'numeric', maxLength: 16 },
    }
    : props.slotProps;
  return (
    <TextField
      {...props}
      type={indianPhone ? 'tel' : props.type}
      slotProps={phoneSlotProps}
      fullWidth
      size="small"
      label={label}
      value={indianPhone ? toIndianPhoneDigits(form[name]) : form[name]}
      onChange={(event) => onChange(name, indianPhone ? toIndianPhoneDigits(event.target.value) : event.target.value)}
      error={Boolean(errors[name])}
      helperText={errors[name] || ' '}
    />
  );
}

function Section({ title, children }) {
  return (
    <Box>
      <Typography variant="subtitle1" sx={{ mb: 1.5, fontWeight: 700 }}>{title}</Typography>
      <Stack spacing={1.5}>{children}</Stack>
    </Box>
  );
}

function EditHospitalDrawer({ open, hospitalId, hospital, onClose, onSaved, triggerRef }) {
  const [form, setForm] = useState(emptyForm);
  const [initial, setInitial] = useState(emptyForm);
  const [metadata, setMetadata] = useState({ code: '', slug: '', status: '', timezone: 'Asia/Kolkata', currencyCode: 'INR', createdAt: '', updatedAt: '', legalName: '', ownerEmail: '' });
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [errors, setErrors] = useState({});
  const [discardOpen, setDiscardOpen] = useState(false);
  const firstFieldRef = useRef(null);
  const dirty = useMemo(() => JSON.stringify(form) !== JSON.stringify(initial), [form, initial]);

  useEffect(() => {
    if (!open || !hospitalId) return undefined;
    let active = true;
    setLoading(true);
    setError('');
    setErrors({});
    apiFetch(`/api/v1/organizations/${hospitalId}`)
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body?.error?.message || body?.message || 'Unable to load hospital.');
        const data = body.data || {};
        if (active) {
          const next = toForm({ ...hospital, ...data });
          setForm(next);
          setInitial(next);
          setMetadata({
            code: data.code || '', slug: data.slug || '', status: data.status || '', legalName: data.legalName || '', ownerEmail: data.ownerEmail || '',
            timezone: data.timezone || 'Asia/Kolkata', currencyCode: data.currencyCode || 'INR',
            createdAt: data.createdAt || '', updatedAt: data.updatedAt || '',
          });
        }
      })
      .catch((loadError) => { if (active) setError(loadError.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [hospital, hospitalId, open]);

  useEffect(() => {
    if (open) window.setTimeout(() => firstFieldRef.current?.focus(), 50);
  }, [open]);

  const updateField = (name, value) => {
    setForm((previous) => ({ ...previous, [name]: value }));
    setErrors((previous) => ({ ...previous, [name]: '' }));
    setError('');
  };

  const validate = () => {
    const next = {};
    ['name', 'email', 'addressLine1', 'city', 'state', 'postalCode'].forEach((field) => {
      if (!String(form[field]).trim()) next[field] = 'Required.';
    });
    if (form.email && !/^\S+@\S+\.\S+$/.test(form.email)) next.email = 'Enter a valid email.';
    if (form.establishedYear && (!/^\d{4}$/.test(form.establishedYear)
      || (form.establishedYear !== initial.establishedYear && (Number(form.establishedYear) < 1996 || Number(form.establishedYear) > currentYear)))) {
      next.establishedYear = `Use a year from 1996 to ${currentYear}.`;
    }
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const closeAfterConfirm = () => {
    setDiscardOpen(false);
    onClose();
    window.setTimeout(() => triggerRef?.current?.focus(), 0);
  };

  const requestClose = () => {
    if (submitting) return;
    if (dirty) setDiscardOpen(true);
    else {
      onClose();
      window.setTimeout(() => triggerRef?.current?.focus(), 0);
    }
  };

  const save = async (event) => {
    event.preventDefault();
    if (submitting || !validate()) return;
    setSubmitting(true);
    setError('');
    try {
      const response = await apiFetch(`/api/v1/organizations/${hospitalId}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          name: form.name, legalName: metadata.legalName || null, code: metadata.code || null,
          registrationNumber: form.registrationNumber || null, email: form.email,           phone: toIndianPhoneDigits(form.phone) || null,
          addressLine1: form.addressLine1, addressLine2: form.addressLine2 || null, city: form.city,
          state: form.state, country: form.country || 'India', postalCode: form.postalCode,
          timezone: metadata.timezone, currencyCode: metadata.currencyCode, status: metadata.status || 'ACTIVE',
          hospitalType: form.hospitalType, establishedYear: form.establishedYear ? Number(form.establishedYear) : null,
          gstin: form.gstin, website: form.website, ownerName: form.ownerName,
          ownerMobile: toIndianPhoneDigits(form.ownerMobile) || null, registrationNotes: form.registrationNotes,
        }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) {
        setErrors(parseErrors(body));
        throw new Error(body?.error?.message || body?.message || 'Unable to save hospital changes.');
      }
      const saved = body.data || { ...hospital, ...form, id: hospitalId };
      setInitial(toForm(saved));
      onSaved(saved);
      onClose();
      window.setTimeout(() => triggerRef?.current?.focus(), 0);
    } catch (saveError) {
      setError(saveError.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <>
      <Drawer
        anchor="right"
        open={open}
        onClose={requestClose}
        PaperProps={{ component: 'form', onSubmit: save, sx: { width: { xs: '100vw', sm: 560 }, maxWidth: '100vw' } }}
        aria-labelledby="edit-hospital-title"
      >
        <Box sx={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', p: 2, borderBottom: 1, borderColor: 'divider' }}>
          <Box>
            <Typography id="edit-hospital-title" variant="h6">Edit Hospital</Typography>
            <Typography variant="body2" color="text.secondary">{form.name || hospital?.name || 'Hospital'}</Typography>
          </Box>
          <IconButton aria-label="Close edit hospital" onClick={requestClose}><CloseIcon /></IconButton>
        </Box>
        <Box sx={{ flex: 1, overflowY: 'auto', p: 2.5 }}>
          {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
          {loading ? <Typography color="text.secondary">Loading hospital details…</Typography> : (
            <Stack spacing={3}>
              <Section title="Basic Information">
                <Field name="name" label="Hospital name" form={form} errors={errors} onChange={updateField} inputRef={firstFieldRef} required />
                <Field name="hospitalType" label="Hospital type" form={form} errors={errors} onChange={updateField} select>
                  <MenuItem value="GENERAL">General</MenuItem><MenuItem value="MULTI_SPECIALITY">Multi-speciality</MenuItem><MenuItem value="SPECIALITY">Speciality</MenuItem>
                </Field>
                <Field name="establishedYear" label="Established year" form={form} errors={errors} onChange={updateField} inputProps={{ inputMode: 'numeric', maxLength: 4 }} />
                <Field name="gstin" label="GSTIN" form={form} errors={errors} onChange={updateField} />
                <Field name="registrationNumber" label="License / registration number" form={form} errors={errors} onChange={updateField} />
              </Section>
              <Divider />
              <Section title="Contact Information">
                <Field name="email" label="Official email" form={form} errors={errors} onChange={updateField} type="email" required />
                <Field name="phone" label="Contact number" form={form} errors={errors} onChange={updateField} indianPhone />
                <Field name="website" label="Website" form={form} errors={errors} onChange={updateField} />
              </Section>
              <Divider />
              <Section title="Address Information">
                <Field name="addressLine1" label="Address line 1" form={form} errors={errors} onChange={updateField} required />
                <Field name="addressLine2" label="Address line 2" form={form} errors={errors} onChange={updateField} />
                <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5}>
                  <Field name="city" label="City" form={form} errors={errors} onChange={updateField} required />
                  <Field name="state" label="State" form={form} errors={errors} onChange={updateField} required />
                </Stack>
                <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1.5}>
                  <Field name="postalCode" label="PIN code" form={form} errors={errors} onChange={updateField} required />
                  <Field name="country" label="Country" form={form} errors={errors} onChange={updateField} required />
                </Stack>
              </Section>
              <Divider />
              <Section title="Owner Information">
                <Field name="ownerName" label="Owner name" form={form} errors={errors} onChange={updateField} />
                <Field name="ownerMobile" label="Owner mobile" form={form} errors={errors} onChange={updateField} indianPhone />
                <TextField fullWidth size="small" label="Owner login email" value={metadata.ownerEmail || 'Not available'} disabled helperText="Owner login identity cannot be changed here." />
                <Field name="registrationNotes" label="Registration notes" form={form} errors={errors} onChange={updateField} multiline minRows={3} />
              </Section>
              <Divider />
              <Section title="System Information">
                <HospitalUrlControls key={hospitalId} hospitalId={hospitalId} />
                <Stack direction="row" spacing={1} flexWrap="wrap"><Chip label={`Code: ${metadata.code || '—'}`} /><Chip label={`Status: ${metadata.status || '—'}`} /><Chip label={`Slug: ${metadata.slug || '—'}`} /></Stack>
                <Typography variant="caption" color="text.secondary">ID: {hospitalId}</Typography>
                <Typography variant="caption" color="text.secondary">Created: {metadata.createdAt || '—'} · Updated: {metadata.updatedAt || '—'}</Typography>
              </Section>
            </Stack>
          )}
        </Box>
        <Box sx={{ p: 2, borderTop: 1, borderColor: 'divider', display: 'flex', justifyContent: 'flex-end', gap: 1 }}>
          <Button onClick={requestClose} disabled={submitting}>Cancel</Button>
          <Button type="submit" variant="contained" disabled={!dirty || loading || submitting}>{submitting ? 'Saving…' : 'Save Changes'}</Button>
        </Box>
      </Drawer>
      <Dialog open={discardOpen} onClose={() => setDiscardOpen(false)}>
        <Box sx={{ p: 3 }}><Typography variant="h6">Discard unsaved changes?</Typography><Typography sx={{ mt: 1 }}>Your changes will be lost.</Typography><Stack direction="row" justifyContent="flex-end" spacing={1} sx={{ mt: 3 }}><Button onClick={() => setDiscardOpen(false)}>Keep editing</Button><Button color="error" variant="contained" onClick={closeAfterConfirm}>Discard</Button></Stack></Box>
      </Dialog>
    </>
  );
}

export { EditHospitalDrawer };
