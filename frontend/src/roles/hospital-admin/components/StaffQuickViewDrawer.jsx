import { Link } from 'react-router-dom';

import { Stack, Drawer, Button, Divider, Typography } from '@mui/material';

import { StaffStatusTimeline } from './StaffStatusTimeline';

export function StaffQuickViewDrawer({ staff, open, onClose }) {
  if (!staff) return null;
  const id = staff.staffId || staff.userId || staff.id;
  return <Drawer anchor="right" open={open} onClose={onClose} slotProps={{ paper: { sx: { width: { xs: '100%', sm: 440 }, p: 3 } } }}>
    <Typography variant="h6">Staff Quick View</Typography>
    <Typography variant="h5" sx={{ mt: 2 }}>{staff.staffName || `${staff.firstName || ''} ${staff.lastName || ''}`.trim()}</Typography>
    <Typography color="text.secondary">{staff.employeeCode || id}</Typography>
    <Divider sx={{ my: 2 }} />
    <Stack spacing={1}><Typography><b>Role:</b> {(staff.roleCodes || staff.roles || []).map((role) => role.name || role).join(', ') || staff.roleCode || 'Not provided'}</Typography><Typography><b>Branch:</b> {staff.branchName || 'Assigned branch'}</Typography><Typography><b>Access:</b> {staff.accountStatus || 'Not provisioned'}</Typography><Typography><b>Shift:</b> {staff.shiftName || 'No shift assigned'}</Typography></Stack>
    <StaffStatusTimeline status={staff.onboardingStatus || staff.status || 'DRAFT'} />
    <Stack direction="row" spacing={1} flexWrap="wrap"><Button component={Link} to={`/hospital-admin/staff/${id}`} onClick={onClose}>Profile</Button><Button component={Link} to={`/hospital-admin/access/${id}`} onClick={onClose}>Access</Button><Button component={Link} to={`/hospital-admin/shifts?staffId=${id}`} onClick={onClose}>Shifts</Button><Button component={Link} to={`/hospital-admin/checklists/${id}`} onClick={onClose}>Checklist</Button></Stack>
    <Button sx={{ mt: 2 }} onClick={onClose}>Close</Button>
  </Drawer>;
}
