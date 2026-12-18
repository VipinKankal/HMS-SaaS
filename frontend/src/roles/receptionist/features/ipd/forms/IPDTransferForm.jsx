import React, { useState, useEffect } from 'react';
import { X, BedDouble, ChevronDown, ArrowLeftRight } from 'lucide-react';

import IPDPatientAdmissionFields from './IPDPatientAdmissionFields';
import {
  fetchBed,
  transferBed,
  fetchAvailableBeds,
  fetchActiveBedAssignment,
  fetchEffectiveBedPricing,
} from '../services/ipdApi';

function isPriceReady(pricing) {
  return pricing?.status === 'PRICE_READY' && Boolean(pricing.price);
}

function bedLabel(bed) {
  if (!bed) return 'Current placement unavailable';
  return `${bed.wardName || bed.wardId || 'Ward'} · Room ${bed.roomNumber || '—'} · Bed ${bed.bedNumber || bed.id}`;
}

export function IPDTransferForm({
  admission = null,
  patient = null,
  sessionRole,
  onCancel = () => {},
  onSubmit = () => {},
}) {
  const [selectedAdmission, setSelectedAdmission] = useState(() => (admission?.id ? admission : null));
  const [loading, setLoading] = useState(true);
  const [loadingError, setLoadingError] = useState('');
  const [optionsAttempt, setOptionsAttempt] = useState(0);
  const [assignment, setAssignment] = useState(null);
  const [currentBed, setCurrentBed] = useState(null);
  const [availableBeds, setAvailableBeds] = useState([]);
  const [destinationBedId, setDestinationBedId] = useState('');
  const [pricing, setPricing] = useState(null);
  const [pricingError, setPricingError] = useState('');
  const [pricingAttempt, setPricingAttempt] = useState(0);
  const [pricingLoading, setPricingLoading] = useState(false);
  const [reason, setReason] = useState('');
  const [review, setReview] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [closed, setClosed] = useState(false);
  const activeAdmission = admission?.id ? admission : selectedAdmission;

  function handleAdmissionSelection({ admission: nextAdmission }) {
    setSelectedAdmission(nextAdmission);
    setDestinationBedId('');
    setReason('');
    setReview(false);
    setError('');
  }

  function handleCancel(event) {
    event?.preventDefault();
    event?.stopPropagation();
    setClosed(true);
    onCancel();
  }

  useEffect(() => {
    let active = true;
    if (!activeAdmission?.id) {
      setLoading(false);
      setLoadingError('');
      setAssignment(null);
      setCurrentBed(null);
      setAvailableBeds([]);
      setDestinationBedId('');
      return () => {
        active = false;
      };
    }
    setLoading(true);
    setLoadingError('');
    Promise.all([
      fetchActiveBedAssignment(activeAdmission.id, sessionRole),
      fetchAvailableBeds(sessionRole),
    ]).then(async ([currentAssignment, beds]) => {
      if (!currentAssignment?.id || !currentAssignment?.bedId
        || String(currentAssignment.status).toUpperCase() !== 'ACTIVE') {
        throw new Error('This admission has no active bed assignment to transfer.');
      }
      const current = await fetchBed(currentAssignment.bedId, sessionRole);
      if (!active) return;
      setAssignment(currentAssignment);
      setCurrentBed(current);
      setAvailableBeds(beds.filter((bed) => bed.id !== currentAssignment.bedId
        && String(bed.status).toUpperCase() === 'AVAILABLE'));
    }).catch((requestError) => {
      if (active) setLoadingError(requestError.message || 'Transfer options could not be loaded.');
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => {
      active = false;
    };
  }, [activeAdmission?.id, sessionRole, optionsAttempt]);

  useEffect(() => {
    let active = true;
    setPricing(null);
    setPricingError('');
    setPricingLoading(Boolean(destinationBedId));
    if (!destinationBedId) return () => { active = false; };
    fetchEffectiveBedPricing(destinationBedId, sessionRole).then((result) => {
      if (active) setPricing(result);
    }).catch((requestError) => {
      if (active) setPricingError(requestError.message || 'Destination bed pricing could not be loaded.');
    }).finally(() => {
      if (active) setPricingLoading(false);
    });
    return () => {
      active = false;
    };
  }, [destinationBedId, sessionRole, pricingAttempt]);

  if (closed) return null;

  const destinationBed = availableBeds.find((bed) => bed.id === destinationBedId);
  const canReview = Boolean(
    assignment
    && destinationBed
    && reason.trim()
    && isPriceReady(pricing),
  );

  async function handleConfirm() {
    if (submitting || !canReview) return;
    setError('');
    setSubmitting(true);
    try {
      const [currentAssignment, refreshedBeds, refreshedPricing] = await Promise.all([
        fetchActiveBedAssignment(activeAdmission.id, sessionRole),
        fetchAvailableBeds(sessionRole),
        fetchEffectiveBedPricing(destinationBedId, sessionRole),
      ]);
      if (currentAssignment?.id !== assignment.id
        || currentAssignment?.bedId !== assignment.bedId) {
        setAssignment(null);
        setCurrentBed(null);
        throw new Error('The active bed assignment changed. Reload the admission before transferring.');
      }
      if (!refreshedBeds.some((bed) => bed.id === destinationBedId
        && String(bed.status).toUpperCase() === 'AVAILABLE')) {
        setAvailableBeds(refreshedBeds.filter((bed) => bed.id !== assignment.bedId
          && String(bed.status).toUpperCase() === 'AVAILABLE'));
        setDestinationBedId('');
        setReview(false);
        throw new Error('The selected bed is no longer available. Choose another available bed.');
      }
      if (!isPriceReady(refreshedPricing)) {
        setReview(false);
        throw new Error('Published pricing is not available for the selected bed.');
      }
      const result = await transferBed(activeAdmission.id, {
        bedId: destinationBedId,
        reason: reason.trim(),
      }, sessionRole);
      onSubmit(result);
    } catch (requestError) {
      setError(requestError.message || 'Bed transfer could not be completed.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="ipd-admission-drawer-backdrop" onClick={handleCancel}>
      <div
        className="ipd-admission-drawer ipd-discharge-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="ipd-transfer-title"
        onClick={(event) => event.stopPropagation()}
      >
        <div className="ipd-modal-header">
          <div className="ipd-modal-title-group">
            <span className="ipd-modal-icon"><BedDouble size={18} /></span>
            <div>
              <h3 id="ipd-transfer-title" className="ipd-modal-title">Transfer bed</h3>
              {activeAdmission && (
                <p className="ipd-modal-subtitle">
                  {patient?.firstName || activeAdmission.patientName || 'Patient'} · {activeAdmission.admissionNumber || activeAdmission.id}
                </p>
              )}
            </div>
          </div>
          <button type="button" className="ipd-modal-close" aria-label="Close" onClick={handleCancel}>
            <X size={16} />
          </button>
        </div>

        <form className="ipd-modal-body ipd-discharge-modal-body" onSubmit={(event) => {
          event.preventDefault();
          if (!review && canReview) setReview(true);
          else if (review) handleConfirm();
        }}>
          <IPDPatientAdmissionFields
            sessionRole={sessionRole}
            initialAdmission={admission?.id ? admission : null}
            initialPatient={patient}
            onSelectionChange={handleAdmissionSelection}
          />
          {loading && <div role="status">Loading active bed assignment…</div>}
          {loadingError && (
            <div role="alert">
              {loadingError}{' '}
              <button
                type="button"
                className="ipd-btn-secondary"
                disabled={loading}
                onClick={() => setOptionsAttempt((attempt) => attempt + 1)}
              >
                {loading ? 'Retrying…' : 'Retry transfer options'}
              </button>
            </div>
          )}
          {error && <div role="alert">{error}</div>}
          {!loading && assignment && currentBed && (
            <div className="ipd-placement-box">
              <span className="ipd-placement-label">Current placement</span>
              <div className="ipd-placement-value">{bedLabel(currentBed)}</div>
            </div>
          )}

          {!review && (
            <>
              {activeAdmission && !loading && !assignment && !loadingError && (
                <div role="status">Select an active admission to load the current bed placement.</div>
              )}
              <div className="ipd-form-group">
                <label htmlFor="ipd-transfer-bed">Available destination bed</label>
                <div className="ipd-select-wrap full">
                  <select
                    id="ipd-transfer-bed"
                    value={destinationBedId}
                    disabled={loading || !assignment}
                    onChange={(event) => {
                      setError('');
                      setDestinationBedId(event.target.value);
                    }}
                  >
                    <option value="">Choose an available bed</option>
                    {availableBeds.map((bed) => (
                      <option key={bed.id} value={bed.id}>{bedLabel(bed)}</option>
                    ))}
                  </select>
                  <ChevronDown size={15} className="ipd-select-chevron" />
                </div>
                {pricing && isPriceReady(pricing) && (
                  <span>{pricing.price.amount} {pricing.price.currency || pricing.price.currencyCode} / day</span>
                )}
                {pricing && !isPriceReady(pricing) && (
                  <span role="alert">Published pricing is not available for this bed.</span>
                )}
                {pricingError && (
                  <span role="alert">
                    {pricingError}{' '}
                    <button
                      type="button"
                      className="ipd-btn-secondary"
                      disabled={pricingLoading}
                      onClick={() => setPricingAttempt((attempt) => attempt + 1)}
                    >
                      {pricingLoading ? 'Retrying…' : 'Retry bed pricing'}
                    </button>
                  </span>
                )}
              </div>
              <div className="ipd-form-group">
                <label htmlFor="ipd-transfer-reason">Transfer reason</label>
                <textarea
                  id="ipd-transfer-reason"
                  rows={3}
                  value={reason}
                  disabled={loading || !assignment}
                  onChange={(event) => setReason(event.target.value)}
                  required
                />
              </div>
            </>
          )}

          {!loading && review && (
            <section aria-label="Transfer review">
              <h4>Review transfer</h4>
              <p>From: {bedLabel(currentBed)}</p>
              <p>To: {destinationBed ? bedLabel(destinationBed) : '—'}</p>
              <p>Reason: {reason}</p>
              <p>The existing admission and continuous bill will remain unchanged.</p>
            </section>
          )}

          <div className="ipd-modal-footer">
            <button type="button" className="ipd-btn-secondary" onClick={handleCancel}>Cancel</button>
            {review && (
              <button type="button" className="ipd-btn-secondary" onClick={() => setReview(false)} disabled={submitting}>
                Edit transfer
              </button>
            )}
            {review ? (
              <button type="submit" className="ipd-btn-primary" disabled={submitting}>
                <ArrowLeftRight size={15} />
                {submitting ? 'Transferring…' : 'Confirm transfer'}
              </button>
            ) : (
              <button type="submit" className="ipd-btn-primary" disabled={loading || !canReview}>
                Review transfer
              </button>
            )}
          </div>
        </form>
      </div>
    </div>
  );
}

export default IPDTransferForm;
