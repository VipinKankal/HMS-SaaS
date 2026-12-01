import { useState, useEffect } from 'react';
import { X, Check, Search, FileText, AlertCircle } from 'lucide-react';

import {
  searchPatients,
  createAdmission,
  fetchAvailableBeds,
  fetchAdmissionTypes,
  fetchPatient,
  fetchEffectiveAdmissionPricing,
  fetchEffectiveBedPricing,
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
  const [wardId, setWardId] = useState('');
  const [roomId, setRoomId] = useState('');
  const [selectedProfile, setSelectedProfile] = useState(null);
  const [admissionPricing, setAdmissionPricing] = useState(null);
  const [bedPricing, setBedPricing] = useState(null);
  const [reviewing, setReviewing] = useState(false);
  const [profileLoading, setProfileLoading] = useState(false);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    Promise.all([fetchAvailableBeds(), fetchAdmissionTypes(), fetchEffectiveAdmissionPricing()])
      .then(([bedRows, typeRows, pricing]) => {
        if (!active) return;
        setBeds(bedRows);
        setAdmissionTypes(typeRows);
        setAdmissionPricing(pricing);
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

  async function selectPatient(row) {
    setPatient(row);
    setPatients([]);
    setSelectedProfile(null);
    setProfileLoading(true);
    setError('');
    try {
      setSelectedProfile(await fetchPatient(row.id));
    } catch (failure) {
      setError(failure.message || 'Patient profile could not be loaded.');
    } finally {
      setProfileLoading(false);
    }
  }

  const wards = [...new Map(beds.map((bed) => [bed.wardId, {
    id: bed.wardId,
    name: bed.wardName || bed.wardId,
  }])).values()];
  const rooms = beds
    .filter((bed) => !wardId || bed.wardId === wardId)
    .filter((bed, index, rows) => rows.findIndex((row) => row.roomId === bed.roomId) === index)
    .map((bed) => ({ id: bed.roomId, name: bed.roomNumber || bed.roomId }));
  const filteredBeds = beds.filter((bed) =>
    (!wardId || bed.wardId === wardId) &&
    (!roomId || bed.roomId === roomId)
  );

  async function submit(event) {
    event.preventDefault();
    if (submitting || reviewing || !patient || !bedId) return;
    setReviewing(true);
  }

  async function confirmAdmission() {
    if (submitting || !patient || !bedId) return;
    setSubmitting(true);
    setError('');
    try {
      const refreshedBeds = await fetchAvailableBeds();
      if (!refreshedBeds.some((bed) => bed.id === bedId)) {
        setBeds(refreshedBeds);
        setBedId('');
        setBedPricing(null);
        setReviewing(false);
        throw new Error('The selected bed is no longer available. Refreshing bed availability.');
      }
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
      setReviewing(false);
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
              {patients.length > 0 && <div className="admission-search-results">{patients.map((row) => <div key={row.id}><div><strong>{patientName(row)}</strong><span>{row.uhid || row.id}</span></div><button type="button" onClick={() => void selectPatient(row)}>Select</button></div>)}</div>}
              {patient && <div className="admission-selected-patient"><div><Check size={15} /><span>Selected: <strong>{selectedProfile?.firstName ? patientName(selectedProfile) : patientName(patient)}</strong> · {patient.uhid || patient.id}</span></div><button type="button" onClick={() => { setPatient(null); setSelectedProfile(null); setBedId(''); setBedPricing(null); }}>Change</button></div>}
              {profileLoading && <p className="ipd-discharge-feedback" role="status">Loading selected patient profile…</p>}
              {selectedProfile && (
                <div className="admission-review-summary">
                  <strong>Selected patient profile</strong>
                  <span>Date of birth: {selectedProfile.dateOfBirth || '—'} · UHID: {selectedProfile.uhid || '—'} · Status: {selectedProfile.status || '—'}</span>
                </div>
              )}
            </section>
            <section className="admission-section">
              <div className="admission-section-heading"><div><span>02</span><div><h3>Admission and bed</h3><p>Only configured admission types and available beds are selectable.</p></div></div></div>
              <div className="admission-field-grid">
                <label className="admission-field"><span>Admission type</span><select value={admissionTypeId} onChange={(event) => setAdmissionTypeId(event.target.value)}><option value="">Select type</option>{admissionTypes.map((type) => <option value={type.id} key={type.id}>{type.name}</option>)}</select></label>
                <label className="admission-field"><span>Ward</span><select value={wardId} onChange={(event) => { setWardId(event.target.value); setRoomId(''); setBedId(''); setBedPricing(null); }}><option value="">All wards</option>{wards.map((ward) => <option value={ward.id} key={ward.id}>{ward.name}</option>)}</select></label>
                <label className="admission-field"><span>Room</span><select value={roomId} onChange={(event) => { setRoomId(event.target.value); setBedId(''); setBedPricing(null); }}><option value="">All rooms</option>{rooms.map((room) => <option value={room.id} key={room.id}>{room.name}</option>)}</select></label>
                <label className="admission-field"><span>Available bed</span><select required value={bedId} onChange={async (event) => { const nextBedId = event.target.value; setBedId(nextBedId); setBedPricing(null); if (nextBedId) { try { setBedPricing(await fetchEffectiveBedPricing(nextBedId)); } catch (failure) { setError(failure.message || 'Bed pricing could not be loaded.'); } } }}><option value="">Select bed</option>{filteredBeds.map((bed) => <option key={bed.id} value={bed.id}>{bed.wardName || bed.wardId} · Room {bed.roomNumber || bed.roomId} · Bed {bed.bedNumber} · {bed.bedType || 'Bed'}</option>)}</select></label>
                <label className="admission-field span-two"><span>Reason for admission</span><textarea value={reason} onChange={(event) => setReason(event.target.value)} maxLength={1000} rows={3} /></label>
              </div>
              <p className="ipd-discharge-note">Configured hospital pricing and admission rules are applied by the server.</p>
              {selectedProfile && (
                <div className="admission-charge-note">
                  <strong>Backend charge preview</strong>
                  <span>Admission: {admissionPricing?.status === 'CONFIGURED' && admissionPricing?.price
                    ? `${admissionPricing.price.amount} ${admissionPricing.price.currency} · effective ${admissionPricing.price.effectiveFrom || '—'}`
                    : 'Pricing required — confirmation is blocked by server validation.'}</span>
                  <span>Bed accommodation: {bedPricing?.status === 'PRICE_READY' && bedPricing?.price
                    ? `${bedPricing.price.amount} ${bedPricing.price.currency} / day · effective ${bedPricing.price.effectiveFrom || '—'}`
                    : bedId ? 'Pricing required — confirmation is blocked.' : 'Select an available bed to load effective pricing.'}</span>
                </div>
              )}
              {reviewing && (
                <div className="admission-review-summary" role="region" aria-label="Admission review">
                  <strong>Review before confirmation</strong>
                  <span>Patient: {patientName(patient)} · {patient.uhid || patient.id}</span>
                  <span>Bed: {filteredBeds.find((bed) => bed.id === bedId)?.bedNumber || bedId}</span>
                  <span>Reason: {reason.trim() || 'Not provided'}</span>
                </div>
              )}
            </section>
          </div>
          <footer className="admission-form-footer">
            <button type="button" className="admission-text-button" onClick={onCancel}>Cancel</button>
            {reviewing ? (
              <>
                <button type="button" className="admission-text-button" onClick={() => setReviewing(false)}>Back to edit</button>
                <button type="button" className="admission-submit-button" disabled={submitting} onClick={() => void confirmAdmission()}>
                  <Check size={15} />{submitting ? 'Creating…' : 'Confirm admission'}
                </button>
              </>
            ) : (
              <button type="submit" className="admission-submit-button" disabled={
                loading || submitting || !patient || !bedId ||
                admissionPricing?.status !== 'CONFIGURED' ||
                bedPricing?.status !== 'PRICE_READY'
              }>
                <Check size={15} />{loading ? 'Loading options…' : 'Review admission'}
              </button>
            )}
          </footer>
        </form>
      </section>
    </div>
  );
}
