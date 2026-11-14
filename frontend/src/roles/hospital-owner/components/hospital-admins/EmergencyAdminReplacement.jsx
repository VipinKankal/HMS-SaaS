import { useState } from 'react';
import { AlertTriangle } from 'lucide-react';
import {
  Box,
  Alert,
  Stack,
  Button,
  Dialog,
  Checkbox,
  TextField,
  Typography,
  DialogTitle,
  DialogActions,
  DialogContent,
  FormControlLabel,
} from '@mui/material';

const initial = { reason: '', details: '', confirmed: false, phrase: '', name: '', email: '', mobile: '', activateConfirmed: false, activatePhrase: '' };
const EMERGENCY_REPLACEMENT_BLOCKED_MESSAGE =
  'Emergency Admin replacement is unavailable until the backend Hospital Owner workflow is enabled.';

export function EmergencyAdminReplacement({ hospital, branch, context }) {
  const [open, setOpen] = useState(false); const [error, setError] = useState(''); const [form, setForm] = useState(initial);
  const recovery = branch.emergencyRecoveries?.at(-1);
  const eligibility = context?.eligibility ?? {
    eligible: false,
    reason: 'Emergency replacement eligibility is unavailable.',
  };
  const update = (name) => (event) => setForm((current) => ({ ...current, [name]: event.target.type === 'checkbox' ? event.target.checked : event.target.value }));
  const run = () => {
    setError(EMERGENCY_REPLACEMENT_BLOCKED_MESSAGE);
  };
  const inviteLink = recovery?.invitation && `${window.location.origin}/hospital-owner/emergency-invite?hospitalId=${hospital.id}&organizationId=${hospital.organizationId}&branchId=${branch.branchId}&emergencyRecoveryId=${recovery.id}&invitationId=${recovery.invitation.id}`;
  return <Box sx={{ mt: 1.5 }}>
    {!recovery && <Button color="error" variant="outlined" startIcon={<AlertTriangle size={16} />} disabled={!eligibility.eligible} onClick={() => setOpen(true)}>Emergency Replace Admin</Button>}
    {!recovery && !eligibility.eligible && <Typography variant="caption" color="text.secondary" sx={{ ml: 1 }}>{eligibility.reason}</Typography>}
    {recovery && <CardRecovery recovery={recovery} branch={branch} inviteLink={inviteLink} onOpen={() => setOpen(true)} />}
    <Dialog open={open} onClose={() => setOpen(false)} fullWidth maxWidth="sm">
      <DialogTitle>{!recovery ? 'Emergency Revoke Hospital Admin' : recovery.status === 'ADMIN_VACANT' ? 'Invite Emergency Replacement Admin' : 'Activate Emergency Replacement Admin'}</DialogTitle>
      <DialogContent><Stack spacing={2} sx={{ pt: 1 }}>
        {error && <Alert severity="error">{error}</Alert>}
        <Alert severity="warning">{EMERGENCY_REPLACEMENT_BLOCKED_MESSAGE}</Alert>
        <TextField disabled label="Hospital" value={hospital.hospitalName} /><TextField disabled label="Branch" value={branch.name} />
        {!recovery && <><Alert severity="warning">This immediately revokes branch access for {branch.admin?.name}. The branch can temporarily have no ACTIVE Admin.</Alert><TextField required label="Emergency Reason" value={form.reason} onChange={update('reason')} /><TextField required multiline minRows={3} label="Detailed Explanation" value={form.details} onChange={update('details')} /><FormControlLabel control={<Checkbox checked={form.confirmed} onChange={update('confirmed')} />} label="I confirm immediate revocation of this branch Admin access." /><TextField required label="Type REVOKE ACCESS" value={form.phrase} onChange={update('phrase')} /></>}
        {recovery?.status === 'ADMIN_VACANT' && <><TextField disabled label="Emergency Recovery ID" value={recovery.id} /><TextField required label="Incoming Admin Full Name" value={form.name} onChange={update('name')} /><TextField required type="email" label="Incoming Admin Email" value={form.email} onChange={update('email')} /><TextField label="Mobile (optional)" value={form.mobile} onChange={update('mobile')} /><FormControlLabel control={<Checkbox checked={form.confirmed} onChange={update('confirmed')} />} label="I confirm this emergency invitation." /></>}
        {recovery?.status === 'READY_FOR_ACTIVATION' && <><Alert severity="info">Incident: {hospital.emergencyIncidents?.find((item) => item.id === recovery.incidentId)?.status} · Existing subscription remains unchanged.</Alert><Typography>Incoming READY Admin: {recovery.incomingAdmin?.name} · {recovery.incomingAdmin?.email}</Typography><FormControlLabel control={<Checkbox checked={form.activateConfirmed} onChange={update('activateConfirmed')} />} label="I confirm activation of this replacement Admin." /><TextField required label="Type ACTIVATE" value={form.activatePhrase} onChange={update('activatePhrase')} /></>}
      </Stack></DialogContent>
      <DialogActions><Button onClick={() => setOpen(false)}>Cancel</Button>{!recovery && <Button color="error" variant="contained" onClick={() => run('revoke')}>Revoke Admin Access Immediately</Button>}{recovery?.status === 'ADMIN_VACANT' && <Button variant="contained" onClick={() => run('invite')}>Invite Emergency Replacement Admin</Button>}{recovery?.status === 'READY_FOR_ACTIVATION' && <Button color="error" variant="contained" onClick={() => run('activate')}>Activate Replacement Admin</Button>}</DialogActions>
      </Dialog>
    </Box>;
}

function CardRecovery({ recovery, branch, inviteLink, onOpen }) {
  const incident = recovery.status === 'ADMIN_ACTIVE' ? 'Recovery complete' : 'Emergency recovery open';
  return <Alert severity={recovery.status === 'ADMIN_ACTIVE' ? 'success' : 'warning'} sx={{ mt: 1 }} action={<Button size="small" onClick={onOpen}>{recovery.status === 'ADMIN_VACANT' ? 'Invite' : recovery.status === 'READY_FOR_ACTIVATION' ? 'Review Activation' : 'View'}</Button>}>
    {incident}: {recovery.status} · Branch admin: {branch.admin?.name || 'VACANT'}
    {inviteLink && <Button size="small" sx={{ ml: 1 }} onClick={() => navigator.clipboard?.writeText(inviteLink)}>Copy Invite Link</Button>}
  </Alert>;
}
