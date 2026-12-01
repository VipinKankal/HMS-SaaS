import { useState } from 'react';
import { X, Search, FileText, AlertCircle } from 'lucide-react';

import {
  fetchBed,
  searchPatients,
  createDischarge,
  fetchAdmissions,
  finalizeDischarge,
  fetchDischargeWorkflow,
  fetchActiveBedAssignment,
} from '../services/ipdApi';

const patientName = (patient) =>
  [patient?.firstName, patient?.middleName, patient?.lastName].filter(Boolean).join(' ') || 'Patient';
const openAdmissionStatuses = ['ADMITTED', 'ON_HOLD'];

async function fetchOpenAdmissions(patientId) {
  const rows = await Promise.all(openAdmissionStatuses.map((status) =>
    fetchAdmissions({ patientId, status })));
  return [...new Map(rows.flat().map((admission) => [admission.id, admission])).values()];
}

function localDateTimeNow() {
  const now = new Date();
  now.setMinutes(now.getMinutes() - now.getTimezoneOffset());
  return now.toISOString().slice(0, 16);
}

function clearanceLabel(clearance) {
  return clearance?.status || 'PENDING';
}

function amountLabel(amount) {
  return amount == null ? '—' : Number(amount).toLocaleString(undefined, {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
}

export function IPDDischargeForm({ onCancel, onRefresh, onSubmit, onToast }) {
  const [query, setQuery] = useState('');
  const [patients, setPatients] = useState([]);
  const [patient, setPatient] = useState(null);
  const [admissions, setAdmissions] = useState([]);
  const [admissionId, setAdmissionId] = useState('');
  const [admissionBed, setAdmissionBed] = useState(null);
  const [bedDetailsLoaded, setBedDetailsLoaded] = useState(false);
  const [dischargeType, setDischargeType] = useState('');
  const [diagnosisSummary, setDiagnosisSummary] = useState('');
  const [treatmentSummary, setTreatmentSummary] = useState('');
  const [dischargeCondition, setDischargeCondition] = useState('');
  const [instructions, setInstructions] = useState('');
  const [followUpInstructions, setFollowUpInstructions] = useState('');
  const [effectiveDischargeAt, setEffectiveDischargeAt] = useState(localDateTimeNow);
  const [draftDischarge, setDraftDischarge] = useState(null);
  const [workflow, setWorkflow] = useState(null);
  const [reviewing, setReviewing] = useState(false);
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
    setAdmissionBed(null);
    setBedDetailsLoaded(false);
    setReviewing(false);
    setDraftDischarge(null);
    setWorkflow(null);
    setError('');
    setLoading(true);
    try {
      setAdmissions(await fetchOpenAdmissions(row.id));
    } catch (failure) {
      setError(failure.message || 'Active admissions could not be loaded.');
    } finally {
      setLoading(false);
    }
  }

  async function selectAdmission(nextAdmissionId) {
    setAdmissionId(nextAdmissionId);
    setAdmissionBed(null);
    setBedDetailsLoaded(false);
    setDraftDischarge(null);
    setWorkflow(null);
    setReviewing(false);
    setError('');
    if (!nextAdmissionId) return;
    setLoading(true);
    try {
      const [assignment, admissionWorkflow] = await Promise.all([
        fetchActiveBedAssignment(nextAdmissionId),
        fetchDischargeWorkflow(nextAdmissionId).catch((failure) => {
          if (/discharge not found/i.test(failure.message || '')) return null;
          throw failure;
        }),
      ]);
      const bed = assignment ? await fetchBed(assignment.bedId) : null;
      setAdmissionBed(bed);
      setBedDetailsLoaded(true);
      setWorkflow(admissionWorkflow);
      setDraftDischarge(admissionWorkflow?.discharge || null);
    } catch (failure) {
      setError(failure.message || 'Admission or discharge details could not be loaded.');
    } finally {
      setLoading(false);
    }
  }

  function submit(event) {
    event.preventDefault();
    if (!admissionId || submitting || !bedDetailsLoaded || draftDischarge) return;
    setError('');
    setReviewing(true);
  }

  async function confirmDraft() {
    if (!admissionId || submitting || !bedDetailsLoaded || draftDischarge) return;
    setSubmitting(true);
    setError('');
    try {
      const activeAdmissions = await fetchOpenAdmissions(patient.id);
      if (!activeAdmissions.some((admission) => admission.id === admissionId)) {
        throw new Error('This admission is no longer active. Refresh the admission list before creating a discharge draft.');
      }
      const draft = await createDischarge(admissionId, {
        dischargeType: dischargeType.trim() || null,
        diagnosisSummary: diagnosisSummary.trim() || null,
        treatmentSummary: treatmentSummary.trim() || null,
        dischargeCondition: dischargeCondition.trim() || null,
        instructions: instructions.trim() || null,
        followUpInstructions: followUpInstructions.trim() || null,
        effectiveDischargeAt: new Date(effectiveDischargeAt).toISOString(),
      });
      setDraftDischarge(draft);
      setReviewing(false);
      onToast?.(`Discharge draft ${draft.dischargeNumber || draft.id} created. Admission and bed remain active pending clearance.`);
      try {
        setWorkflow(await fetchDischargeWorkflow(admissionId));
      } catch (failure) {
        setError(failure.message || 'Draft created, but clearance status could not be loaded.');
      }
    } catch (failure) {
      setError(failure.message || 'Discharge draft could not be created.');
    } finally {
      setSubmitting(false);
    }
  }

  async function refreshWorkflow() {
    if (!admissionId || loading) return;
    setLoading(true);
    setError('');
    try {
      const current = await fetchDischargeWorkflow(admissionId);
      setWorkflow(current);
      setDraftDischarge(current?.discharge || null);
    } catch (failure) {
      setError(failure.message || 'Clearance status could not be loaded.');
    } finally {
      setLoading(false);
    }
  }

  async function confirmFinalization() {
    if (!draftDischarge || !workflow?.finalizationEligible || submitting) return;
    setSubmitting(true);
    setError('');
    try {
      const result = await finalizeDischarge(draftDischarge.id);
      onRefresh?.();
      onSubmit?.(result);
      onToast?.(`Discharge ${result.dischargeNumber || result.id} finalized.`);
    } catch (failure) {
      setError(failure.message || 'Discharge could not be finalized.');
    } finally {
      setSubmitting(false);
    }
  }

  const selectedAdmission = admissions.find((admission) => admission.id === admissionId);
  const currentPlacement = admissionBed
    ? `${admissionBed.wardName || admissionBed.wardId || 'Ward'} · Room ${admissionBed.roomNumber || admissionBed.roomId || '—'} · Bed ${admissionBed.bedNumber || admissionBed.id}`
    : 'No active bed assignment';

  return (
    <div className="ipd-form-page admission-backdrop">
      <section className="ipd-form-page-card admission-modal" aria-labelledby="ipd-discharge-title">
        <header className="admission-modal-header">
          <div><span className="ipd-modal-icon"><FileText size={18} /></span><div><h2 id="ipd-discharge-title">IPD Discharge</h2><p>Create a discharge draft; admission and bed remain active until all required checks pass.</p></div></div>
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
              {admissions.length > 0 && <label className="admission-field"><span>Active admission</span><select required value={admissionId} onChange={(event) => void selectAdmission(event.target.value)}><option value="">Select admission</option>{admissions.map((admission) => <option key={admission.id} value={admission.id}>{admission.admissionNumber || admission.id} · {admission.admittedAt ? new Date(admission.admittedAt).toLocaleString() : 'date unavailable'} · {admission.status}</option>)}</select></label>}
              {selectedAdmission && <div className="ipd-discharge-admission-grid"><div><span>Admission</span><strong>{selectedAdmission.admissionNumber || selectedAdmission.id}</strong></div><div><span>Admitted</span><strong>{selectedAdmission.admittedAt ? new Date(selectedAdmission.admittedAt).toLocaleString() : '—'}</strong></div><div><span>Status</span><strong>{selectedAdmission.status}</strong></div><div><span>Current Ward / Room / Bed</span><strong>{loading && !bedDetailsLoaded ? 'Loading current placement…' : currentPlacement}</strong></div></div>}
            </section>
            <form id="ipd-discharge-details" onSubmit={submit}>
              <section className="admission-section">
                <div className="admission-section-heading"><div><span>02</span><div><h3>Discharge details</h3><p>Enter details for the hospital discharge record.</p></div></div></div>
                <div className="admission-field-grid">
                  <label className="admission-field"><span>Effective discharge time</span><input type="datetime-local" required value={effectiveDischargeAt} onChange={(event) => setEffectiveDischargeAt(event.target.value)} disabled={Boolean(draftDischarge)} /></label>
                  <label className="admission-field"><span>Discharge type</span><input value={dischargeType} onChange={(event) => setDischargeType(event.target.value)} maxLength={100} disabled={Boolean(draftDischarge)} /></label>
                  <label className="admission-field"><span>Discharge condition</span><input value={dischargeCondition} onChange={(event) => setDischargeCondition(event.target.value)} disabled={Boolean(draftDischarge)} /></label>
                  <label className="admission-field span-two"><span>Diagnosis summary</span><textarea rows={2} value={diagnosisSummary} onChange={(event) => setDiagnosisSummary(event.target.value)} disabled={Boolean(draftDischarge)} /></label>
                  <label className="admission-field span-two"><span>Treatment summary</span><textarea rows={2} value={treatmentSummary} onChange={(event) => setTreatmentSummary(event.target.value)} disabled={Boolean(draftDischarge)} /></label>
                  <label className="admission-field span-two"><span>Instructions</span><textarea rows={2} value={instructions} onChange={(event) => setInstructions(event.target.value)} disabled={Boolean(draftDischarge)} /></label>
                  <label className="admission-field span-two"><span>Follow-up instructions</span><textarea rows={2} value={followUpInstructions} onChange={(event) => setFollowUpInstructions(event.target.value)} disabled={Boolean(draftDischarge)} /></label>
                </div>
              </section>
            </form>
            {reviewing && <div className="admission-review-summary" role="region" aria-label="Discharge review"><strong>Review discharge draft</strong><span>Patient: {patientName(patient)} · {patient.uhid || patient.id}</span><span>Admission: {selectedAdmission?.admissionNumber || admissionId} · {selectedAdmission?.status}</span><span>Current bed: {currentPlacement}</span><span>Effective discharge time: {new Date(effectiveDischargeAt).toLocaleString()}</span><span>Discharge type: {dischargeType.trim() || 'Not provided'} · Condition: {dischargeCondition.trim() || 'Not provided'}</span><span>Diagnosis: {diagnosisSummary.trim() || 'Not provided'}</span><span>Treatment and follow-up details will be saved in the draft.</span></div>}
            {draftDischarge && (
              <section className="admission-review-summary" aria-label="Discharge clearance status">
                <strong>Discharge draft {draftDischarge.dischargeNumber || draftDischarge.id} · {draftDischarge.status}</strong>
                <span>Effective Discharge Date and Time: {draftDischarge.effectiveDischargeAt ? new Date(draftDischarge.effectiveDischargeAt).toLocaleString() : 'Not available'}</span>
                <span>Medical Clearance Status: {clearanceLabel(workflow?.medicalClearance)}{workflow?.medicalClearance?.doctorName ? ` · ${workflow.medicalClearance.doctorName}` : ''}{workflow?.medicalClearance?.decidedAt ? ` · ${new Date(workflow.medicalClearance.decidedAt).toLocaleString()}` : ''}{workflow?.medicalClearance?.reason ? ` · ${workflow.medicalClearance.reason}` : ''}</span>
                <span>Billing Clearance Status: {workflow?.billingClearance?.status || 'BILLING_NOT_CLEARED'}{workflow?.billingClearance?.reason ? ` · ${workflow.billingClearance.reason}` : ''}</span>
                <span>Total IPD Bill: {amountLabel(workflow?.billingClearance?.totalIpdBill)}</span>
                <span>Total Paid: {amountLabel(workflow?.billingClearance?.totalPaid)}</span>
                <span>Outstanding Amount: {amountLabel(workflow?.billingClearance?.outstandingAmount)}</span>
                <span>Payment Status: {workflow?.billingClearance?.paymentStatus || 'UNVERIFIED'}</span>
                <span>Settlement Status: {workflow?.billingClearance?.settlementStatus || workflow?.settlementStatus || 'PENDING'}</span>
                <span>Finalization: {workflow?.finalizationEligible ? 'Eligible' : 'Blocked pending backend requirements'}</span>
                {workflow?.blockers?.length > 0 && <ul aria-label="Finalization blockers">{workflow.blockers.map((blocker) => <li key={blocker}>{blocker}</li>)}</ul>}
                <button className="admission-secondary-button" type="button" onClick={() => void refreshWorkflow()} disabled={loading}>Refresh clearance status</button>
                <p>Medical clearance requires authorized clinical approval. Billing clearance is calculated from verified payment and settlement records.</p>
              </section>
            )}
          </div>
          <footer className="admission-form-footer">
            <button type="button" className="admission-text-button" onClick={onCancel}>Cancel</button>
            {!draftDischarge && (reviewing ? <><button type="button" className="admission-text-button" onClick={() => setReviewing(false)}>Back to edit</button><button type="button" className="admission-submit-button" disabled={!admissionId || !bedDetailsLoaded || submitting} onClick={() => void confirmDraft()}>{submitting ? 'Creating draft…' : 'Create discharge draft'}</button></> : <button type="submit" form="ipd-discharge-details" className="admission-submit-button" disabled={!admissionId || !bedDetailsLoaded || submitting}>{submitting ? 'Loading…' : 'Review discharge'}</button>)}
            {draftDischarge && workflow?.finalizationEligible && <button type="button" className="admission-submit-button" onClick={() => void confirmFinalization()} disabled={submitting}>{submitting ? 'Completing…' : 'Complete Discharge'}</button>}
          </footer>
        </div>
      </section>
    </div>
  );
}
