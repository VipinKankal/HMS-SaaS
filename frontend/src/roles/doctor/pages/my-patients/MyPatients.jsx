import './MyPatients.css';

/* eslint-disable react/no-unescaped-entities */
import { useMemo, useState } from 'react';
import { Users, Activity } from 'lucide-react';

import { useDoctorPortal } from '../../context/DoctorPortalContext';
import { Panel, PageFrame, SearchField, StatusBadge, PatientDetails } from '../../components/DoctorPortalPrimitives';

export default function MyPatients() {
  const { patients, loading, error } = useDoctorPortal();
  const [query, setQuery] = useState('');
  const [tab, setTab] = useState('All Patients');
  const [selected, setSelected] = useState(null);

  const visible = useMemo(
    () =>
      patients.filter(
        (item) =>
          (tab === 'All Patients' ||
            (tab === 'Follow-up Due' && item.status === 'Review due') ||
            (tab === 'New Patients' && item.lastVisit.includes('Apr'))) &&
          `${item.name} ${item.phone} ${item.id}`.toLowerCase().includes(query.toLowerCase())
      ),
    [patients, query, tab]
  );

  if (loading) return <PageFrame title="Loading" subtitle="Fetching patients...">Loading...</PageFrame>;
  if (error) return <PageFrame title="Error" subtitle={error}>Unable to load patients.</PageFrame>;

  return (
    <PageFrame icon={Users} title="My Patients" subtitle="View and manage your patient information">
      <div className="doctor-patient-summary">
        <strong>
          {patients.length}<span>Total patients</span>
        </strong>
        <strong>
          12<span>Today's patients</span>
        </strong>
        <strong>
          3<span>New patients</span>
        </strong>
      </div>
      <div className="doctor-patient-tabs">
        {['All Patients', 'Follow-up Due', 'New Patients'].map((item) => (
          <button
            key={item}
            className={tab === item ? 'active' : ''}
            onClick={() => setTab(item)}
          >
            {item}
          </button>
        ))}
      </div>
      <div className={`doctor-patients-layout ${selected ? 'with-details' : ''}`}>
        <Panel title="Patient directory" kicker="Assigned panel">
          <div className="doctor-patient-filters">
            <SearchField value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search by name, mobile, ID or UHID" />
            <button>
              <Activity size={15} /> Filters
            </button>
          </div>
          <div className="doctor-table-wrap">
            <table className="doctor-table doctor-patients-table">
              <thead>
                <tr>
                  <th>#</th>
                  <th>Patient name</th>
                  <th>Age / gender</th>
                  <th>Mobile</th>
                  <th>Department</th>
                  <th>Last visit</th>
                  <th>Status</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {visible.map((item, index) => (
                  <tr key={item.id}>
                    <td>{index + 1}</td>
                    <td>
                      <strong>{item.name}</strong>
                      <small>{item.id}</small>
                    </td>
                    <td>{item.age} / {item.gender}</td>
                    <td>{item.phone}</td>
                    <td>{item.department}</td>
                    <td>{item.lastVisit}</td>
                    <td>
                      <StatusBadge>{item.status}</StatusBadge>
                    </td>
                    <td>
                      <button className="doctor-row-action" onClick={() => setSelected(item.id)}>
                        View
                      </button>
                    </td>
                  </tr>
                ))}
                {!visible.length && (
                  <tr>
                    <td colSpan={8}>No patients match the selected filter.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </Panel>
        {selected && <PatientDetails patientId={selected} onClose={() => setSelected(null)} />}
      </div>
    </PageFrame>
  );
}
