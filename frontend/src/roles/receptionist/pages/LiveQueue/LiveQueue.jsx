import './LiveQueue.css';

import { useState } from 'react';
import { Alert, Button } from '@mui/material';

import { doctorName } from '../../utils/display';
import { useDemo } from '../../context/DemoContext';
import QueueCards from '../../components/QueueCards';
import { today, departments } from '../../mock/seed';
import {
  Page,
  Panel,
  Select,
  Status,
  Timeline,
  DataTable,
  DetailDialog,
  PatientLabel,
} from '../../components/Shared';

export default function LiveQueue() {
  const { state: s, act } = useDemo();
  const [doctor, setDoctor] = useState('');
  const [department, setDepartment] = useState('');
  const [status, setStatus] = useState('');
  const [selected, setSelected] = useState(null);
  return (
    <Page title="Live queue" subtitle="A shared view of today’s patient flow, doctor by doctor.">
      <div className="rx-queue-toolbar">
        <Select
          label="Doctor"
          value={doctor}
          onChange={setDoctor}
          options={[
            { value: '', label: 'All doctors' },
            ...s.doctors.map((d) => ({ value: d.id, label: d.name })),
          ]}
        />
        <Select
          label="Department"
          value={department}
          onChange={setDepartment}
          options={[{ value: '', label: 'All departments' }, ...departments]}
        />
      </div>
      <Alert severity="info" sx={{ mb: 3 }}>
        Consultation completion and calling the next token belong to doctors. Use the labeled Demo
        Tools drawer to emulate these events.
      </Alert>
      <Panel title="Doctor-wise queues">
        <QueueCards doctorId={doctor} department={department} />
      </Panel>
      <Panel title="Patient queue status">
        <DataTable
          rows={s.appointments
            .filter(
              (a) =>
                a.date === today() &&
                a.status !== 'Cancelled' &&
                (!doctor || a.doctorId === doctor) &&
                (!department ||
                  s.doctors.find((d) => d.id === a.doctorId)?.department === department) &&
                (!status || a.status === status)
            )
            .map((a) => ({
              ...a,
              patient: s.patients.find((p) => p.id === a.patientId)?.name,
              doctor: doctorName(s, a.doctorId),
            }))}
          filters={
            <Select
              label="Queue status"
              value={status}
              onChange={setStatus}
              options={[
                { value: '', label: 'All statuses' },
                'Booked',
                'Checked-in',
                'Serving',
                'Late',
                'Missed',
                'Completed',
              ]}
            />
          }
          columns={[
            { key: 'token', label: 'Token' },
            { key: 'patient', label: 'Patient', render: (a) => <PatientLabel id={a.patientId} /> },
            { key: 'doctor', label: 'Doctor' },
            { key: 'time', label: 'Slot' },
            { key: 'status', label: 'Status', render: (a) => <Status value={a.status} /> },
            {
              key: 'action',
              label: 'Reception desk',
              sort: false,
              render: (a) => (
                <div className="rx-actions">
                  <Button onClick={() => setSelected(a.id)}>Timeline</Button>
                  {['Checked-in', 'Late'].includes(a.status) && (
                    <Button onClick={async () => { await act('appointment', { id: a.id, status: 'Missed' }); }}>
                      Mark missed arrival
                    </Button>
                  )}
                </div>
              ),
            },
          ]}
        />
      </Panel>
      {selected && (
        <DetailDialog open title="Queue status timeline" onClose={() => setSelected(null)}>
          <Timeline rows={s.appointments.find((a) => a.id === selected)?.timeline} />
        </DetailDialog>
      )}
    </Page>
  );
}
