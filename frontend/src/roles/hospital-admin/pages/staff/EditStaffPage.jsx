import './staff.css';
import { Alert, Button, Card, Stack } from '@mui/material';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { AdminPage } from '../../components/AdminPage';
import { useAdmin } from '../../components/AdminContext';
import { getStaffProfile, updateStaff } from './staffService';
import { StaffFormFields } from './StaffFormFields';
import { validateStaff } from './staffValidation';

export default function EditStaffPage() {
  const { staffId } = useParams();
  const { api } = useAdmin();
  const navigate = useNavigate();
  const query = useQuery({ queryKey: ['staff', staffId], queryFn: () => getStaffProfile(api, staffId) });
  const [values, setValues] = useState(null);
  const [errors, setErrors] = useState({});
  const [message, setMessage] = useState('');
  if (query.isPending) return <AdminPage title="Edit Staff"><div>Loading…</div></AdminPage>;
  if (query.isError) return <AdminPage title="Edit Staff"><Alert severity="error">{query.error.message}</Alert></AdminPage>;
  const profile = values || { ...query.data, roleCode: query.data.roles?.[0]?.code, employmentStatus: query.data.employmentStatus };
  const change = (name, value) => setValues((current) => ({ ...(current || profile), [name]: value }));

  async function submit(event) {
    event.preventDefault();
    const next = validateStaff({ ...profile, qualification: 'existing', designation: 'existing' });
    setErrors(next);
    if (Object.keys(next).length) return;
    try {
      await updateStaff(api, staffId, {
        firstName: profile.firstName, middleName: profile.middleName, lastName: profile.lastName,
        email: profile.email, phone: profile.phone,
      });
      navigate(`/hospital-admin/staff/${staffId}`);
    } catch (error) {
      setMessage(error.message);
    }
  }

  return <AdminPage title="Edit Staff"><Card className="staff-card"><form onSubmit={submit}><Stack spacing={2}>
    <StaffFormFields mode="edit" values={profile} errors={errors} onChange={change} />
    {message && <Alert severity="error">{message}</Alert>}
    <Button type="submit" variant="contained">Save changes</Button>
  </Stack></form></Card></AdminPage>;
}
