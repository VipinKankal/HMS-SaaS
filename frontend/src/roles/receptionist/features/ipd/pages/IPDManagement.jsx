import '../styles/IPDManagement.css';

import { useMemo, useState, useEffect } from 'react';
import { Plus, LogOut, DoorOpen, BedDouble, Building2, AlertCircle, ArrowRightLeft } from 'lucide-react';

import { IPDTransferForm } from '../forms/IPDTransferForm';
import { IPDAdmissionForm } from '../forms/IPDAdmissionForm';
import { IPDDischargeForm } from '../forms/IPDDischargeForm';
import { fetchBeds, fetchPatient, fetchAdmissions, fetchActiveBedAssignment } from '../services/ipdApi';

const nameOf = (patient) =>
  [patient?.firstName, patient?.middleName, patient?.lastName].filter(Boolean).join(' ') || 'Patient';
const bedStatus = (bed) => String(bed.status || '').toUpperCase();
const admissionDate = (admission) =>
  admission.admittedAt ? new Date(admission.admittedAt).toLocaleString() : '—';

export function IPDManagement({
  onToast,
  section,
  onSectionChange,
  canTransfer = false,
  canAdmit = false,
  canDischarge = false,
  canViewDischarges = false,
  canViewPatientIdentifiers = false,
  sessionRole = 'RECEPTIONIST',
}) {
  const [beds, setBeds] = useState([]);
  const [admissions, setAdmissions] = useState([]);
  const [discharges, setDischarges] = useState([]);
  const [patientsById, setPatientsById] = useState({});
  const [assignmentsByAdmission, setAssignmentsByAdmission] = useState({});
  const [view, setView] = useState('Wards');
  const [action, setAction] = useState(null);
  const [selectedAdmission, setSelectedAdmission] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    Promise.all([
      fetchBeds(sessionRole),
      fetchAdmissions({ status: 'ADMITTED' }, sessionRole),
      canViewDischarges
        ? fetchAdmissions({ status: 'DISCHARGED' }, sessionRole)
        : Promise.resolve([]),
    ])
      .then(async ([bedRows, admissionRows, dischargeRows]) => {
        if (!active) return;
        const patientIds = canViewPatientIdentifiers
          ? [...new Set([...admissionRows, ...dischargeRows].map((row) => row.patientId))]
          : [];
        const [patientRows, assignmentRows] = await Promise.all([
          Promise.all(patientIds.map((id) => fetchPatient(id, sessionRole))),
          Promise.all(admissionRows.map(async (admission) => [
            admission.id,
            await fetchActiveBedAssignment(admission.id, sessionRole),
          ])),
        ]);
        if (!active) return;
        setBeds(bedRows);
        setAdmissions(admissionRows);
        setDischarges(dischargeRows);
        setPatientsById(Object.fromEntries(patientRows.map((patient) => [patient.id, patient])));
        setAssignmentsByAdmission(Object.fromEntries(assignmentRows));
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'IPD records could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [reloadKey, canViewDischarges, canViewPatientIdentifiers, sessionRole]);

  const availableBeds = beds.filter((bed) => bedStatus(bed) === 'AVAILABLE');
  const occupiedBeds = beds.filter((bed) => bedStatus(bed) === 'OCCUPIED');
  const wardRows = useMemo(() => {
    const groups = new Map();
    beds.forEach((bed) => {
      const name = bed.wardName || bed.wardId || 'Ward';
      const row = groups.get(name) || { name, rooms: new Set(), total: 0, occupied: 0, available: 0 };
      row.rooms.add(bed.roomId);
      row.total += 1;
      if (bedStatus(bed) === 'OCCUPIED') row.occupied += 1;
      if (bedStatus(bed) === 'AVAILABLE') row.available += 1;
      groups.set(name, row);
    });
    return [...groups.values()].map((row) => ({ ...row, rooms: row.rooms.size }));
  }, [beds]);
  const roomRows = useMemo(() => {
    const groups = new Map();
    beds.forEach((bed) => {
      const key = `${bed.wardId}|${bed.roomId}`;
      const row = groups.get(key) || {
        ward: bed.wardName || bed.wardId || 'Ward',
        room: bed.roomNumber || bed.roomId || '—',
        total: 0,
        occupied: 0,
        available: 0,
      };
      row.total += 1;
      if (bedStatus(bed) === 'OCCUPIED') row.occupied += 1;
      if (bedStatus(bed) === 'AVAILABLE') row.available += 1;
      groups.set(key, row);
    });
    return [...groups.values()];
  }, [beds]);

  function completeAction() {
    setAction(null);
    setReloadKey((key) => key + 1);
  }

  if (action === 'admit') {
    return <IPDAdmissionForm onCancel={() => setAction(null)} onSubmit={completeAction} onToast={onToast} />;
  }
  if (action === 'discharge') {
    return <IPDDischargeForm onCancel={() => setAction(null)} onSubmit={completeAction} onToast={onToast} />;
  }
  if (action === 'transfer' && selectedAdmission && canTransfer) {
    return (
      <IPDTransferForm
        admission={selectedAdmission}
        patient={patientsById[selectedAdmission.patientId]}
        sessionRole={sessionRole}
        onCancel={() => setAction(null)}
        onSubmit={completeAction}
        onToast={onToast}
      />
    );
  }

  return (
    <section className="ipd-page" aria-labelledby="ipd-title">
      <div className="ipd-page-heading">
        <div>
          <div className="eyebrow">INPATIENT SERVICES <span className="live-dot" /> LIVE CENSUS</div>
          <h1 id="ipd-title">IPD Management</h1>
          <p className="welcome-sub">Ward, bed, admission, and discharge records from the hospital.</p>
        </div>
        <div className="ipd-actions">
          {canDischarge && <button className="ipd-discharge-button" onClick={() => setAction('discharge')} disabled={!admissions.length}><LogOut size={15} /> Discharge</button>}
          {canAdmit && <button className="primary-action" onClick={() => setAction('admit')} disabled={!availableBeds.length}><Plus size={16} /> Add admission</button>}
        </div>
      </div>

      <div className="ipd-section-tabs" role="tablist" aria-label="IPD management sections">
        <button role="tab" aria-selected={section === 'availability'} className={section === 'availability' ? 'selected' : ''} onClick={() => onSectionChange('availability')}>Ward &amp; bed availability</button>
        <button role="tab" aria-selected={section === 'admissions'} className={section === 'admissions' ? 'selected' : ''} onClick={() => onSectionChange('admissions')}>Admissions <span>{admissions.length}</span></button>
        {canViewDischarges && <button role="tab" aria-selected={section === 'discharges'} className={section === 'discharges' ? 'selected' : ''} onClick={() => onSectionChange('discharges')}>Discharges <span>{discharges.length}</span></button>}
      </div>

      {error && <div className="ipd-discharge-error" role="alert"><AlertCircle size={15} />{error}<button type="button" onClick={() => setReloadKey((key) => key + 1)}>Retry</button></div>}
      {loading && <p className="ipd-discharge-feedback" role="status">Loading live IPD records…</p>}

      {section === 'availability' && (
        <>
          <section className="ipd-metrics" aria-label="Inpatient capacity summary">
            <article><div className="ipd-metric-icon"><Building2 size={17} /></div><div><span>Wards</span><strong>{wardRows.length}</strong></div></article>
            <article><div className="ipd-metric-icon"><DoorOpen size={17} /></div><div><span>Rooms</span><strong>{roomRows.length}</strong></div></article>
            <article><div className="ipd-metric-icon"><BedDouble size={17} /></div><div><span>Occupied beds</span><strong>{occupiedBeds.length}<small> / {beds.length}</small></strong></div></article>
            <article className="ipd-available-metric"><div className="ipd-metric-icon"><BedDouble size={17} /></div><div><span>Available beds</span><strong>{availableBeds.length}</strong></div></article>
          </section>
          <section className="appointments-panel ipd-inventory-panel">
            <div className="panel-heading">
              <div><div className="heading-title"><h2>Ward &amp; bed availability</h2></div><p>Current configured beds and their server-reported status.</p></div>
              <div className="ipd-view-tabs" role="tablist" aria-label="Availability view">
                {['Wards', 'Rooms', 'Beds'].map((item) => <button key={item} role="tab" aria-selected={view === item} className={view === item ? 'selected' : ''} onClick={() => setView(item)}>{item}</button>)}
              </div>
            </div>
            <div className="ipd-table-wrap">
              {view === 'Wards' && <table><thead><tr><th>WARD</th><th>ROOMS</th><th>BEDS</th><th>OCCUPIED</th><th>AVAILABLE</th></tr></thead><tbody>{wardRows.map((ward) => <tr key={ward.name}><td><strong>{ward.name}</strong></td><td>{ward.rooms}</td><td>{ward.total}</td><td>{ward.occupied}</td><td>{ward.available}</td></tr>)}</tbody></table>}
              {view === 'Rooms' && <table><thead><tr><th>WARD</th><th>ROOM</th><th>BEDS</th><th>OCCUPIED</th><th>AVAILABLE</th></tr></thead><tbody>{roomRows.map((room) => <tr key={`${room.ward}-${room.room}`}><td>{room.ward}</td><td><strong>{room.room}</strong></td><td>{room.total}</td><td>{room.occupied}</td><td>{room.available}</td></tr>)}</tbody></table>}
              {view === 'Beds' && <table><thead><tr><th>WARD</th><th>ROOM</th><th>BED</th><th>STATUS</th></tr></thead><tbody>{beds.map((bed) => <tr key={bed.id}><td>{bed.wardName || bed.wardId}</td><td>{bed.roomNumber || bed.roomId}</td><td><strong>{bed.bedNumber}</strong></td><td><span className={`ipd-status ${bedStatus(bed) === 'AVAILABLE' ? 'available' : 'occupied'}`}><i />{bed.status}</span></td></tr>)}</tbody></table>}
              {!loading && !error && beds.length === 0 && <p className="ipd-empty-state">No beds are configured for this branch.</p>}
            </div>
            <div className="ipd-table-footer"><span>Showing <strong>{beds.length}</strong> beds</span></div>
          </section>
        </>
      )}

      {section === 'admissions' && (
        <section className="appointments-panel ipd-inventory-panel">
          <div className="panel-heading"><div><div className="heading-title"><h2>Active admissions</h2><span className="today-pill">{admissions.length} records</span></div><p>Current admissions returned by the hospital system.</p></div></div>
          {!canTransfer && <p className="ipd-discharge-note">Bed transfers are restricted for your account.</p>}
          <div className="ipd-table-wrap"><table><thead><tr><th>ADMISSION</th><th>PATIENT</th><th>ADMITTED</th><th>WARD / ROOM / BED</th><th>STATUS</th>{canTransfer && <th>ACTIONS</th>}</tr></thead><tbody>
            {admissions.map((admission) => {
              const bedId = assignmentsByAdmission[admission.id]?.bedId;
              const bed = beds.find((row) => row.id === bedId);
              const currentPlacement = bed
                ? `${bed.wardName || bed.wardId || 'Ward'} · ${bed.roomNumber || bed.roomId || '—'} · ${bed.bedNumber}`
                : '—';
              return (
                <tr key={admission.id}>
                  <td><strong>{admission.admissionNumber || admission.id}</strong></td>
                  <td>{nameOf(patientsById[admission.patientId])} · {patientsById[admission.patientId]?.uhid || admission.patientId}</td>
                  <td>{admissionDate(admission)}</td>
                  <td>{currentPlacement}</td>
                  <td><span className="ipd-status occupied"><i />{admission.status}</span></td>
                  {canTransfer && <td><button className="ipd-transfer-action" type="button" disabled={admission.status !== 'ADMITTED'} onClick={() => { setSelectedAdmission(admission); setAction('transfer'); }}><ArrowRightLeft size={14} />Transfer</button></td>}
                </tr>
              );
            })}
            {!loading && !admissions.length && <tr><td colSpan={canTransfer ? 6 : 5} className="ipd-empty-state">No active admissions.</td></tr>}
          </tbody></table></div>
          <div className="ipd-table-footer"><span>Showing <strong>{admissions.length}</strong> active admissions</span></div>
        </section>
      )}

      {section === 'discharges' && (
        <section className="appointments-panel ipd-inventory-panel">
          <div className="panel-heading"><div><div className="heading-title"><h2>Discharge history</h2><span className="today-pill">{discharges.length} records</span></div><p>Completed admissions returned by the hospital system.</p></div></div>
          <div className="ipd-table-wrap"><table><thead><tr><th>ADMISSION</th><th>PATIENT</th><th>DISCHARGED</th><th>STATUS</th></tr></thead><tbody>
            {discharges.map((record) => <tr key={record.id}><td><strong>{record.admissionNumber || record.id}</strong></td><td>{nameOf(patientsById[record.patientId])} · {patientsById[record.patientId]?.uhid || record.patientId}</td><td>{record.dischargeAt ? new Date(record.dischargeAt).toLocaleString() : '—'}</td><td><span className="ipd-status available"><i />{record.status}</span></td></tr>)}
            {!loading && !discharges.length && <tr><td colSpan="4" className="ipd-empty-state">No completed discharges.</td></tr>}
          </tbody></table></div>
          <div className="ipd-table-footer"><span>Showing <strong>{discharges.length}</strong> discharges</span></div>
        </section>
      )}
    </section>
  );
}
