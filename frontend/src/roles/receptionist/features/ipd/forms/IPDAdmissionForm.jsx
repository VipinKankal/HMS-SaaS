import { useState, useEffect } from 'react';
import { X, Check, Search, FileText, AlertCircle } from 'lucide-react';

import {
  searchPatients,
  createAdmission,
  fetchAvailableBeds,
  fetchAdmissionTypes,
} from '../services/ipdApi';

const patientName = (patient) =>
  [patient?.firstName, patient?.middleName, patient?.lastName].filter(Boolean).join(' ') || 'Patient';

export function IPDAdmissionForm({ onCancel, onSubmit, onToast }) {
  const [beds, setBeds] = useState([]);
  const [admissionTypes, setAdmissionTypes] = useState([]);
  const [query, setQuery] = useState('');
  const [patients, setPatients] = useState([]);
  const [patient, setPatient] = useState(null);
  const [bedId, setBedId] = useState('');
  const [admissionTypeId, setAdmissionTypeId] = useState('');
  const [reason, setReason] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    Promise.all([fetchAvailableBeds(), fetchAdmissionTypes()])
      .then(([bedRows, typeRows]) => {
        if (!active) return;
        setBeds(bedRows);
        setAdmissionTypes(typeRows);
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Admission options could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  async function findPatients() {
    if (query.trim().length < 2) {
      setError('Enter at least two characters to search for a patient.');
      return;
    }
    setError('');
    try {
      setPatients(await searchPatients(query.trim()));
    } catch (failure) {
      setError(failure.message || 'Patient search failed.');
    }
  }

  async function submit(event) {
    event.preventDefault();
    if (!patient || !bedId) return;
    setSubmitting(true);
    setError('');
    try {
      const admission = await createAdmission({
        patientId: patient.id,
        admissionTypeId: admissionTypeId || null,
        bedId,
        reason: reason.trim() || null,
      });
      onToast(`Admission ${admission.admissionNumber || admission.id} created.`);
      onSubmit(admission);
    } catch (failure) {
      setError(failure.message || 'Could not create the admission.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="ipd-form-page admission-backdrop">
      <section className="ipd-form-page-card admission-modal" aria-labelledby="admission-form-title">
        <header className="admission-modal-header">
          <div><span className="ipd-modal-icon"><FileText size={18} /></span><div><h2 id="admission-form-title">Create IPD admission</h2><p>Patient, admission type, and live bed availability are loaded from HMS.</p></div></div>
          <button className="ipd-close-button" type="button" aria-label="Close admission form" onClick={onCancel}><X size={18} /></button>
        </header>
        <form className="admission-form" onSubmit={submit}>
          <div className="admission-scroll-content">
            {error && <div className="ipd-discharge-error" role="alert"><AlertCircle size={15} />{error}</div>}
            <section className="admission-section">
              <div className="admission-section-heading"><div><span>01</span><div><h3>Patient</h3><p>Search authorized patient records.</p></div></div></div>
              <div className="ipd-discharge-search">
                <label className="admission-field"><span>Patient name, UHID, or mobile</span><input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search patient records" /></label>
                <button className="admission-secondary-button" type="button" onClick={() => void findPatients()}><Search size={14} /> Search</button>
              </div>
              {patients.length > 0 && <div className="admission-search-results">{patients.map((row) => <div key={row.id}><div><strong>{patientName(row)}</strong><span>{row.uhid || row.id}</span></div><button type="button" onClick={() => { setPatient(row); setPatients([]); }}>Select</button></div>)}</div>}
              {patient && <div className="admission-selected-patient"><div><Check size={15} /><span>Selected: <strong>{patientName(patient)}</strong> · {patient.uhid || patient.id}</span></div><button type="button" onClick={() => setPatient(null)}>Change</button></div>}
            </section>
            <section className="admission-section">
              <div className="admission-section-heading"><div><span>02</span><div><h3>Admission and bed</h3><p>Only configured admission types and available beds are selectable.</p></div></div></div>
              <div className="admission-field-grid">
                <label className="admission-field"><span>Admission type</span><select value={admissionTypeId} onChange={(event) => setAdmissionTypeId(event.target.value)}><option value="">Select type</option>{admissionTypes.map((type) => <option value={type.id} key={type.id}>{type.name}</option>)}</select></label>
                <label className="admission-field"><span>Available bed</span><select required value={bedId} onChange={(event) => setBedId(event.target.value)}><option value="">Select bed</option>{beds.map((bed) => <option key={bed.id} value={bed.id}>{bed.wardName || bed.wardId} · Room {bed.roomNumber || bed.roomId} · Bed {bed.bedNumber}</option>)}</select></label>
                <label className="admission-field span-two"><span>Reason for admission</span><textarea value={reason} onChange={(event) => setReason(event.target.value)} maxLength={1000} rows={3} /></label>
              </div>
              <p className="ipd-discharge-note">Configured hospital pricing and admission rules are applied by the server.</p>
            </section>
          </div>
          <footer className="admission-form-footer">
            <button type="button" className="admission-text-button" onClick={onCancel}>Cancel</button>
            <button type="submit" className="admission-submit-button" disabled={loading || submitting || !patient || !bedId}>
              <Check size={15} />{loading ? 'Loading options…' : submitting ? 'Creating…' : 'Create admission'}
            </button>
          </footer>
        </form>
      </section>
    </div>
  );
}
