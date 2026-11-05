import './DoctorAutoSchedule.css';

import { useState } from 'react';

import { Alert, Button, TextField } from '@mui/material';

import { useDemo } from '../../context/DemoContext';
import { money, person } from '../../utils/display';
import { today, departments } from '../../mock/seed';
import { Page, Panel, Select, Status, DataTable, DetailDialog } from '../../components/Shared';

export default function DoctorAutoSchedule() {
  const { state: s } = useDemo();
  const [department, setDepartment] = useState('');
  const [availability, setAvailability] = useState('');
  const [date, setDate] = useState(today());
  const [selected, setSelected] = useState(null);
  const rows = s.doctors
    .filter(
      (d) =>
        (!department || d.department === department) &&
        (!availability || String(d.available) === availability)
    )
    .map((d) => {
      const bookings = s.appointments.filter(
        (a) => a.doctorId === d.id && a.date === date && a.status !== 'Cancelled'
      );
      return {
        ...d,
        booked: bookings.length,
        remaining: d.available ? Math.max(0, d.capacity - bookings.length) : 0,
        conflicts: bookings.filter((a, i) => bookings.some((b, j) => j !== i && a.time === b.time))
          .length,
      };
    });
  return (
    <Page
      title="Doctor auto schedule"
      subtitle="Availability, room assignments and slot capacity at a glance."
    >
      <Alert severity="info" sx={{ mb: 3 }}>
        Receptionists can view schedules. Doctor leave and availability events are simulated through
        Demo Tools.
      </Alert>
      <Panel title="Doctor availability" subtitle="Shift 09:00–17:00 • 15-minute appointment slots">
        <DataTable
          rows={rows}
          filters={
            <>
              <Select
                label="Department"
                value={department}
                onChange={setDepartment}
                options={[{ value: '', label: 'All departments' }, ...departments]}
              />
              <Select
                label="Availability"
                value={availability}
                onChange={setAvailability}
                options={[
                  { value: '', label: 'All statuses' },
                  { value: 'true', label: 'Available' },
                  { value: 'false', label: 'On leave' },
                ]}
              />
              <TextField
                size="small"
                label="Schedule date"
                type="date"
                value={date}
                onChange={(e) => setDate(e.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
              />
            </>
          }
          columns={[
            { key: 'name', label: 'Doctor' },
            { key: 'department', label: 'Department' },
            { key: 'room', label: 'Room' },
            { key: 'shift', label: 'Shift timing' },
            { key: 'booked', label: 'Booked', render: (d) => `${d.booked} / ${d.capacity}` },
            { key: 'remaining', label: 'Remaining' },
            { key: 'fee', label: 'Consultation fee', render: (d) => money(d.fee) },
            {
              key: 'available',
              label: 'Status',
              render: (d) => <Status value={d.available ? 'Available' : 'Doctor unavailable'} />,
            },
            {
              key: 'conflicts',
              label: 'Conflicts',
              render: (d) => (d.conflicts ? <Status value={`${d.conflicts} conflicts`} /> : 'None'),
            },
            {
              key: 'slots',
              label: '',
              sort: false,
              render: (d) => <Button onClick={() => setSelected(d)}>View slots</Button>,
            },
          ]}
        />
      </Panel>
      {selected && (
        <DetailDialog open title={`${selected.name} • ${date}`} onClose={() => setSelected(null)}>
          <div className="rx-slot-grid">
            {Array.from({ length: 32 }, (_, i) => {
              const time = `${String(9 + Math.floor(i / 4)).padStart(2, '0')}:${String((i % 4) * 15).padStart(2, '0')}`;
              const a = s.appointments.find(
                (x) =>
                  x.doctorId === selected.id &&
                  x.date === date &&
                  x.time === time &&
                  x.status !== 'Cancelled'
              );
              return (
                <div className={`rx-slot ${a ? 'booked' : ''}`} key={time}>
                  <b>{time}</b>
                  <span>
                    {!selected.available ? 'On leave' : a ? person(s, a.patientId) : 'Available'}
                  </span>
                </div>
              );
            })}
          </div>
        </DetailDialog>
      )}
    </Page>
  );
}
