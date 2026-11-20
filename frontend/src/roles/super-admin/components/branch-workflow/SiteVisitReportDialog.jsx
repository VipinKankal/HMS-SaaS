import { useState, useEffect } from 'react';
import {
  Box, Card, Grid, Alert, Stack, Button, Dialog, TextField, Typography,
  DialogTitle, DialogActions, DialogContent,
} from '@mui/material';

import { apiFetch } from '../../../../services/apiClient';

export function SiteVisitReportDialog({ open, onClose, request, onSubmitted }) {
  const [plans, setPlans] = useState([]);
  const [loadingPlans, setLoadingPlans] = useState(false);
  const [report, setReport] = useState('');
  const [selected, setSelected] = useState('');
  const [custom, setCustom] = useState(null);
  const [customOpen, setCustomOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!open || !request?.id) return undefined;
    let live = true;
    const savedCustom = request.siteVisitCustomPlan || null;
    setCustom(savedCustom);
    setSelected(savedCustom?.id ? `custom:${savedCustom.id}` : '');
    setReport('');
    setError('');
    setLoadingPlans(true);
    apiFetch(`/api/v1/super-admin/onboarding/${request.id}/recommendation-plans`)
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || 'Unable to load subscription plans.');
        if (live) setPlans(body.data || []);
      })
      .catch((failure) => { if (live) setError(failure.message); })
      .finally(() => { if (live) setLoadingPlans(false); });
    return () => { live = false; };
  }, [open, request?.id, request?.siteVisitCustomPlan]);

  const submit = async () => {
    if (!report.trim() || !selected) return;
    if (!window.confirm('Submit the Site Visit report and subscription recommendation to the Hospital Owner?')) return;
    setSaving(true); setError('');
    try {
      const isCustom = selected.startsWith('custom:');
      const response = await apiFetch(`/api/v1/super-admin/onboarding/${request.id}/submit-site-visit`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ report: report.trim(), recommendedPlanId: isCustom ? null : selected,
          customPlanId: isCustom ? selected.slice('custom:'.length) : null }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Unable to submit the Site Visit report.');
      onSubmitted(body.data);
    } catch (failure) { setError(failure.message || 'Unable to submit the Site Visit report.'); }
    finally { setSaving(false); }
  };

  const createCustom = async (event) => {
    event.preventDefault(); setSaving(true); setError('');
    const form = new FormData(event.currentTarget);
    const features = String(form.get('includedFeatures')).split('\n').map((value) => value.trim()).filter(Boolean);
    try {
      const response = await apiFetch(`/api/v1/super-admin/onboarding/${request.id}/custom-plan`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name: form.get('name'), description: form.get('description'),
          price: Number(form.get('price')), billingDuration: form.get('billingDuration'),
          durationMonths: Number(form.get('durationMonths')), includedFeatures: features,
          customFeaturesLimits: { details: form.get('customFeaturesLimits') }, terms: form.get('terms') }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Unable to save the custom plan.');
      setCustom(body.data); setSelected(`custom:${body.data.id}`); setCustomOpen(false);
    } catch (failure) { setError(failure.message || 'Unable to save the custom plan.'); }
    finally { setSaving(false); }
  };

  const hospitalDetails = [
    ['Hospital Name', request.hospitalName], ['Hospital Code', request.hospitalCode],
    ['Branch Name', request.branchName],
    ['Branch Address', [request.addressLine1, request.city, request.state, request.postalCode].filter(Boolean).join(', ')],
    ['Hospital Owner', request.hospitalOwner], ['Owner Contact', request.hospitalOwnerContact],
    ['Visit Date', request.scheduledVisitDate], ['Visit Time', request.scheduledVisitTime?.slice(0, 5)],
    ['Conducted By', 'Signed-in Super Admin'],
  ];

  return <>
    <Dialog fullWidth maxWidth="md" open={open} onClose={() => !saving && onClose()}>
      <DialogTitle>Complete Site Visit</DialogTitle>
      <DialogContent dividers className="site-visit-dialog-content">
        {error && <Alert severity="error">{error}</Alert>}
        <Card variant="outlined" sx={{ p: 2 }}>
          <Typography variant="h6" gutterBottom>1. Hospital Details</Typography>
          {hospitalDetails.map(([label, value]) => <Box className="detail-item" key={label}>
            <Typography color="text.secondary">{label}</Typography><Typography>{value || '—'}</Typography>
          </Box>)}
        </Card>
        <Card variant="outlined" sx={{ p: 2 }}>
          <Typography variant="h6" gutterBottom>2. Report</Typography>
          <TextField required fullWidth multiline minRows={7} label="Site Visit Report"
            placeholder="Write complete Site Visit Report here..." value={report} onChange={(event) => setReport(event.target.value)} />
        </Card>
        <Card variant="outlined" sx={{ p: 2 }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center" flexWrap="wrap" gap={1}>
            <Typography variant="h6">3. Subscription Recommendation</Typography>
            {request.requestSource !== 'SUPER_ADMIN_ONBOARDING' && <Button onClick={() => setCustomOpen(true)}>+ Create Custom Plan</Button>}
          </Stack>
          {loadingPlans && <Typography color="text.secondary">Loading configured plans…</Typography>}
          {!loadingPlans && !plans.length && <Alert severity="info">No available subscription plans.</Alert>}
          <Grid container spacing={2} sx={{ mt: 1 }}>
            {plans.map((plan) => <Grid key={plan.id} size={{ xs: 12, md: 6 }}>
              <Card variant="outlined" sx={{ p: 2, height: '100%', borderColor: selected === plan.id ? 'primary.main' : 'divider' }}>
                <Typography variant="subtitle1">{plan.name}</Typography>
                <Typography variant="h6">{plan.currencyCode} {plan.price} / {plan.billingCycle}</Typography>
                <Typography variant="body2">{plan.description}</Typography>
                <Typography variant="subtitle2" sx={{ mt: 1 }}>Included Features</Typography>
                {(plan.includedFeatures || []).map((feature) => <Typography variant="body2" key={feature.code}>
                  • {feature.name}{feature.limits ? ` — ${feature.limits}` : ''}
                </Typography>)}
                <Typography variant="body2" sx={{ mt: 1 }}>Limits: beds {plan.bedCapacity ?? '—'}, visits/month {plan.monthlyVisitLimit ?? '—'}, users {plan.userLimit ?? '—'}, storage {plan.storageLimitGb ?? '—'} GB</Typography>
                <Typography variant="body2">Terms: {plan.terms}</Typography>
                <Button fullWidth sx={{ mt: 1 }} variant={selected === plan.id ? 'contained' : 'outlined'} onClick={() => setSelected(plan.id)}>
                  {selected === plan.id ? 'Selected' : 'Recommend this plan'}
                </Button>
              </Card>
            </Grid>)}
            {custom && <Grid size={{ xs: 12, md: 6 }}><Card variant="outlined" sx={{ p: 2, borderColor: selected === `custom:${custom.id}` ? 'primary.main' : 'divider' }}>
              <Typography variant="subtitle1">{custom.name} · Custom for this visit</Typography>
              <Typography variant="h6">{custom.currencyCode} {custom.price} / {custom.billingDuration}</Typography>
              <Typography variant="body2">{custom.description}</Typography>
              <Typography variant="body2">Features: {custom.includedFeatures?.join(', ')}</Typography>
              <Typography variant="body2">Limits: {JSON.stringify(custom.customFeaturesLimits)}</Typography>
              <Typography variant="body2">Terms: {custom.terms}</Typography>
              <Button fullWidth sx={{ mt: 1 }} variant={selected === `custom:${custom.id}` ? 'contained' : 'outlined'} onClick={() => setSelected(`custom:${custom.id}`)}>
                {selected === `custom:${custom.id}` ? 'Selected' : 'Recommend this plan'}
              </Button>
            </Card></Grid>}
          </Grid>
        </Card>
      </DialogContent>
      <DialogActions><Button onClick={onClose}>Cancel</Button>
        <Button variant="contained" disabled={!report.trim() || !selected || saving || loadingPlans} onClick={submit}>
          {saving ? 'Submitting…' : 'Submit Report & Recommendation'}
        </Button>
      </DialogActions>
    </Dialog>
    <Dialog fullWidth maxWidth="sm" open={customOpen} onClose={() => !saving && setCustomOpen(false)}>
      <DialogTitle>Create Custom Plan</DialogTitle>
      <DialogContent dividers className="site-visit-dialog-content">
        <form id="site-visit-custom-plan-form" onSubmit={createCustom}>
          <TextField required fullWidth name="name" label="Custom Plan Name" />
          <TextField required fullWidth name="description" label="Plan Description" multiline minRows={2} />
          <TextField required fullWidth name="price" label="Plan Price" type="number" inputProps={{ min: 0, step: '0.01' }} />
          <TextField required fullWidth name="billingDuration" label="Billing Duration" placeholder="Monthly, Quarterly, Yearly…" />
          <TextField required fullWidth name="durationMonths" label="Duration in Months" type="number" inputProps={{ min: 1 }} />
          <TextField required fullWidth name="includedFeatures" label="Included Features" multiline minRows={2} helperText="Enter one feature per line" />
          <TextField required fullWidth name="customFeaturesLimits" label="Custom Features / Limits" multiline minRows={2} />
          <TextField required fullWidth name="terms" label="Applicable Terms" multiline minRows={2} />
        </form>
      </DialogContent>
      <DialogActions><Button disabled={saving} onClick={() => setCustomOpen(false)}>Cancel</Button>
        <Button type="submit" form="site-visit-custom-plan-form" variant="contained" disabled={saving}>{saving ? 'Saving…' : 'Save Custom Plan'}</Button></DialogActions>
    </Dialog>
  </>;
}
