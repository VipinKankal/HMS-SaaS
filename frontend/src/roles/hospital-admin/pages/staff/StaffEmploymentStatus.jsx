import { Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, TextField } from '@mui/material';
import { useState } from 'react';

export function StaffEmploymentStatus({ value, onChange }) {
  const [open, setOpen] = useState(false);
  const [status, setStatus] = useState(value === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE');
  const [reason, setReason] = useState('');
  function begin() {
    setStatus(value === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE');
    setReason('');
    setOpen(true);
  }
  return <>
    <Button variant="outlined" onClick={begin}>Change employment status</Button>
    <Dialog open={open} onClose={() => setOpen(false)}>
      <DialogTitle>Change employment status</DialogTitle>
      <DialogContent>
        <TextField select fullWidth margin="dense" label="New status" value={status} onChange={(event) => setStatus(event.target.value)}>
          <MenuItem value="ACTIVE">Active</MenuItem><MenuItem value="INACTIVE">Inactive</MenuItem>
        </TextField>
        <TextField autoFocus fullWidth required margin="dense" label="Mandatory reason" value={reason} onChange={(event) => setReason(event.target.value)} />
      </DialogContent>
      <DialogActions><Button onClick={() => setOpen(false)}>Cancel</Button><Button variant="contained" disabled={!reason.trim()} onClick={() => { onChange({ status, reason: reason.trim() }); setOpen(false); }}>Confirm</Button></DialogActions>
    </Dialog>
  </>;
}
