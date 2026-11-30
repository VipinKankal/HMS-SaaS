import { useState } from 'react';
import { X, Check, Search, FileText, AlertCircle } from 'lucide-react';

import { searchPatients, createDischarge, fetchAdmissions, finalizeDischarge } from '../services/ipdApi';

const patientName = (patient) =>
  [patient?.firstName, patient?.middleName, patient?.lastName].filter(Boolean).join(' ') || 'Patient';

export function IPDDischargeForm({ onCancel, onSubmit, onToast }) {
  const [query, setQuery] = useState('');
  const [patients, setPatients] = useState([]);
  const [patient, setPatient] = useState(null);
  const [admissions, setAdmissions] = useState([]);
  const [admissionId, setAdmissionId] = useState('');
  const [dischargeType, setDischargeType] = useState('');
  const [diagnosisSummary, setDiagnosisSummary] = useState('');
  const [treatmentSummary, setTreatmentSummary] = useState('');
  const [dischargeCondition, setDischargeCondition] = useState('');
  const [instructions, setInstructions] = useState('');
  const [followUpInstructions, setFollowUpInstructions] = useState('');
  const [draftDischarge, setDraftDischarge] = useState(null);
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  async function search(event) {
    event.preventDefault();
    if (query.trim().length < 2) {
      setError('Enter at least two characters to search for a patient.');
      return;
    }
    setError('');
    setLoading(true);
    try {
      setPatients(await searchPatients(query.trim()));
    } catch (failure) {
      setError(failure.message || 'Patient search failed.');
    } finally {
      setLoading(false);
    }
  }

  async function selectPatient(row) {
    setPatient(row);
    setPatients([]);
    setAdmissions([]);
    setAdmissionId('');
    setDraftDischarge(null);
    setError('');
    setLoading(true);
    try {
      setAdmissions(await fetchAdmissions({ patientId: row.id, status: 'ADMITTED' }));
    } catch (failure) {
      setError(failure.message || 'Active admissions could not be loaded.');
    } finally {
      setLoading(false);
    }
  }

  async function submit(event) {
    event.preventDefault();
    if (!admissionId || submitting) return;
    setSubmitting(true);
    setError('');
    try {
      const result = await createDischarge(admissionId, {
        dischargeType: dischargeType.trim() || null,
        diagnosisSummary: diagnosisSummary.trim() || null,
        treatmentSummary: treatmentSummary.trim() || null,
        dischargeCondition: dischargeCondition.trim() || null,
        instructions: instructions.trim() || null,
        followUpInstructions: followUpInstructions.trim() || null,
      });
      setDraftDischarge(result);
      onToast('Discharge draft created. Finalize it to complete the discharge.');
    } catch (failure) {
      setError(failure.message || 'Discharge could not be created.');
    } finally {
      setSubmitting(false);
    }
  }

  async function finalize() {
    if (!draftDischarge || submitting) return;
    setSubmitting(true);
    setError('');
    try {
      const result = await finalizeDischarge(draftDischarge.id);
      onSubmit(result);
      onToast(`Discharge ${result.dischargeNumber || result.id} finalized.`);
    } catch (failure) {
      setError(failure.message || 'Discharge could not be finalized.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="ipd-form-page admission-backdrop">
      <section className="ipd-form-page-card admission-modal" aria-labelledby="ipd-discharge-title">
        <header className="admission-modal-header">
          <div><span className="ipd-modal-icon"><FileText size={18} /></span><div><h2 id="ipd-discharge-title">IPD Discharge</h2><p>Select an active admission and submit it for server-side discharge validation.</p></div></div>
          <button className="ipd-close-button" type="button" aria-label="Close discharge form" onClick={onCancel}><X size={18} /></button>
        </header>
        <div className="admission-form ipd-discharge-form">
          <div className="admission-scroll-content">
            {error && <div className="ipd-discharge-error" role="alert"><AlertCircle size={15} />{error}</div>}
            <section className="admission-section">
              <div className="admission-section-heading"><div><span>01</span><div><h3>Find patient</h3><p>Search registered patient records.</p></div></div></div>
              <form className="ipd-discharge-search" onSubmit={search}>
                <label className="admission-field"><span>Patient name, UHID, or mobile</span><input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search patient records" /></label>
                <button className="admission-secondary-button" type="submit" disabled={loading}><Search size={14} /> Search</button>
              </form>
              {patients.map((row) => <div className="admission-selected-patient" key={row.id}><span>{patientName(row)} · {row.uhid || row.id}</span><button type="button" onClick={() => void selectPatient(row)}>Select</button></div>)}
              {patient && <p className="ipd-discharge-feedback">Selected: <strong>{patientName(patient)}</strong> · {patient.uhid || patient.id}</p>}
              {patient && !loading && admissions.length === 0 && <p className="ipd-discharge-empty">No active admissions found for this patient.</p>}
              {admissions.length > 0 && <label className="admission-field"><span>Active admission</span><select required value={admissionId} onChange={(event) => setAdmissionId(event.target.value)}><option value="">Select admission</option>{admissions.map((admission) => <option key={admission.id} value={admission.id}>{admission.admissionNumber || admission.id} · {new Date(admission.admittedAt).toLocaleString()}</option>)}</select></label>}
            </section>
            <form id="ipd-discharge-details" onSubmit={submit}>
              <section className="admission-section">
                <div className="admission-section-heading"><div><span>02</span><div><h3>Discharge details</h3><p>Enter details for the hospital discharge record.</p></div></div></div>
                <div className="admission-field-grid">
                  <label className="admission-field"><span>Discharge type</span><input value={dischargeType} onChange={(event) => setDischargeType(event.target.value)} maxLength={100} /></label>
                  <label className="admission-field"><span>Discharge condition</span><input value={dischargeCondition} onChange={(event) => setDischargeCondition(event.target.value)} /></label>
                  <label className="admission-field span-two"><span>Diagnosis summary</span><textarea rows={2} value={diagnosisSummary} onChange={(event) => setDiagnosisSummary(event.target.value)} /></label>
                  <label className="admission-field span-two"><span>Treatment summary</span><textarea rows={2} value={treatmentSummary} onChange={(event) => setTreatmentSummary(event.target.value)} /></label>
                  <label className="admission-field span-two"><span>Instructions</span><textarea rows={2} value={instructions} onChange={(event) => setInstructions(event.target.value)} /></label>
                  <label className="admission-field span-two"><span>Follow-up instructions</span><textarea rows={2} value={followUpInstructions} onChange={(event) => setFollowUpInstructions(event.target.value)} /></label>
                </div>
              </section>
            </form>
            {draftDischarge && <div className="admission-selected-patient"><span>Discharge draft <strong>{draftDischarge.dischargeNumber || draftDischarge.id}</strong> · {draftDischarge.status}</span><button type="button" onClick={() => void finalize()} disabled={submitting}><Check size={14} /> Finalize discharge</button></div>}
          </div>
          <footer className="admission-form-footer">
            <button type="button" className="admission-text-button" onClick={onCancel}>Cancel</button>
            {!draftDischarge && <button type="submit" form="ipd-discharge-details" className="admission-submit-button" disabled={!admissionId || submitting}>{submitting ? 'Submitting…' : 'Create discharge'}</button>}
          </footer>
        </div>
      </section>
    </div>
  );
}
