import './staff.css';
import { Alert, Box, Button, Card, Dialog, DialogActions, DialogContent, DialogTitle, LinearProgress, Stack, TextField, Typography } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { AdminPage, QueryState, StatusChip } from '../../components/AdminPage';
import { useAdmin } from '../../components/AdminContext';
import { getStaffAccess, getStaffProfile, getStaffProfessionalDetails, listInvitations, removeStaff, resendInvitation, updateStaff, updateStaffStatus } from './staffService';
import { StaffAccountStatus } from './StaffAccountStatus';
import { StaffEmploymentStatus } from './StaffEmploymentStatus';

export default function StaffProfilePage() {
  const { staffId } = useParams();
  const { api, branch } = useAdmin();
  const navigate = useNavigate();
  const [removeOpen, setRemoveOpen] = useState(false);
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const profile = useQuery({ queryKey: ['staff', staffId], queryFn: () => getStaffProfile(api, staffId) });
  const access = useQuery({ queryKey: ['staff-access', staffId], queryFn: () => getStaffAccess(api, staffId) });
  const professional = useQuery({ queryKey: ['staff-professional-details', staffId], queryFn: () => getStaffProfessionalDetails(api, staffId) });
  const invitations = useQuery({ queryKey: ['staff-invitations', branch?.id], queryFn: () => listInvitations(api, { branchId: branch?.id, page: 0, size: 100 }), enabled: Boolean(branch?.id) });

  async function status(payload) {
    setError('');
    try { await updateStaffStatus(api, staffId, payload); await access.refetch(); }
    catch (failure) { setError(failure.message); }
  }
  async function employmentStatus(payload) {
    setError('');
    try {
      await updateStaff(api, staffId, {
        firstName: profile.data.firstName, middleName: profile.data.middleName,
        lastName: profile.data.lastName, email: profile.data.email, phone: profile.data.phone,
        employmentStatus: payload.status, reason: payload.reason,
      });
      await profile.refetch();
    } catch (failure) { setError(failure.message); }
  }
  async function resend() {
    setError('');
    try {
      const rows = invitations.data?.content || invitations.data || [];
      const invitation = rows.find((item) => item.userId === staffId || item.staffId === staffId);
      if (!invitation?.id) throw new Error('No invitation is available to resend.');
      await resendInvitation(api, invitation.id);
      await invitations.refetch();
    } catch (failure) { setError(failure.message); }
  }
  async function remove() {
    if (!reason.trim()) { setError('Enter a removal reason.'); return; }
    setBusy(true); setError('');
    try { await removeStaff(api, staffId, reason.trim()); navigate('/hospital-admin/staff'); }
    catch (failure) { setError(failure.message); }
    finally { setBusy(false); }
  }

  if (!profile.data) return <AdminPage title="Staff Profile"><QueryState query={profile} /></AdminPage>;

  const fullName = [profile.data.firstName, profile.data.middleName, profile.data.lastName].filter(Boolean).join(' ');
  const details = professional.data?.details || {};
  const onboarding = profile.data.onboarding;
  const checkpoints = Array.isArray(onboarding?.checkpoints) ? onboarding.checkpoints : [];
  const completion = Number(onboarding?.completionPercent ?? onboarding?.completionPercentage ?? 0);
  const progress = Number.isFinite(completion) ? Math.max(0, Math.min(100, completion)) : 0;
  const branches = Array.isArray(profile.data.branches) ? profile.data.branches : [];
  const departments = Array.isArray(profile.data.departments) ? profile.data.departments : [];

  return <AdminPage title="Staff Profile" action={<Stack direction="row" spacing={1}><Button component={Link} to={`/hospital-admin/staff/${staffId}/edit`} variant="outlined">Edit staff</Button><Button color="error" variant="contained" onClick={() => setRemoveOpen(true)}>Remove staff</Button></Stack>}>
    <QueryState query={profile}><Stack spacing={2} className="staff-profile-content">
      <Card className="staff-card"><Typography variant="h5">{fullName}</Typography><Typography color="text.secondary">{profile.data.email} · {profile.data.employeeCode || 'Staff ID pending'}</Typography><Stack direction="row" spacing={1} sx={{ mt: 2 }}><StatusChip value={profile.data.employmentStatus} />{profile.data.roles?.map((role) => <StatusChip key={role.code} value={role.code} />)}</Stack></Card>
      <Box className="staff-profile-grid">
        <Card className="staff-card"><Typography variant="h6">Personal information</Typography><Box className="staff-profile-fields"><ProfileField label="Phone" value={profile.data.phone} /><ProfileField label="Email" value={profile.data.email} /></Box></Card>
        <Card className="staff-card"><Typography variant="h6">Professional information</Typography><Box className="staff-profile-fields"><ProfileField label="Role" value={profile.data.roles?.map((role) => role.name).join(', ')} /><ProfileField label="Doctor level" value={profile.data.doctorLevel} />{Object.entries(details).filter(([key]) => !/password|token|secret|storage|photo|document/i.test(key)).map(([key, value]) => <ProfileField key={key} label={key.replace(/([A-Z])/g, ' $1').replace(/^./, (letter) => letter.toUpperCase())} value={value} />)}</Box></Card>
      </Box>
      <Card className="staff-card"><Typography variant="h6">Employment and work assignment</Typography><Stack direction="row" spacing={2} alignItems="center" sx={{ mt: 1, mb: 2 }}><StatusChip value={profile.data.employmentStatus} /><StaffEmploymentStatus value={profile.data.employmentStatus} onChange={employmentStatus} /></Stack><Box className="staff-profile-fields"><ProfileField label="Branches" value={branches.length ? branches.map((item) => item.name || item.branchName || item.code).filter(Boolean).join(', ') : branch?.name} /><ProfileField label="Departments" value={departments.length ? departments.map((item) => item.name || item.departmentName || item.code).filter(Boolean).join(', ') : null} /><ProfileField label="Joining date" value={formatDate(details.joiningDate)} /><ProfileField label="Created at" value={formatDate(profile.data.createdAt)} /></Box></Card>
      {(onboarding || professional.data?.credentialStatus) && <Card className="staff-card"><Typography variant="h6">Onboarding</Typography>{onboarding && <Box sx={{ mt: 2, mb: checkpoints.length ? 2 : 0 }}><Stack direction="row" justifyContent="space-between" sx={{ mb: 1 }}><Typography color="text.secondary">Profile completion</Typography><Typography>{progress}%</Typography></Stack><LinearProgress variant="determinate" value={progress} /></Box>}{checkpoints.length > 0 && <Box className="staff-checkpoints">{checkpoints.map((item, index) => <Box className="staff-checkpoint" key={item.key || item.id || index}><Typography fontWeight={600}>{item.label || item.name || 'Checkpoint'}</Typography><StatusChip value={item.completed ? 'COMPLETED' : 'PENDING'} /></Box>)}</Box>}{professional.data?.credentialStatus && <ProfileField label="Credential status" value={professional.data.credentialStatus} />}</Card>}
      <Card className="staff-card"><Typography variant="h6">Account and security</Typography><Stack direction="row" spacing={2} alignItems="center" sx={{ mt: 2, flexWrap: 'wrap' }}><StaffAccountStatus value={access.data?.accountStatus || profile.data.accountStatus} onChange={status} disabled={['PENDING_ACTIVATION', 'DISABLED'].includes(access.data?.accountStatus || profile.data.accountStatus)} /><Button onClick={resend} variant="outlined" disabled={invitations.isPending}>Resend invitation</Button><Button component={Link} to="/hospital-admin/staff/change-password" variant="text">Change password</Button></Stack></Card>
      {error && <Alert severity="error">{error}</Alert>}
      <Button onClick={() => navigate('/hospital-admin/staff')}>Back to staff list</Button>
    </Stack></QueryState>
    <Dialog open={removeOpen} onClose={() => !busy && setRemoveOpen(false)}><DialogTitle>Remove staff</DialogTitle><DialogContent><Typography sx={{ mb: 1 }}>Login access will be revoked, the employment status set to inactive, and historical records retained.</Typography><TextField autoFocus fullWidth required multiline minRows={2} label="Mandatory removal reason" value={reason} onChange={(event) => setReason(event.target.value)} />{error && <Alert severity="error" sx={{ mt: 1 }}>{error}</Alert>}</DialogContent><DialogActions><Button disabled={busy} onClick={() => setRemoveOpen(false)}>Cancel</Button><Button color="error" variant="contained" disabled={busy || !reason.trim()} onClick={remove}>{busy ? 'Removing…' : 'Confirm removal'}</Button></DialogActions></Dialog>
  </AdminPage>;
}

function ProfileField({ label, value }) {
  const shown = value == null || value === '' ? 'Not provided' : Array.isArray(value) ? value.map((item) => typeof item === 'object' ? item.name || item.label || '' : item).filter(Boolean).join(', ') : typeof value === 'object' ? value.name || value.label || 'Not provided' : String(value);
  return <Box className="staff-profile-field"><Typography variant="caption" color="text.secondary">{label}</Typography><Typography sx={{ overflowWrap: 'anywhere' }}>{shown}</Typography></Box>;
}

function formatDate(value) {
  if (!value) return null;
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? String(value) : parsed.toLocaleDateString();
}
