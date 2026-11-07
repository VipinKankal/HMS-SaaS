import { useState } from 'react';
import { X } from 'lucide-react';
import { Alert, Button, Drawer, IconButton } from '@mui/material';

import { Select } from './Shared';
import { person } from '../utils/display';
import { useDemo } from '../context/DemoContext';

export default function DemoTools({ open, onClose }) {
  const { state, act, reset } = useDemo();
  const [event, setEvent] = useState('admission');
  const [id, setId] = useState('');
  const [confirmReset, setConfirmReset] = useState(false);
  const rows =
    event === 'admission'
      ? state.requests
          .filter((r) => r.status === 'Pending Approval')
          .map((r) => ({
            value: r.id,
            label: `${r.id} • ${person(state, r.patientId)} • ${r.ward}`,
          }))
      : ['clinical', 'clearance'].includes(event)
        ? state.ipd
            .filter((r) => r.status === 'Admitted')
            .map((r) => ({ value: r.id, label: `${r.id} • ${person(state, r.patientId)}` }))
        : event === 'release'
          ? state.beds
              .filter((b) => b.status === 'Cleaning Pending')
              .map((b) => ({ value: b.id, label: `${b.id} • ${b.ward}` }))
          : state.doctors.map((d) => ({
              value: d.id,
              label: `${d.name} • ${d.available ? 'Available' : 'Unavailable'}`,
            }));
  return (
    <Drawer anchor="right" open={open} onClose={onClose}>
      <div className="rx-drawer">
        <div className="rx-flex rx-between">
          <h2>Demo Event Simulator</h2>
          <IconButton aria-label="Close demo tools" onClick={onClose}>
            <X />
          </IconButton>
        </div>
        <Alert severity="warning">
          Demo Tools only. These events emulate authorized doctor, billing and housekeeping staff.
          They are not Receptionist permissions.
        </Alert>
        <Select
          label="Authorized event"
          value={event}
          onChange={(v) => {
            setEvent(v);
            setId('');
          }}
          options={[
            { value: 'admission', label: 'Approve admission & assign available bed' },
            { value: 'clinical', label: 'Doctor approves discharge' },
            { value: 'clearance', label: 'Authorized billing clearance' },
            { value: 'release', label: 'Cleaning complete & release bed' },
            { value: 'queue', label: 'Doctor completes / calls next patient' },
            { value: 'availability', label: 'Toggle doctor availability / leave' },
          ]}
        />
        <Select label="Target record" value={id} onChange={setId} options={rows} />
        {!rows.length && <Alert severity="info">No eligible records for this event.</Alert>}
        <Button
          variant="contained"
          disabled={!id}
          onClick={async () => {
            if (await act(event, { id }, true)) setId('');
          }}
        >
          Simulate authorized event
        </Button>
        <hr />
        <h3>Reset demo workspace</h3>
        <p className="rx-muted">
          Restore all seed records and discard changes saved in this browser.
        </p>
        {confirmReset ? (
          <div className="rx-flex">
            <Button
              color="error"
              variant="contained"
              onClick={() => {
                reset();
                setConfirmReset(false);
                setId('');
              }}
            >
              Confirm reset
            </Button>
            <Button onClick={() => setConfirmReset(false)}>Keep changes</Button>
          </div>
        ) : (
          <Button color="error" variant="outlined" onClick={() => setConfirmReset(true)}>
            Reset demo data
          </Button>
        )}
      </div>
    </Drawer>
  );
}
