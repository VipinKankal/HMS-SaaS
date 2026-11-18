import { Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, TextField } from '@mui/material';
import { useState } from 'react';

export function StaffAccountStatus({ value, onChange, disabled }) {
  const [open, setOpen] = useState(false);
  const [reason, setReason] = useState('');
  const next = value === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
  return <>
    <Button variant="outlined" disabled={disabled} onClick={() => setOpen(true)}>{next === 'ACTIVE' ? 'Activate' : 'Deactivate'}</Button>
    <Chip label={value || 'UNKNOWN'} color={value === 'ACTIVE' ? 'success' : 'warning'} size="small" />
    <Dialog open={open} onClose={() => setOpen(false)}><DialogTitle>Change account status</DialogTitle><DialogContent><TextField autoFocus fullWidth required margin="dense" label="Reason" value={reason} onChange={(event) => setReason(event.target.value)} /></DialogContent><DialogActions><Button onClick={() => setOpen(false)}>Cancel</Button><Button variant="contained" disabled={!reason.trim()} onClick={() => { onChange({ status: next, reason: reason.trim() }); setOpen(false); setReason(''); }}>Confirm</Button></DialogActions></Dialog>
  </>;
}
