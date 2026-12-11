import './ipd-medical-clearance.css';

import { useState, useEffect, useCallback } from 'react';

import {
  revokeCoveringDoctor,
  decideMedicalClearance,
  requestMedicalReReview,
  authorizeCoveringDoctor,
  fetchMedicalClearanceDetails,
  fetchPendingMedicalClearances,
} from '../services/ipdMedicalClearanceApi';

function localDateTime(value) {
  if (!value) return '';
  const date = new Date(value);
  date.setMinutes(date.getMinutes() - date.getTimezoneOffset());
  return date.toISOString().slice(0, 16);
}

function defaultCoverEnd() {
  return localDateTime(Date.now() + 24 * 60 * 60 * 1000);
}

export default function IpdMedicalClearancePage() {
  const [queue, setQueue] = useState([]);
  const [selectedId, setSelectedId] = useState('');
  const [details, setDetails] = useState(null);
  const [remarks, setRemarks] = useState('');
  const [coverDoctorId, setCoverDoctorId] = useState('');
  const [coverStart, setCoverStart] = useState(() => localDateTime(Date.now()));
  const [coverEnd, setCoverEnd] = useState(defaultCoverEnd);
  const [revocation, setRevocation] = useState({ id: '', reason: '' });
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const loadQueue = useCallback(async () => {
    setError('');
    try {
      setQueue(await fetchPendingMedicalClearances());
    } catch (failure) {
      setError(failure.message || 'Medical clearance queue could not be loaded.');
    }
  }, []);

  const loadDetails = useCallback(async (admissionId) => {
    if (!admissionId) return;
    setLoading(true);
    setError('');
    try {
      setDetails(await fetchMedicalClearanceDetails(admissionId));
    } catch (failure) {
      setDetails(null);
      setError(failure.message || 'Admission clearance details could not be loaded.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadQueue();
  }, [loadQueue]);

  async function selectAdmission(admissionId) {
    setSelectedId(admissionId);
    setDetails(null);
    setRemarks('');
    await loadDetails(admissionId);
  }

  async function submitDecision(decision) {
    if (!details || !remarks.trim() || submitting) return;
    const action = decision === 'APPROVED' ? 'approve' : 'reject';
    if (!window.confirm(`Confirm ${action} of medical clearance for ${details.patientName}?`)) return;
    setSubmitting(true);
    setError('');
    try {
      await decideMedicalClearance(details.admissionId, decision, remarks.trim());
      setRemarks('');
      await Promise.all([loadDetails(details.admissionId), loadQueue()]);
    } catch (failure) {
      setError(failure.message || 'Medical clearance decision could not be saved.');
    } finally {
      setSubmitting(false);
    }
  }

  async function submitReReview() {
    if (!details || !remarks.trim() || submitting) return;
    if (!window.confirm(`Request a new medical review for ${details.patientName}?`)) return;
    setSubmitting(true);
    setError('');
    try {
      await requestMedicalReReview(details.admissionId, remarks.trim());
      setRemarks('');
      await Promise.all([loadDetails(details.admissionId), loadQueue()]);
    } catch (failure) {
      setError(failure.message || 'Medical re-review could not be requested.');
    } finally {
      setSubmitting(false);
    }
  }

  async function submitCoverAuthorization(event) {
    event.preventDefault();
    if (!details || !coverDoctorId || submitting) return;
    setSubmitting(true);
    setError('');
    try {
      await authorizeCoveringDoctor(details.admissionId, {
        doctorProfileId: coverDoctorId,
        validFrom: new Date(coverStart).toISOString(),
        validUntil: new Date(coverEnd).toISOString(),
      });
      setCoverDoctorId('');
      await loadDetails(details.admissionId);
    } catch (failure) {
      setError(failure.message || 'Covering doctor could not be authorized.');
    } finally {
      setSubmitting(false);
    }
  }

  async function submitRevocation(event) {
    event.preventDefault();
    if (!details || !revocation.id || !revocation.reason.trim() || submitting) return;
    if (!window.confirm('Revoke this covering doctor authorization?')) return;
    setSubmitting(true);
    setError('');
    try {
      await revokeCoveringDoctor(details.admissionId, revocation.id, revocation.reason.trim());
      setRevocation({ id: '', reason: '' });
      await loadDetails(details.admissionId);
    } catch (failure) {
      setError(failure.message || 'Covering doctor authorization could not be revoked.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <main className="ipd-medical-clearance">
      <header className="ipd-medical-clearance__heading">
        <div>
          <span className="ipd-medical-clearance__eyebrow">IPD · CLINICAL WORKFLOW</span>
          <h1>Medical Clearance</h1>
          <p>Review only admissions assigned to you as Treating Doctor or authorized Covering Doctor.</p>
        </div>
        <button type="button" onClick={() => void loadQueue()} disabled={loading}>Refresh queue</button>
      </header>

      {error && <div className="ipd-medical-clearance__error" role="alert">{error}</div>}

      <div className="ipd-medical-clearance__layout">
        <section className="ipd-medical-clearance__panel" aria-label="Pending medical clearances">
          <div className="ipd-medical-clearance__panel-heading">
            <h2>Pending reviews</h2><span>{queue.length}</span>
          </div>
          {queue.length === 0 && <p className="ipd-medical-clearance__empty">No assigned discharge reviews are pending.</p>}
          <div className="ipd-medical-clearance__queue">
            {queue.map((item) => (
              <button
                type="button"
                key={item.admissionId}
                className={selectedId === item.admissionId ? 'selected' : ''}
                onClick={() => void selectAdmission(item.admissionId)}
              >
                <strong>{item.patientName || 'Patient'} · {item.patientUhid || item.patientId}</strong>
                <span>Admission {item.admissionNumber} · {item.branchName}</span>
                <span>Treating Doctor: {item.treatingDoctorName || 'Not recorded'}</span>
              </button>
            ))}
          </div>
        </section>

        <section className="ipd-medical-clearance__panel" aria-label="Medical clearance details">
          {!details && <p className="ipd-medical-clearance__empty">{loading ? 'Loading admission details…' : 'Select an admission to review.'}</p>}
          {details && (
            <>
              <div className="ipd-medical-clearance__panel-heading">
                <div><h2>{details.patientName}</h2><span>{details.patientUhid || details.patientId}</span></div>
                <strong className={`ipd-medical-clearance__status ${details.medicalClearance?.status?.toLowerCase() || 'pending'}`}>
                  {details.medicalClearance?.status || 'PENDING'}
                </strong>
              </div>
              <div className="ipd-medical-clearance__facts">
                <div><span>Admission</span><strong>{details.admissionNumber}</strong></div>
                <div><span>Branch</span><strong>{details.branchName}</strong></div>
                <div><span>Admission status</span><strong>{details.admissionStatus}</strong></div>
                <div><span>Admitted</span><strong>{details.admittedAt ? new Date(details.admittedAt).toLocaleString() : '—'}</strong></div>
                <div><span>Treating Doctor</span><strong>{details.treatingDoctorName || 'Not recorded'}</strong></div>
              </div>
              <section className="ipd-medical-clearance__clinical">
                <h3>Clinical review information</h3>
                <p><b>Diagnosis:</b> {details.discharge?.diagnosisSummary || 'Not recorded'}</p>
                <p><b>Treatment:</b> {details.discharge?.treatmentSummary || 'Not recorded'}</p>
                <p><b>Discharge condition:</b> {details.discharge?.dischargeCondition || 'Not recorded'}</p>
              </section>
              <section className="ipd-medical-clearance__history">
                <h3>Decision history</h3>
                {details.decisionHistory?.length
                  ? details.decisionHistory.map((entry) => (
                    <article key={entry.id}>
                      <strong>{entry.eventType === 'REVIEW_REQUESTED' ? 'Re-review requested' : entry.decision}</strong>
                      <span>{entry.doctorName || 'Doctor'} · {entry.authorizationType?.replaceAll('_', ' ')}</span>
                      <time>{entry.decidedAt ? new Date(entry.decidedAt).toLocaleString() : '—'}</time>
                      <p>{entry.remarks}</p>
                    </article>
                  ))
                  : <p>No decisions recorded.</p>}
              </section>
              {details.medicalClearance?.status === 'PENDING' ? (
                <section className="ipd-medical-clearance__decision">
                  <label htmlFor="medical-clearance-remarks">Clinical decision remarks (required)</label>
                  <textarea id="medical-clearance-remarks" rows="3" maxLength="500" value={remarks} onChange={(event) => setRemarks(event.target.value)} />
                  <div className="ipd-medical-clearance__actions">
                    <button type="button" className="approve" disabled={!remarks.trim() || submitting} onClick={() => void submitDecision('APPROVED')}>Approve Medical Clearance</button>
                    <button type="button" className="reject" disabled={!remarks.trim() || submitting} onClick={() => void submitDecision('REJECTED')}>Reject Medical Clearance</button>
                  </div>
                </section>
              ) : (
                <section className="ipd-medical-clearance__decision">
                  <label htmlFor="medical-clearance-rereview">Audited re-review reason (required)</label>
                  <textarea id="medical-clearance-rereview" rows="3" maxLength="500" value={remarks} onChange={(event) => setRemarks(event.target.value)} />
                  <button type="button" disabled={!remarks.trim() || submitting} onClick={() => void submitReReview()}>Request Medical Re-review</button>
                </section>
              )}
              {details.canManageCoveringDoctors && (
                <section className="ipd-medical-clearance__cover">
                  <h3>Covering Doctor authorization</h3>
                  <form onSubmit={submitCoverAuthorization}>
                    <label>Doctor<select required value={coverDoctorId} onChange={(event) => setCoverDoctorId(event.target.value)}>
                      <option value="">Select a branch Doctor</option>
                      {details.coveringDoctorCandidates?.map((candidate) => (
                        <option key={candidate.doctorProfileId} value={candidate.doctorProfileId}>
                          {candidate.doctorName}{candidate.specialization ? ` · ${candidate.specialization}` : ''}
                        </option>
                      ))}
                    </select></label>
                    <label>Valid from<input required type="datetime-local" value={coverStart} onChange={(event) => setCoverStart(event.target.value)} /></label>
                    <label>Valid until<input required type="datetime-local" value={coverEnd} onChange={(event) => setCoverEnd(event.target.value)} /></label>
                    <button type="submit" disabled={!coverDoctorId || submitting}>Authorize covering Doctor</button>
                  </form>
                  <div className="ipd-medical-clearance__cover-list">
                    {details.coveringAuthorizations?.map((authorization) => (
                      <article key={authorization.id}>
                        <div>
                          <strong>{authorization.doctorName}</strong>
                          <span>{authorization.effective ? 'Effective' : authorization.revokedAt ? 'Revoked' : 'Expired or not yet effective'}</span>
                          <small>{new Date(authorization.validFrom).toLocaleString()} – {new Date(authorization.validUntil).toLocaleString()}</small>
                          <small>Authorized by {authorization.authorizedByName} · {new Date(authorization.authorizedAt).toLocaleString()}</small>
                          {authorization.revocationReason && <small>Revocation: {authorization.revocationReason}</small>}
                        </div>
                        {!authorization.revokedAt && (
                          <button type="button" onClick={() => setRevocation({ id: authorization.id, reason: '' })}>Revoke</button>
                        )}
                      </article>
                    ))}
                  </div>
                  {revocation.id && <form className="ipd-medical-clearance__revoke" onSubmit={submitRevocation}>
                    <label>Revocation reason<input required maxLength="500" value={revocation.reason} onChange={(event) => setRevocation((current) => ({ ...current, reason: event.target.value }))} /></label>
                    <button type="submit" disabled={!revocation.reason.trim() || submitting}>Confirm revocation</button>
                  </form>}
                </section>
              )}
            </>
          )}
        </section>
      </div>
    </main>
  );
}
