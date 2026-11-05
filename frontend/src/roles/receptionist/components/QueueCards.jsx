import { Stethoscope } from 'lucide-react';

import { Alert } from '@mui/material';

import { Status } from './Shared';
import { today } from '../mock/seed';
import { person } from '../utils/display';
import { useDemo } from '../context/DemoContext';

export default function QueueCards({ doctorId = '', department = '' }) {
  const { state } = useDemo();
  const doctors = state.doctors.filter(
    (d) => (!doctorId || d.id === doctorId) && (!department || d.department === department)
  );
  return (
    <div className="rx-queue-grid">
      {!doctors.length && <Alert severity="info">No doctors match your filters.</Alert>}
      {doctors.map((d) => {
        const queue = state.appointments.filter((a) => a.doctorId === d.id && a.date === today());
        const serving = queue.find((a) => a.status === 'Serving');
        const waiting = queue.filter((a) => ['Checked-in', 'Late'].includes(a.status));
        return (
          <div key={d.id} className="rx-doctor-card">
            <div className="rx-flex">
              <div className="rx-icon-tile">
                <Stethoscope size={21} />
              </div>
              <div>
                <strong>{d.name}</strong>
                <small className="rx-subline">
                  {d.department} • Room {d.room}
                </small>
              </div>
            </div>
            <div className="rx-serving">
              <span>NOW SERVING</span>
              <b>{serving?.token || '—'}</b>
              <strong>
                {serving ? person(state, serving.patientId) : 'No active consultation'}
              </strong>
            </div>
            <div className="rx-flex rx-between">
              <span>
                Next <b>{waiting[0]?.token || '—'}</b>
              </span>
              <span>
                <b>{waiting.length}</b> waiting
              </span>
            </div>
            <div className="rx-space">
              <Status value={d.available ? 'Available' : 'Doctor unavailable'} />
            </div>
          </div>
        );
      })}
    </div>
  );
}
