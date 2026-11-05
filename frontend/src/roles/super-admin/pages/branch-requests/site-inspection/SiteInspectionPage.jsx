import './SiteInspectionPage.css';

import { useMemo, useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Button from '@mui/material/Button';
import MenuItem from '@mui/material/MenuItem';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';

import { DashboardContent } from 'src/layouts/dashboard';
import { apiFetch } from 'src/services/apiClient';
import { Status } from 'src/roles/super-admin/components/branch-workflow/BranchWorkflowShell';
import { useBranchDemoState } from 'src/roles/super-admin/demo/branch-workflow/branchDemoStore';
import { submitInspectionWithFindings } from 'src/roles/super-admin/demo/branch-workflow/branchDemoService';

function SiteInspectionPage() {
  const { visitId } = useParams();
  const navigate = useNavigate();
  const state = useBranchDemoState();
  const [persistedVisit, setPersistedVisit] = useState(null);
  useEffect(() => {
    if (!/^[0-9a-f-]{36}$/i.test(visitId || '')) return undefined;
    let active = true;
    apiFetch(`/api/v1/super-admin/onboarding/${visitId}`).then(async (response) => {
      const body = await response.json().catch(() => ({}));
      if (active && response.ok) setPersistedVisit(body.data || null);
    }).catch(() => undefined);
    return () => { active = false; };
  }, [visitId]);
  const visit = useMemo(
    () => persistedVisit || state.visits.find((item) => item.id === visitId),
    [state.visits, visitId, persistedVisit]
  );
  const [result, setResult] = useState('ELIGIBLE');
  const [findings, setFindings] = useState(
    'Location and documents verified during demo inspection.'
  );
  const [locationVerified, setLocationVerified] = useState('YES');
  const [capacityVerified, setCapacityVerified] = useState('50');
  const [infrastructureReadiness, setInfrastructureReadiness] = useState('READY');
  const [documentsVerified, setDocumentsVerified] = useState('VERIFIED');
  const [operationalReadiness, setOperationalReadiness] = useState('READY');
  if (!visit)
    return (
      <DashboardContent>
        <Typography>Site visit not found.</Typography>
      </DashboardContent>
    );
  const submit = async () => {
    if (/^[0-9a-f-]{36}$/i.test(visitId || '')) {
      const response = await apiFetch(`/api/v1/super-admin/onboarding/${visitId}/complete-visit`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ notes: findings, verificationReport: findings }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Unable to submit inspection.');
      navigate('/super-admin/plan-recommendations');
      return;
    }
    submitInspectionWithFindings(visit.id, result, {
      locationVerified, capacityVerified, infrastructureReadiness, documentsVerified,
      operationalReadiness, findings,
      checklist: [
        ['Branch location verified', locationVerified === 'YES' ? 'VERIFIED' : 'NOT_VERIFIED'],
        ['Beds and capacity checked', 'VERIFIED'],
        ['Doctors and staff availability checked', operationalReadiness === 'READY' ? 'VERIFIED' : 'NOT_VERIFIED'],
        ['Clinical facilities checked', infrastructureReadiness === 'READY' ? 'VERIFIED' : 'NOT_VERIFIED'],
        ['Site visit findings reviewed', documentsVerified === 'VERIFIED' ? 'VERIFIED' : 'NOT_VERIFIED'],
      ],
      note: findings,
    });
    navigate('/super-admin/plan-recommendations');
  };
  return (
    <DashboardContent>
      <Button onClick={() => navigate('/super-admin/site-visits')}>← Back to Site Visits</Button>
      <Box className="inspection-heading">
        <Typography variant="h4">Site Inspection — {visit.branch}</Typography>
        <Status value={visit.status} />
      </Box>
      <Card className="inspection-card">
        <TextField
          fullWidth
          label="Hospital"
          value={visit.hospital}
          slotProps={{ input: { readOnly: true } }}
        />
        <TextField select fullWidth label="Location Verified" value={locationVerified} onChange={(event) => setLocationVerified(event.target.value)}>
          <MenuItem value="YES">Yes</MenuItem>
          <MenuItem value="NO">No</MenuItem>
        </TextField>
        <TextField fullWidth type="number" label="Proposed Capacity Verified" value={capacityVerified} onChange={(event) => setCapacityVerified(event.target.value)} />
        <TextField select fullWidth label="Infrastructure Readiness" value={infrastructureReadiness} onChange={(event) => setInfrastructureReadiness(event.target.value)}>
          <MenuItem value="READY">Ready</MenuItem>
          <MenuItem value="PARTIAL">Partially ready</MenuItem>
        </TextField>
        <TextField select fullWidth label="Documents Verified" value={documentsVerified} onChange={(event) => setDocumentsVerified(event.target.value)}>
          <MenuItem value="VERIFIED">Verified</MenuItem>
          <MenuItem value="MISSING">Missing documents</MenuItem>
        </TextField>
        <TextField select fullWidth label="Operational Readiness" value={operationalReadiness} onChange={(event) => setOperationalReadiness(event.target.value)}>
          <MenuItem value="READY">Ready</MenuItem>
          <MenuItem value="NOT_READY">Not ready</MenuItem>
        </TextField>
        <TextField
          fullWidth
          multiline
          minRows={4}
          label="Inspector Findings"
          value={findings}
          onChange={(event) => setFindings(event.target.value)}
        />
        <TextField
          select
          fullWidth
          label="Final Inspection Result"
          value={result}
          onChange={(event) => setResult(event.target.value)}
        >
          <MenuItem value="ELIGIBLE">Eligible</MenuItem>
          <MenuItem value="BLOCKED">Blocked</MenuItem>
        </TextField>
        <Box className="inspection-actions">
          <Button variant="outlined">Save Draft</Button>
          <Button variant="contained" disabled={visit.status === 'COMPLETED'} onClick={submit}>
            Submit Inspection
          </Button>
        </Box>
      </Card>
    </DashboardContent>
  );
}
export { SiteInspectionPage };
