import './staff.css';
import { Alert, Button, Card, Stack, Typography } from '@mui/material';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { AdminPage } from '../../components/AdminPage';
import { useAdmin } from '../../components/AdminContext';
import { onboardStaff } from './staffService';
import { StaffFormFields } from './StaffFormFields';
import { validateStaff } from './staffValidation';

const initial = { roleCode: 'DOCTOR', employmentType: 'FULL_TIME', sendInvitation: true };

export default function AddStaffPage() {
  const { api, branch } = useAdmin();
  const navigate = useNavigate();
  const [values, setValues] = useState(initial);
  const [errors, setErrors] = useState({});
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const change = (name, value) => setValues((current) => ({ ...current, [name]: value }));

  async function submit(event) {
    event.preventDefault();
    const next = validateStaff(values);
    setErrors(next);
    if (Object.keys(next).length) return;
    setBusy(true);
    setMessage('');
    try {
      const { roleCode, sendInvitation, firstName, middleName, lastName, email, phone, ...professionalDetails } = values;
      await onboardStaff(api, {
        firstName, middleName, lastName, email, phone, roleCode, sendInvitation,
        branchId: branch?.id, professionalDetails,
      });
      navigate('/hospital-admin/staff');
    } catch (error) {
      setMessage(error.message);
    } finally {
      setBusy(false);
    }
  }

  return <AdminPage title="Add Staff" description="Create a staff record and send a secure invitation.">
    <Card className="staff-card"><form onSubmit={submit}><Stack spacing={2}>
      <Typography variant="h6">Staff information</Typography>
      <StaffFormFields mode="create" values={values} errors={errors} onChange={change} />
      {message && <Alert severity="error">{message}</Alert>}
      <Stack direction="row" spacing={2}>
        <Button type="submit" variant="contained" disabled={busy}>{busy ? 'Creating…' : 'Create staff'}</Button>
        <Button onClick={() => navigate(-1)}>Cancel</Button>
      </Stack>
    </Stack></form></Card>
  </AdminPage>;
}
