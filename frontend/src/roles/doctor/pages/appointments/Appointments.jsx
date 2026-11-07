import './Appointments.css';

import { useMemo, useState } from 'react';
import { Clock3, XCircle, CalendarDays, CheckCircle2 } from 'lucide-react';

import { useDoctorPortal } from '../../context/DoctorPortalContext';
import {
  Panel,
  StatCard,
  PageFrame,
  SearchField,
  StatusBadge,
  PatientDetails,
} from '../../components/DoctorPortalPrimitives';

export default function Appointments() {
  const { appointments, patient, updateAppointment } = useDoctorPortal();
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState('All');
  const [selected, setSelected] = useState(null);
  const visible = useMemo(
    () =>
      appointments.filter(
        (item) =>
          (filter === 'All' ||
            item.status === filter ||
            (filter === 'Consultation' && item.type.includes('Consultation')) ||
            (filter === 'Follow-up' && item.type.includes('Follow-up'))) &&
          patient(item.patientId).name.toLowerCase().includes(query.toLowerCase())
      ),
    [appointments, filter, patient, query]
  );
  return (
    <PageFrame
      icon={CalendarDays}
      title="Appointments"
      subtitle="View and manage your assigned patient appointments"
    >
      <div className="doctor-appointment-toolbar">
        <div className="doctor-date-card">
          <strong>September 2025</strong>
          <span>Mon · 27 Sep</span>
          <b>Today</b>
        </div>
        <div className="doctor-appointment-tools">
          <div className="doctor-filter-pills">
            {['All', 'Consultation', 'Follow-up', 'Waiting', 'Completed'].map((item) => (
              <button
                key={item}
                className={filter === item ? 'active' : ''}
                onClick={() => setFilter(item)}
              >
                {item}
              </button>
            ))}
          </div>
          <SearchField
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search patient, phone or ID"
          />
          <div className="doctor-appointment-stats">
            <StatCard icon={CalendarDays} label="Total" value={appointments.length} tone="blue" />
            <StatCard
              icon={CheckCircle2}
              label="Completed"
              value={appointments.filter((item) => item.status === 'Completed').length}
              tone="green"
            />
            <StatCard
              icon={Clock3}
              label="Waiting"
              value={appointments.filter((item) => item.status === 'Waiting').length}
              tone="orange"
            />
            <StatCard
              icon={XCircle}
              label="Cancelled"
              value={appointments.filter((item) => item.status === 'Cancelled').length}
              tone="purple"
            />
          </div>
        </div>
      </div>
      <div className={`doctor-appointment-layout ${selected ? 'with-details' : ''}`}>
        <Panel kicker="Today, 27 September 2025" title="Appointments list">
          <div className="doctor-table-wrap">
            <table className="doctor-table doctor-appointments-table">
              <thead>
                <tr>
                  <th>Time</th>
                  <th>Patient</th>
                  <th>Age / gender</th>
                  <th>Reason</th>
                  <th>Room</th>
                  <th>Status</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {visible.map((item) => {
                  const current = patient(item.patientId);
                  return (
                    <tr key={item.id} className={selected === item.patientId ? 'selected' : ''}>
                      <td>{item.time}</td>
                      <td>
                        <strong>{current.name}</strong>
                        <small>{current.id}</small>
                      </td>
                      <td>
                        {current.age} / {current.gender}
                      </td>
                      <td>{item.reason}</td>
                      <td>{item.room}</td>
                      <td>
                        <StatusBadge>{item.status}</StatusBadge>
                      </td>
                      <td>
                        <button
                          className="doctor-row-action"
                          onClick={() => setSelected(item.patientId)}
                        >
                          View
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
            {!visible.length && (
              <div className="doctor-empty-state">No appointments match the selected filter.</div>
            )}
          </div>
        </Panel>
        {selected && <PatientDetails patientId={selected} onClose={() => setSelected(null)} />}
      </div>
      <div className="doctor-appointment-footer">
        Demo action:{' '}
        <button onClick={async () => { await updateAppointment(appointments[2].id, 'Completed'); }}>
          Mark next appointment completed
        </button>
      </div>
    </PageFrame>
  );
}
