import './styles/globals.css';

<<<<<<< HEAD
import { Outlet } from 'react-router-dom';

import { HospitalRoleGuard } from '../../components/HospitalRoleGuard';
=======
import { useState } from 'react';
import Badge from '@mui/material/Badge';
import Avatar from '@mui/material/Avatar';
import Button from '@mui/material/Button';
import Drawer from '@mui/material/Drawer';
import { Bell, LogOut } from 'lucide-react';
import TextField from '@mui/material/TextField';
import IconButton from '@mui/material/IconButton';
import Autocomplete from '@mui/material/Autocomplete';
import { Outlet, useNavigate } from 'react-router-dom';

import DemoTools from './components/DemoTools';
import { Iconify } from '../../components/iconify';
import { DashboardLayout } from '../../layouts/dashboard';
import { useDemo, DemoProvider } from './context/DemoContext';
import { HospitalRoleGuard } from '../../components/HospitalRoleGuard';
import { HospitalLogoutDialog } from '../../components/HospitalLogoutDialog';

const receptionistNavData = [
  ['Dashboard', '/receptionist/dashboard', 'solar:widget-5-bold-duotone'],
  ['Patients', '/receptionist/patients', 'solar:users-group-rounded-bold-duotone'],
  ['Patient Registration', '/receptionist/patient-registration', 'solar:user-plus-bold-duotone'],
  ['Appointments', '/receptionist/appointments', 'solar:calendar-bold-duotone'],
  ['Doctor Auto Schedule', '/receptionist/doctor-auto-schedule', 'solar:calendar-date-bold-duotone'],
  ['Live Queue', '/receptionist/live-queue', 'solar:sort-by-time-bold-duotone'],
  ['Billing & Payments', '/receptionist/billing-payments', 'solar:card-bold-duotone'],
  ['IPD Admission & Discharge', '/receptionist/ipd-admission-discharge', 'solar:bed-bold-duotone'],
  ['Tasks & Handover', '/receptionist/tasks-handover', 'solar:clipboard-list-bold-duotone'],
  ['Profile & Security', '/receptionist/profile-security', 'solar:shield-check-bold-duotone'],
].map(([title, path, icon]) => ({ title, path, icon: <Iconify icon={icon} /> }));

function PatientSearchControl() {
  const { state } = useDemo();
  const navigate = useNavigate();
  return <Autocomplete size="small" options={state.patients} sx={{ width: { xs: 180, sm: 280, md: 360 } }} getOptionLabel={(patient) => `${patient.name} · ${patient.id} · ${patient.mobile}`} onChange={(_, patient) => patient && navigate(`/receptionist/patients?patient=${patient.id}`)} renderInput={(params) => <TextField {...params} placeholder="Search patient by name, ID or mobile" aria-label="Global patient search" />} />;
}

function ReceptionistNotificationControl() {
  const { state, act } = useDemo();
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  return <>
    <IconButton aria-label="Open notifications" onClick={() => setNotificationsOpen(true)}><Badge badgeContent={state.notifications.filter((item) => !item.read).length} color="error"><Bell size={21} /></Badge></IconButton>
    <Drawer anchor="right" open={notificationsOpen} onClose={() => setNotificationsOpen(false)}>
      <div style={{ width: 360, maxWidth: '90vw', padding: 24 }}>
        <h2 style={{ marginTop: 0 }}>Notifications</h2>
        <Button onClick={async () => { await act('read'); }}>Mark all as read</Button>
        {state.notifications.map((item) => <button type="button" key={item.id} onClick={async () => { await act('read', { id: item.id }); }} style={{ display: 'block', width: '100%', padding: '12px 0', border: 0, borderBottom: '1px solid #edf2f3', background: 'transparent', textAlign: 'left' }}><strong>{item.text}</strong><br /><small>{item.read ? 'Read' : 'Unread · click to mark read'}</small></button>)}
      </div>
    </Drawer>
  </>;
}

function ReceptionistAccountControl() {
  const navigate = useNavigate();
  const [logoutOpen, setLogoutOpen] = useState(false);
  return <><IconButton aria-label="Profile and security" onClick={() => navigate('/receptionist/profile-security')}><Avatar sx={{ width: 34, height: 34, bgcolor: 'primary.lighter', color: 'primary.dark', fontSize: 14 }}>AD</Avatar></IconButton><IconButton aria-label="Logout" onClick={() => setLogoutOpen(true)}><LogOut size={18} /></IconButton>{logoutOpen && <HospitalLogoutDialog role="RECEPTIONIST" onCancel={() => setLogoutOpen(false)} />}</>;
}

function DemoToolsControl() {
  const [toolsOpen, setToolsOpen] = useState(false);
  return <><Button size="small" color="success" onClick={() => setToolsOpen(true)}>Demo Tools</Button><DemoTools open={toolsOpen} onClose={() => setToolsOpen(false)} /></>;
}

function ReceptionistShell() {
  return <DashboardLayout navData={receptionistNavData} hideWorkspaces searchControl={<><PatientSearchControl /><DemoToolsControl /></>} notificationControl={<ReceptionistNotificationControl />} accountControl={<ReceptionistAccountControl />}>
    <Outlet />
  </DashboardLayout>;
}
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548

export function ReceptionistLayout() {
  return (
    <HospitalRoleGuard role="RECEPTIONIST">
      <Outlet />
    </HospitalRoleGuard>
  );
}
