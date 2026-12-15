import React, { useEffect, useState } from 'react';
import { BedDouble, LogOut, X } from 'lucide-react';

import {
  createDischarge,
  fetchActiveBedAssignment,
  fetchAdmissions,
  fetchBed,
  fetchDischargeWorkflow,
  finalizeDischarge,
  searchPatients,
} from '../services/ipdApi';

function patientName(patient) {
  return [patient?.firstName, patient?.middleName, patient?.lastName]
    .filter((part) => typeof part === 'string' && part.trim())
    .join(' ');
}

function localDischargeTime() {
  const now = new Date();
  const offset = now.getTimezoneOffset() * 60000;
  return new Date(now.getTime() - offset).toISOString().slice(0, 16);
}

export function IPDDischargeForm({
  sessionRole,
  onCancel = () => {},
  onSubmit = () => {},
  onRefresh = () => {},
  onToast = () => {},
}) {
  const [patientQuery, setPatientQuery] = useState('');
  const [patientResults, setPatientResults] = useState([]);
  const [selectedPatient, setSelectedPatient] = useState(null);
  const [admissions, setAdmissions] = useState([]);
  const [admissionId, setAdmissionId] = useState('');
  const [assignment, setAssignment] = useState(null);
  const [bed, setBed] = useState(null);
  const [effectiveDischargeAt, setEffectiveDischargeAt] = useState(localDischargeTime);
  const [dischargeType, setDischargeType] = useState('');
  const [diagnosisSummary, setDiagnosisSummary] = useState('');
  const [treatmentSummary, setTreatmentSummary] = useState('');
  const [dischargeCondition, setDischargeCondition] = useState('');
  const [instructions, setInstructions] = useState('');
  const [followUpInstructions, setFollowUpInstructions] = useState('');
  const [review, setReview] = useState(false);
  const [workflow, setWorkflow] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const activeAdmission = admissions.find((admission) => admission.id === admissionId);

  async function handleSearch() {
    setError('');
    try {
      setPatientResults(await searchPatients(patientQuery, sessionRole));
    } catch (requestError) {
      setError(requestError.message || 'Patient search failed.');
    }
  }

  async function handleSelectPatient(patient) {
    setSelectedPatient(patient);
    setPatientResults([]);
    setPatientQuery([patient.firstName, patient.lastName].filter(Boolean).join(' '));
    setAdmissionId('');
    setAssignment(null);
    setBed(null);
    setAdmissions(await fetchAdmissions({ patientId: patient.id, status: 'ADMITTED' }, sessionRole));
  }

  useEffect(() => {
    let active = true;
    if (!admissionId) return () => { active = false; };
    fetchActiveBedAssignment(admissionId, sessionRole).then(async (activeAssignment) => {
      if (!active) return;
      setAssignment(activeAssignment);
      if (activeAssignment?.bedId) setBed(await fetchBed(activeAssignment.bedId, sessionRole));
    }).catch((requestError) => {
      if (active) setError(requestError.message || 'Admission placement could not be loaded.');
    });
    return () => { active = false; };
  }, [admissionId, selectedPatient?.id, sessionRole]);

  async function loadWorkflow() {
    if (!admissionId) return;
    try {
      setWorkflow(await fetchDischargeWorkflow(admissionId, sessionRole));
    } catch (requestError) {
      if (!/discharge not found/i.test(requestError.message || '')) {
        setError(requestError.message || 'Discharge workflow could not be loaded.');
      }
      setWorkflow(null);
    }
  }

  useEffect(() => {
    if (!admissionId) return;
    loadWorkflow();
  }, [admissionId]);

  async function handleCreateDraft(event) {
    event.preventDefault();
    if (submitting) return;
    setError('');
    setSubmitting(true);
    try {
      const currentAdmissions = await fetchAdmissions({ status: 'ADMITTED' }, sessionRole);
      if (!currentAdmissions.some((admission) => admission.id === admissionId)) {
        throw new Error('This admission is no longer active.');
      }
      await createDischarge(admissionId, {
        dischargeType: dischargeType || null,
        diagnosisSummary: diagnosisSummary || null,
        treatmentSummary: treatmentSummary || null,
        dischargeCondition: dischargeCondition || null,
        instructions: instructions || null,
        followUpInstructions: followUpInstructions || null,
        effectiveDischargeAt: new Date(effectiveDischargeAt).toISOString(),
      }, ...(sessionRole ? [sessionRole] : []));
      setWorkflow(await fetchDischargeWorkflow(
        admissionId,
        ...(sessionRole ? [sessionRole] : []),
      ));
      onToast('Discharge draft created.');
    } catch (requestError) {
      setError(requestError.message || 'Discharge draft could not be created.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleFinalize() {
    if (submitting || !workflow?.finalizationEligible || !workflow?.discharge?.id) return;
    setSubmitting(true);
    setError('');
    try {
      const finalized = await finalizeDischarge(
        workflow.discharge.id,
        ...(sessionRole ? [sessionRole] : []),
      );
      onRefresh();
      onSubmit(finalized);
    } catch (requestError) {
      setError(requestError.message || 'Discharge could not be finalized.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="ipd-modal-backdrop" onClick={onCancel}>
      <div className="ipd-modal-card" role="dialog" onClick={(event) => event.stopPropagation()}>
        <div className="ipd-modal-header">
          <div className="ipd-modal-title-group">
            <span className="ipd-modal-icon"><BedDouble size={18} /></span>
            <div>
              <div className="ipd-modal-eyebrow">LIVE IPD WORKFLOW</div>
              <h3 className="ipd-modal-title">Discharge patient</h3>
            </div>
          </div>
          <button type="button" className="ipd-modal-close" aria-label="Close" onClick={onCancel}><X size={16} /></button>
        </div>

        <div className="ipd-modal-body">
          <label htmlFor="discharge-patient-search">Patient name, UHID, or mobile</label>
          <input
            id="discharge-patient-search"
            value={patientQuery}
            onChange={(event) => setPatientQuery(event.target.value)}
          />
          <button type="button" onClick={handleSearch}>Search</button>
          {patientResults.map((patient) => (
            <button
              type="button"
              key={patient.id}
              aria-label="Select"
              onClick={() => handleSelectPatient(patient)}
            >
              Select
            </button>
          ))}

          {selectedPatient && (
            <>
              <label htmlFor="active-admission">Active admission</label>
              <select
                id="active-admission"
                value={admissionId}
                onChange={(event) => setAdmissionId(event.target.value)}
              >
                <option value="">Select admission</option>
                {admissions.map((admission) => (
                  <option key={admission.id} value={admission.id}>{admission.admissionNumber || admission.id}</option>
                ))}
              </select>
            </>
          )}

          {activeAdmission && bed && (
            <div>{bed.wardName || bed.wardId} · Room {bed.roomNumber || bed.roomId} · Bed {bed.bedNumber || bed.id}</div>
          )}

          {admissionId && !review && (
            <button type="button" onClick={() => setReview(true)}>Review discharge</button>
          )}

          {review && (
            <form role="region" aria-label="Discharge review" onSubmit={handleCreateDraft}>
              <label htmlFor="effective-discharge-time">Effective discharge time</label>
              <input
                id="effective-discharge-time"
                type="datetime-local"
                value={effectiveDischargeAt}
                onChange={(event) => setEffectiveDischargeAt(event.target.value)}
              />
              <label htmlFor="discharge-diagnosis">Diagnosis summary</label>
              <input id="discharge-diagnosis" value={diagnosisSummary} onChange={(event) => setDiagnosisSummary(event.target.value)} />
              <label htmlFor="discharge-treatment">Treatment summary</label>
              <input id="discharge-treatment" value={treatmentSummary} onChange={(event) => setTreatmentSummary(event.target.value)} />
              <label htmlFor="discharge-condition">Discharge condition</label>
              <input id="discharge-condition" value={dischargeCondition} onChange={(event) => setDischargeCondition(event.target.value)} />
              <label htmlFor="discharge-instructions">Instructions</label>
              <input id="discharge-instructions" value={instructions} onChange={(event) => setInstructions(event.target.value)} />
              <label htmlFor="discharge-follow-up">Follow-up instructions</label>
              <input id="discharge-follow-up" value={followUpInstructions} onChange={(event) => setFollowUpInstructions(event.target.value)} />
              <button type="submit" disabled={submitting}>
                <LogOut size={15} /> Create discharge draft
              </button>
            </form>
          )}

          {workflow && (
            <div>
              <div>Medical Clearance Status: {workflow.medicalClearance?.status}{workflow.medicalClearance?.reason ? ` · ${workflow.medicalClearance.reason}` : ''}</div>
              <div>Billing Clearance Status: {workflow.billingClearance?.status}{workflow.billingClearance?.reason ? ` · ${workflow.billingClearance.reason}` : ''}</div>
              {workflow.billingClearance?.totalIpdBill != null && <div>Total IPD Bill: {Number(workflow.billingClearance.totalIpdBill).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</div>}
              {workflow.billingClearance?.totalPaid != null && <div>Total Paid: {Number(workflow.billingClearance.totalPaid).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</div>}
              {workflow.billingClearance?.outstandingAmount != null && <div>Outstanding Amount: {Number(workflow.billingClearance.outstandingAmount).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</div>}
              {workflow.billingClearance?.paymentStatus && <div>Payment Status: {workflow.billingClearance.paymentStatus}</div>}
              {workflow.finalizationEligible && workflow.discharge?.id && (
                <button type="button" onClick={handleFinalize}>Complete Discharge</button>
              )}
            </div>
          )}

          {error && <div role="alert">{error}</div>}
        </div>
      </div>
    </div>
  );
}

export default IPDDischargeForm;
