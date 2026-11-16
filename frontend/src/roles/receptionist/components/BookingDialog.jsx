import { useState } from 'react';
import { Alert, Button, TextField } from '@mui/material';

import { today } from '../mock/seed';
import { money } from '../utils/display';
import { useDemo } from '../context/DemoContext';
import { Select, DetailDialog, PatientPicker } from './Shared';

export default function BookingDialog({ patientId = '', followup, onClose, onBooked }) {
  const { state, act } = useDemo();
  const [data, setData] = useState({
    patientId: followup?.patientId || patientId,
    doctorId: followup?.doctorId || '',
    date: today(),
    time: '16:30',
    type: followup ? 'Follow-up' : 'Walk-in',
    followupId: followup?.id,
  });
  const change = (key, value) => setData((d) => ({ ...d, [key]: value }));
  const doctor = state.doctors.find((d) => d.id === data.doctorId);
  const slots = Array.from(
    { length: 32 },
    (_, i) =>
      `${String(9 + Math.floor(i / 4)).padStart(2, '0')}:${String((i % 4) * 15).padStart(2, '0')}`
  );
  const booked = state.appointments.filter(
    (a) => a.doctorId === data.doctorId && a.date === data.date && a.status !== 'Cancelled'
  );
  return (
    <DetailDialog
      open
      title="Book appointment • existing patients only"
      onClose={onClose}
      actions={
        <Button
          variant="contained"
          onClick={async () => {
            const response = await act('book', data);
            if (response.ok) {
              onClose();
              onBooked?.(response.result);
            }
          }}
        >
          Confirm appointment
        </Button>
      }
    >
      <div className="rx-form-grid">
        <div className="rx-full">
          <PatientPicker value={data.patientId} onChange={(v) => change('patientId', v)} />
        </div>
        <Select
          label="Doctor"
          value={data.doctorId}
          onChange={(v) => change('doctorId', v)}
          options={state.doctors.map((d) => ({
            value: d.id,
            label: `${d.name} • ${d.department}${!d.available ? ' • On leave' : ''}`,
          }))}
        />
        <TextField
          label="Appointment date"
          type="date"
          value={data.date}
          onChange={(e) => change('date', e.target.value)}
          slotProps={{ inputLabel: { shrink: true }, htmlInput: { min: today() } }}
        />
        <Select
          label="Time slot"
          value={data.time}
          onChange={(v) => change('time', v)}
          options={slots.map((time) => ({
            value: time,
            label: `${time}${booked.some((a) => a.time === time) ? ' • Booked' : ' • Available'}`,
          }))}
        />
        <Select
          label="Visit type"
          value={data.type}
          onChange={(v) => change('type', v)}
          options={['Walk-in', 'Repeat visit', 'Follow-up', 'Referral']}
        />
      </div>
      {doctor && (
        <Alert severity={doctor.available ? 'info' : 'warning'} sx={{ mt: 2 }}>
          {doctor.available ? 'Available' : 'On leave / unavailable'} • Room {doctor.room} •{' '}
          {booked.length}/{doctor.capacity} booked • Fee{' '}
          {money(followup?.eligibility === 'Free' ? 0 : doctor.fee)}
        </Alert>
      )}
      <p className="rx-muted">
        After confirmation, record consultation payment and check in to generate the token.
        Duplicate slots and full schedules are blocked.
      </p>
    </DetailDialog>
  );
}
