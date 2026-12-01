import { useMemo, useState, useEffect } from 'react';
import { X, Check, Search, FileText, AlertCircle } from 'lucide-react';

import {
  fetchBed,
  transferBed,
  fetchAvailableBeds,
  fetchActiveBedAssignment,
  fetchEffectiveBedPricing,
} from '../services/ipdApi';

const patientName = (patient) =>
  [patient?.firstName, patient?.middleName, patient?.lastName].filter(Boolean).join(' ') || 'Patient';

const placement = (bed) =>
  bed
    ? `${bed.wardName || bed.wardId || 'Ward'} · Room ${bed.roomNumber || bed.roomId || '—'} · Bed ${bed.bedNumber || bed.id}`
    : 'No active bed assignment';

export function IPDTransferForm({
  admission,
  patient,
  onCancel,
  onSubmit,
  onToast,
  sessionRole = 'RECEPTIONIST',
}) {
  const [assignment, setAssignment] = useState(null);
  const [currentBed, setCurrentBed] = useState(null);
  const [beds, setBeds] = useState([]);
  const [bedId, setBedId] = useState('');
  const [wardId, setWardId] = useState('');
  const [roomId, setRoomId] = useState('');
  const [reason, setReason] = useState('');
  const [pricing, setPricing] = useState(null);
  const [loading, setLoading] = useState(true);
  const [pricingLoading, setPricingLoading] = useState(false);
  const [reviewing, setReviewing] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError('');
      try {
        const [currentAssignment, availableBeds] = await Promise.all([
          fetchActiveBedAssignment(admission.id, sessionRole),
          fetchAvailableBeds(sessionRole),
        ]);
        if (!currentAssignment) {
          throw new Error('This admission has no active bed assignment to transfer.');
        }
        const bed = await fetchBed(currentAssignment.bedId, sessionRole);
        if (!active) return;
        setAssignment(currentAssignment);
        setCurrentBed(bed);
        setBeds(availableBeds);
      } catch (failure) {
        if (active) setError(failure.message || 'Transfer options could not be loaded.');
      } finally {
        if (active) setLoading(false);
      }
    }
    void load();
    return () => {
      active = false;
    };
  }, [admission.id, sessionRole]);

  useEffect(() => {
    if (!bedId) {
      setPricing(null);
      return undefined;
    }
    let active = true;
    setPricingLoading(true);
    setPricing(null);
    fetchEffectiveBedPricing(bedId, sessionRole)
      .then((result) => {
        if (active) setPricing(result);
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Destination bed pricing could not be loaded.');
      })
      .finally(() => {
        if (active) setPricingLoading(false);
      });
    return () => {
      active = false;
    };
  }, [bedId, sessionRole]);

  const destinationBeds = beds.filter((bed) => bed.id !== assignment?.bedId);
  const wards = useMemo(
    () => [...new Map(destinationBeds.map((bed) => [bed.wardId, {
      id: bed.wardId,
      name: bed.wardName || bed.wardId,
    }])).values()],
    [destinationBeds],
  );
  const rooms = useMemo(
    () => [...new Map(destinationBeds
      .filter((bed) => !wardId || bed.wardId === wardId)
      .map((bed) => [bed.roomId, {
        id: bed.roomId,
        name: bed.roomNumber || bed.roomId,
      }])).values()],
    [destinationBeds, wardId],
  );
  const filteredBeds = destinationBeds.filter((bed) =>
    (!wardId || bed.wardId === wardId) && (!roomId || bed.roomId === roomId),
  );
  const selectedBed = destinationBeds.find((bed) => bed.id === bedId);

  function review(event) {
    event.preventDefault();
    if (!assignment || !bedId || pricing?.status !== 'PRICE_READY' || submitting) return;
    setError('');
    setReviewing(true);
  }

  async function confirmTransfer() {
    if (!assignment || !bedId || submitting) return;
    setSubmitting(true);
    setError('');
    try {
      const [currentAssignment, availableBeds] = await Promise.all([
        fetchActiveBedAssignment(admission.id, sessionRole),
        fetchAvailableBeds(sessionRole),
      ]);
      if (!currentAssignment || currentAssignment.id !== assignment.id) {
        throw new Error('The active bed assignment changed. Reload the admission before transferring.');
      }
      if (!availableBeds.some((bed) => bed.id === bedId)) {
        setBeds(availableBeds);
        setBedId('');
        setReviewing(false);
        throw new Error('The destination bed is no longer available. Choose another available bed.');
      }
      const result = await transferBed(admission.id, {
        bedId,
        reason: reason.trim() || null,
      }, sessionRole);
      onToast?.(`Transfer completed to ${placement(selectedBed)}.`);
      onSubmit(result);
    } catch (failure) {
      setError(failure.message || 'The bed transfer could not be completed.');
      setReviewing(false);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="ipd-form-page admission-backdrop">
      <section className="ipd-form-page-card admission-modal" aria-labelledby="ipd-transfer-title">
        <header className="admission-modal-header">
          <div>
            <span className="ipd-modal-icon"><FileText size={18} /></span>
            <div>
              <h2 id="ipd-transfer-title">Transfer patient bed</h2>
              <p>Choose an available destination in this authorized branch.</p>
            </div>
          </div>
          <button className="ipd-close-button" type="button" aria-label="Close transfer form" onClick={onCancel}><X size={18} /></button>
        </header>
        <form className="admission-form ipd-discharge-form" onSubmit={review}>
          <div className="admission-scroll-content">
            {error && <div className="ipd-discharge-error" role="alert"><AlertCircle size={15} />{error}</div>}
            <section className="admission-section">
              <div className="admission-section-heading"><div><span>01</span><div><h3>Active admission</h3><p>Verify the patient and current placement before selecting a destination.</p></div></div></div>
              <div className="ipd-discharge-admission-grid">
                <div><span>Patient</span><strong>{patientName(patient)} · {patient?.uhid || admission.patientId}</strong></div>
                <div><span>Admission</span><strong>{admission.admissionNumber || admission.id}</strong></div>
                <div><span>Status</span><strong>{admission.status}</strong></div>
                <div><span>Current Ward / Room / Bed</span><strong>{loading ? 'Loading current placement…' : placement(currentBed)}</strong></div>
              </div>
            </section>
            <section className="admission-section">
              <div className="admission-section-heading"><div><span>02</span><div><h3>Destination bed</h3><p>Only backend-returned available beds are listed; assignment rules are revalidated on transfer.</p></div></div></div>
              <div className="admission-field-grid">
                <label className="admission-field"><span>Ward</span><select value={wardId} onChange={(event) => { setWardId(event.target.value); setRoomId(''); setBedId(''); }}><option value="">All wards</option>{wards.map((ward) => <option key={ward.id} value={ward.id}>{ward.name}</option>)}</select></label>
                <label className="admission-field"><span>Room</span><select value={roomId} onChange={(event) => { setRoomId(event.target.value); setBedId(''); }}><option value="">All rooms</option>{rooms.map((room) => <option key={room.id} value={room.id}>{room.name}</option>)}</select></label>
                <label className="admission-field span-two"><span>Available destination bed</span><select value={bedId} onChange={(event) => setBedId(event.target.value)}><option value="">Select bed</option>{filteredBeds.map((bed) => <option key={bed.id} value={bed.id}>{placement(bed)} · {bed.bedType || 'Bed'}</option>)}</select></label>
                <label className="admission-field span-two"><span>Transfer reason</span><textarea rows={2} maxLength={500} value={reason} onChange={(event) => setReason(event.target.value)} /></label>
              </div>
              {bedId && <div className="admission-charge-note" role="status"><strong>Effective destination pricing</strong><span>{pricingLoading ? 'Loading current price…' : pricing?.status === 'PRICE_READY' && pricing.price ? `${pricing.price.amount} ${pricing.price.currency} / day · effective ${pricing.price.effectiveFrom || '—'}` : 'No effective price is available for this bed; transfer confirmation is blocked.'}</span></div>}
              {!loading && !destinationBeds.length && <p className="ipd-discharge-empty">No other price-ready available beds are returned for this branch.</p>}
              {reviewing && <div className="admission-review-summary" role="region" aria-label="Transfer review"><strong>Review transfer</strong><span>Patient: {patientName(patient)} · {admission.admissionNumber || admission.id}</span><span>From: {placement(currentBed)}</span><span>To: {placement(selectedBed)}</span><span>Reason: {reason.trim() || 'Not provided'}</span></div>}
            </section>
          </div>
          <footer className="admission-form-footer">
            <button type="button" className="admission-text-button" onClick={onCancel}>Cancel</button>
            {reviewing ? (
              <>
                <button type="button" className="admission-text-button" onClick={() => setReviewing(false)}>Back to edit</button>
                <button type="button" className="admission-submit-button" disabled={submitting} onClick={() => void confirmTransfer()}><Check size={15} />{submitting ? 'Transferring…' : 'Confirm transfer'}</button>
              </>
            ) : (
              <button type="submit" className="admission-submit-button" disabled={loading || submitting || !assignment || !bedId || pricingLoading || pricing?.status !== 'PRICE_READY'}><Search size={14} />Review transfer</button>
            )}
          </footer>
        </form>
      </section>
    </div>
  );
}
