import './MyOrganizationPage.css';

import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Box, Card, Chip, Alert, Button, Typography, LinearProgress, TextField } from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';

import { ownerBackendApi } from '../../services/ownerBackendApi';
import { ownerErrorMessage } from '../../services/ownerPortalClient';
import { useOwnerRuntime } from '../../components/OwnerRuntimeContext';

export function MyOrganizationPage() {
  const { api, identity } = useOwnerRuntime();
  const [draft, setDraft] = useState(null);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState('');
  const query = useQuery({
    queryKey: ['owner-organization', identity?.organizationId],
    queryFn: () => ownerBackendApi.organization(api),
    enabled: Boolean(api && identity?.organizationId),
  });
  const organization = query.data;
  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setSaveError('');
    try {
      await api.put('/api/v1/owner/organization', draft);
      await query.refetch();
      setDraft(null);
    } catch (error) {
      setSaveError(ownerErrorMessage(error));
    } finally {
      setSaving(false);
    }
  };
  return (
    <DashboardContent>
      <Box className="owner-org-header">
        <Box>
          <Typography variant="h4">My Organization</Typography>
          <Typography color="text.secondary">Your hospital network, at a glance</Typography>
        </Box>
        <Button onClick={() => query.refetch()} disabled={query.isFetching}>Refresh</Button>
      </Box>
      {query.isPending && <LinearProgress aria-label="Loading organization" />}
      {query.isError && <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>{ownerErrorMessage(query.error)}</Alert>}
      {organization && <Card className="owner-org-card">
        <Button disabled={saving} onClick={() => setDraft({ name: organization.organizationName, email: organization.organizationEmail })}>Edit Profile</Button>
        {saveError && <Alert severity="error">{saveError}</Alert>}
        {draft && <Box component="form" onSubmit={save} sx={{ display: 'grid', gap: 2, my: 2 }}>
          <TextField required label="Hospital name" value={draft.name} onChange={(event) => setDraft({ ...draft, name: event.target.value })} inputProps={{ maxLength: 250 }} />
          <TextField required type="email" label="Hospital email" value={draft.email} onChange={(event) => setDraft({ ...draft, email: event.target.value })} inputProps={{ maxLength: 255 }} />
          <Box><Button type="submit" variant="contained" disabled={saving || !draft.name.trim()}>Save</Button><Button disabled={saving} onClick={() => setDraft(null)}>Cancel</Button></Box>
        </Box>}
        <Box sx={{ display: 'flex', gap: 2, alignItems: 'center' }}>
          <Typography variant="h5">{organization.organizationName}</Typography>
          <Chip label={organization.status} />
        </Box>
        <Box component="dl" className="owner-org-details">
          {[
            ['Hospital code', organization.organizationCode],
            ['Hospital email', organization.organizationEmail],
            ['Owner name', organization.ownerName],
            ['Owner email', organization.ownerEmail],
            ['Company', organization.companyName],
            ['Branches', organization.branchCount],
            ['Active branches', organization.activeBranchCount],
            ['Subscription model', organization.subscriptionModel],
            ['Currency', organization.currencyCode],
            ['Timezone', organization.timezone],
          ].map(([label, value]) => <Box key={label}>
            <Typography component="dt" variant="body2" color="text.secondary">{label}</Typography>
            <Typography component="dd" variant="body2">{value ?? 'Not provided'}</Typography>
          </Box>)}
        </Box>
        <Button component={Link} to="/hospital-owner/branches">View All Branches</Button>
      </Card>}
    </DashboardContent>
  );
}
