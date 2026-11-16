import './Dashboard.css';
import './DashboardModal.css';

import { useState } from 'react';
import { Users, Activity, CalendarDays, ClipboardList } from 'lucide-react';

import { useDoctorPortal } from '../../context/DoctorPortalContext';
import { Panel, StatCard, PageFrame, StatusBadge, PatientDetails } from '../../components/DoctorPortalPrimitives';

export default function Dashboard() {
  const { appointments, patients, patient, loading, error } = useDoctorPortal();
  const [selected, setSelected] = useState(null);
  const getPatient = (id) => patient(id);
  if (loading) return <PageFrame title="Loading" subtitle="Fetching doctor data...">Loading...</PageFrame>;
  if (error) return <PageFrame title="Error" subtitle={error}>Unable to load data.</PageFrame>;
  return <PageFrame title="Good morning, Dr. Rajesh" subtitle="Clinical overview for City Care Hospital · Main Branch" action={<button className="doctor-primary-button">+ New appointment</button>}>
    <div className="doctor-dashboard-stats"><StatCard icon={Users} label="Total patients today" value="48" tone="green" /><StatCard icon={CalendarDays} label="Appointments today" value="42" tone="blue" /><StatCard icon={ClipboardList} label="Pending consultations" value="6" tone="orange" /><StatCard icon={Activity} label="Completed consultations" value="36" tone="purple" /></div>
    <div className="doctor-dashboard-grid">
      <div className="doctor-dashboard-main"><Panel kicker="Your schedule" title="Today's appointments"><div className="doctor-table-wrap"><table className="doctor-table"><thead><tr><th>Time</th><th>Patient</th><th>Type</th><th>Room</th><th>Status</th><th /></tr></thead><tbody>{appointments.slice(0, 5).map((item) => <tr key={item.id}><td>{item.time}</td><td><strong>{getPatient(item.patientId).name}</strong><small>{item.patientId}</small></td><td>{item.type}</td><td>{item.room}</td><td><StatusBadge>{item.status}</StatusBadge></td><td><button className="doctor-row-action" onClick={() => setSelected(item.patientId)}>View</button></td></tr>)}</tbody></table></div></Panel><Panel kicker="Clinical insights" title="OPD patient trend"><div className="doctor-trend"><div className="doctor-trend-bars">{[42, 56, 48, 67, 52, 76, 63, 84, 72].map((height, index) => <span key={index} style={{ height: `${height}%` }} />)}</div><div className="doctor-trend-labels"><span>9 AM</span><span>11 AM</span><span>1 PM</span><span>3 PM</span><span>5 PM</span></div></div></Panel></div>
      <aside className="doctor-dashboard-side"><Panel kicker="Live updates" title="Patient queue"><div className="doctor-queue-list">{appointments.slice(1, 5).map((item, index) => <div className="doctor-queue-row" key={item.id}><strong>OPD-{String(index + 12).padStart(3, '0')}</strong><div><b>{getPatient(item.patientId).name}</b><span>{getPatient(item.patientId).department}</span></div><StatusBadge>{index === 0 ? 'In Room' : item.status}</StatusBadge></div>)}</div></Panel><Panel kicker="Coming up" title="Next follow-ups"><div className="doctor-followups">{patients.slice(0, 4).map((item, index) => <p key={item.id}><span>{item.name}<small>{index + 27} Apr 2025 · {item.department}</small></span><StatusBadge>{index % 2 ? 'Pending' : 'Confirmed'}</StatusBadge></p>)}</div></Panel></aside>
      {selected && <div className="doctor-patient-modal-backdrop" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget) setSelected(null); }}><div className="doctor-patient-modal" role="dialog" aria-modal="true" aria-label="Patient details"><PatientDetails patientId={selected} onClose={() => setSelected(null)} /></div></div>}
    </div>
  </PageFrame>;
}
