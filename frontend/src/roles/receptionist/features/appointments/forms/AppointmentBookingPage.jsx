import '../styles/AppointmentManagement.css';

import { useNavigate } from 'react-router-dom';
import { useMemo, useState, useEffect } from 'react';
import { Search, Clock3, ArrowRight, ShieldCheck, CalendarDays } from 'lucide-react';

import { initialsOf } from '../../patients/services/patientMappers';
import { fetchGenderMasters } from '../../patients/services/patientApi';
import {
  ageFromDob,
  toUiAppointment,
  mapAppointmentStatus,
  buildAppointmentPayload,
  todayInputValue as tiValue,
} from '../../appointments/services/appointmentMappers';
import {
  fetchDepartments,
  createAppointment,
  fetchBookingDoctors,
  fetchAppointmentList,
  fetchConsultationFee,
  fetchAppointmentTypes,
  fetchPatientDirectory,
  getReceptionistContext,
  fetchReceptionistDoctors,
} from '../../appointments/services/appointmentApi';

const rescheduleReasons = [
  'Patient Requested',
  'Doctor Unavailable',
  'Schedule Conflict',
  'Hospital Requested',
  'Other',
];
const cancellationReasons = [
  'Patient Requested',
  'Doctor Unavailable',
  'Patient Unable to Attend',
  'Schedule Conflict',
  'Duplicate Appointment',
  'Hospital Requested',
  'Other',
];

function text(value) {
  return String(value ?? '').trim();
}

function toBookingPatient(row, genderMap) {
  const name =
    [row.firstName, row.middleName, row.lastName].map(text).filter(Boolean).join(' ') ||
    'Unnamed patient';
  const active = text(row.status).toUpperCase() === 'ACTIVE';
  return {
    id: text(row.uhid),
    backendId: row.id,
    uhid: row.uhid,
    name,
    initials: initialsOf(name),
    gender: genderMap.get(row.genderId) ?? '—',
    age: ageFromDob(row.dateOfBirth),
    mobile: text(row.phone) || 'No mobile on record',
    patientType: 'Existing patient',
    status: active ? 'Active' : 'Inactive',
  };
}

function Field({ label, children }) {
  return (
    <label className="appointment-field">
      <span>{label}</span>
      {children}
    </label>
  );
}

export function AppointmentBookingPage({ onBack, onToast }) {
  const navigate = useNavigate();

  // --- Live data state ---
  const [appointments, setAppointments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [departments, setDepartments] = useState([]);
  const [appointmentTypes, setAppointmentTypes] = useState([]);
  const [doctors, setDoctors] = useState([]);
  const [schedulesByDoctor, setSchedulesByDoctor] = useState(new Map());
  const [genderMap, setGenderMap] = useState(new Map());
  const [branchName, setBranchName] = useState('Current branch');
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState('All appointments');
  // --- Booking form state ---
  const [patientResults, setPatientResults] = useState([]);
  const [patientSearching, setPatientSearching] = useState(false);
  const [patientError, setPatientError] = useState(null);
  const [selectedPatient, setSelectedPatient] = useState(null);
  const [appointmentType, setAppointmentType] = useState('New');
  const [department, setDepartment] = useState('');
  const [doctor, setDoctor] = useState('');
  const [date, setDate] = useState('');
  const [slot, setSlot] = useState('');
  const [visitMode, setVisitMode] = useState('Hospital Visit');
  const [reasonBrief, setReasonBrief] = useState('');
  const [notes, setNotes] = useState('');
  const [recommendation, setRecommendation] = useState('');
  const [fee, setFee] = useState(null);
  const [feeLoading, setFeeLoading] = useState(false);
  const [feeError, setFeeError] = useState(null);
  const [recommendedDate, setRecommendedDate] = useState('');
  const [eligibility, setEligibility] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState(null);
  const [success, setSuccess] = useState(false);
  const [step, setStep] = useState('details');
  const [patientQuery, setPatientQuery] = useState('');

  // Derived computed values
  const selectedDeptId = department
    ? (departments.find((d) => d.name === department)?.id ?? '')
    : '';
  const appointmentTypeId = appointmentTypes.length > 0 ? appointmentTypes[0].id : '';
  const slotStartAt = slot ? slot : '';
  const slotEndAt = slot
    ? new Date(slot + ':00').toISOString().replace('T', ' ').replace('.000', '')
    : '';
  const doctorId = doctor
    ? (doctors.find((d) => d.specialization || d.id === doctor)?.id ?? '')
    : '';
  const matchingPatients = useMemo(() => {
    const q = (patientQuery || '').trim().toLowerCase();
    if (!q || selectedPatient) return [];
    return patientResults.filter((patient) =>
      `${patient.name} ${patient.id} ${patient.uhid} ${patient.mobile}`.toLowerCase().includes(q)
    );
  }, [patientQuery, selectedPatient, patientResults]);
  const today2 = new Date();
  const minimumDate = `${today2.getFullYear()}-${String(today2.getMonth() + 1).padStart(2, '0')}-${String(today2.getDate()).padStart(2, '0')}`;
  const showPatientResults = patientQuery.trim().length > 0 && !selectedPatient;

  function resetForm() {
    setStep('details');
    setPatientQuery('');
    setSelectedPatient(null);
    setAppointmentType('New');
    setDepartment('');
    setDoctor('');
    setDate('');
    setSlot('');
    setVisitMode('Hospital Visit');
    setReasonBrief('');
    setNotes('');
    setRecommendation('');
    setSubmitting(false);
    setSubmitError(null);
    setSuccess(false);
    setFee(null);
    setFeeLoading(false);
    setFeeError(null);
    setRecommendedDate('');
    setEligibility(null);
  }

  function returnToAppointments() {
    resetForm();
    onToast?.('Returned to appointments.');
    navigate(-1);
  }

  function handleReview(event) {
    event.preventDefault();
    if (!selectedPatient) return;
    setStep('review');
  }

  function selectDepartment(value) {
    setDepartment(value);
    setDoctor('');
    setSlot('');
  }

  function formatSlotLabel(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', hour12: true });
  }

  useEffect(() => {
    if (step !== 'review' || !doctor || !selectedPatient?.backendId) return () => {};
    let cancelled = false;
    setFeeLoading(true);
    setFeeError(null);
    fetchConsultationFee({
      doctorId,
      appointmentTypeId,
      patientId: selectedPatient.backendId,
      scheduledAt: slotStartAt,
    })
      .then((res) => {
        if (cancelled) return;
        setFee({ amount: res.fee, currency: res.currencyCode, eligibility: res.eligibility });
        setEligibility(res.eligibility);
        if (res.eligibility?.eligible) {
          setRecommendedDate(
            res.eligibility.originalConsultationId
              ? res.eligibility.originalConsultationId.toString().slice(0, 8)
              : ''
          );
        }
      })
      .catch((e) => {
        if (!cancelled) setFeeError(e.message);
      })
      .finally(() => {
        if (!cancelled) setFeeLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [step, doctor, doctorId, appointmentTypeId, selectedPatient?.backendId, slotStartAt]);

  useEffect(() => {
    let cancelled = false;
    async function load() {
      try {
        const { branchId, branchName: bname } = await getReceptionistContext();
        if (!branchId) throw new Error('Branch session missing.');
        setBranchName(bname);
        const [deptsRes, typesRes, doctorsRes, schedRes, genderRes] = await Promise.all([
          fetchDepartments(branchId),
          fetchAppointmentTypes(),
          fetchReceptionistDoctors(),
          fetchBookingDoctors(),
          fetchGenderMasters(),
        ]);
        setDepartments(deptsRes?.content ?? []);
        setAppointmentTypes(typesRes?.content ?? []);
        setDoctors(doctorsRes);
        setSchedulesByDoctor(
          new Map(
            (schedRes?.doctors ?? []).map((d) => [d.id, schedRes.schedulesByDoctor.get(d.id) ?? []])
          )
        );
        const gm = new Map(genderRes.map((g) => [g.id, text(g.name) || g.code]));
        setGenderMap(gm);
        const list = await fetchAppointmentList({ date: tiValue(), size: 100 });
        const mapped = (list?.content ?? list).map((row) => toUiAppointment(row, gm));
        setAppointments(mapped);
        setLoading(false);
      } catch (err) {
        setError(err.message);
        setLoading(false);
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    load();
    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    const q = patientQuery.trim();
    if (!q || selectedPatient) {
      setPatientResults([]);
      setPatientSearching(false);
      setPatientError(null);
      return () => {};
    }
    let cancelled = false;
    setPatientSearching(true);
    const timer = setTimeout(async () => {
      try {
        const payload = await fetchPatientDirectory({ query: q, size: 8 });
        if (cancelled) return;
        const rows = payload?.content ?? [];
        setPatientResults(rows.map((row) => toBookingPatient(row, genderMap)));
        setPatientError(null);
      } catch (err) {
        if (!cancelled) {
          setPatientResults([]);
          setPatientError(err.message);
        }
      } finally {
        if (!cancelled) setPatientSearching(false);
      }
    }, 300);
    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [patientQuery, selectedPatient, genderMap]);

  // Derived helpers
  function formatDateLabel(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    const compare = Number(new Date(d)) - Number(today);
    if (compare === 0)
      return `Today, ${d.toLocaleDateString('en-IN', { month: 'short', day: 'numeric' })}`;
    const tomorrow = new Date(today);
    tomorrow.setDate(tomorrow.getDate() + 1);
    if (Number(new Date(d)) - Number(tomorrow) === 0)
      return `Tomorrow, ${d.toLocaleDateString('en-IN', { month: 'short', day: 'numeric' })}`;
    return d.toLocaleDateString('en-IN', { weekday: 'short', month: 'short', day: 'numeric' });
  }

  function formatCurrencyAmount(amount, currency) {
    if (amount === null || amount === undefined) return 'Not configured';
    return `${currency || '₹'} ${amount.toLocaleString()}`;
  }

  const mappedStatusesForTable = useMemo(
    () => appointments.map((a) => ({ ...a, status: mapAppointmentStatus(a.rawStatus) })),
    [appointments]
  );
  const filteredTable = useMemo(
    () =>
      mappedStatusesForTable.filter((appt) => {
        const matchesQuery =
          `${appt.id} ${appt.uhid} ${appt.name} ${appt.doctor} ${appt.department}`
            .toLowerCase()
            .includes(query.toLowerCase());
        const matchesFilter = filter === 'All appointments' || appt.status === filter;
        return matchesQuery && matchesFilter;
      }),
    [mappedStatusesForTable, query, filter]
  );
  const scheduledCountTable = mappedStatusesForTable.filter(
    (a) => a.rawStatus === 'BOOKED' || a.rawStatus === 'SCHEDULED' || a.rawStatus === 'CONFIRMED'
  ).length;
  const checkedInCountTable = mappedStatusesForTable.filter(
    (a) => a.rawStatus === 'CHECKED_IN' || a.rawStatus === 'WAITING'
  ).length;
  const completedCountTable = mappedStatusesForTable.filter(
    (a) => a.rawStatus === 'COMPLETED'
  ).length;
  const totalCountTable = mappedStatusesForTable.length;

  // --- Step perimeter ---
  if (step === 'details') {
    return (
      <div className="appointment-booking-page">
        <div className="appointment-page-inner">
          <div className="appointment-page-header">
            <div>
              <div className="appointment-eyebrow">
                APPOINTMENT MANAGEMENT <span>•</span> NEW BOOKING
              </div>
              <h1>Book new appointment</h1>
              <p>Find a registered patient and choose a visit time.</p>
            </div>
            <button type="button" className="appointment-page-back" onClick={returnToAppointments}>
              ← Back to appointments
            </button>
          </div>
          <div className="appointment-form">
            <section className="appointment-section" aria-labelledby="patient-section-title">
              <div className="appointment-section-title">
                <span className="section-number">A</span>
                <div>
                  <h3 id="patient-section-title">Patient search & information</h3>
                  <p>Search by patient name, ID, UHID, or mobile number.</p>
                </div>
              </div>
              <div className="appointment-field patient-search-field">
                <label htmlFor="patient-search">
                  Search patient <span>*</span>
                </label>
                <div className="appointment-search-control">
                  <Search size={16} />
                  <input
                    id="patient-search"
                    value={patientQuery}
                    onChange={(event) => {
                      setPatientQuery(event.target.value);
                      setSelectedPatient(null);
                    }}
                    placeholder="Search registered patients…"
                    autoComplete="off"
                    required={!selectedPatient}
                    aria-expanded={showPatientResults}
                    aria-controls="patient-search-results"
                  />
                </div>
                {showPatientResults && (
                  <div
                    className="patient-results"
                    id="patient-search-results"
                    role="listbox"
                    aria-label="Matching patients"
                  >
                    {patientSearching ? (
                      <p className="patient-empty">Searching patients…</p>
                    ) : patientError ? (
                      <p className="patient-empty">{patientError}</p>
                    ) : matchingPatients.length ? (
                      matchingPatients.map((patient) => (
                        <button
                          type="button"
                          key={patient.backendId || patient.id}
                          role="option"
                          aria-selected="false"
                          onClick={() => {
                            setSelectedPatient(patient);
                            setPatientQuery(`${patient.name} · ${patient.id}`);
                          }}
                        >
                          <span className="result-avatar">{patient.initials}</span>
                          <span className="result-copy">
                            <strong>{patient.name}</strong>
                            <small>
                              {patient.id} · {patient.uhid} · {patient.mobile}
                            </small>
                          </span>
                          <span className="result-status">{patient.status}</span>
                        </button>
                      ))
                    ) : (
                      <p className="patient-empty">No patient matches that search.</p>
                    )}
                  </div>
                )}
              </div>
              {selectedPatient ? (
                <div className="selected-patient-card">
                  <div className="selected-patient-top">
                    <div>
                      <span className="field-kicker">SELECTED PATIENT</span>
                      <strong>{selectedPatient.name}</strong>
                    </div>
                    <button
                      type="button"
                      onClick={() => {
                        setSelectedPatient(null);
                        setPatientQuery('');
                      }}
                    >
                      Change
                    </button>
                  </div>
                  <div className="patient-facts">
                    <div>
                      <span>Patient ID</span>
                      <strong>{selectedPatient.id}</strong>
                    </div>
                    <div>
                      <span>UHID</span>
                      <strong>{selectedPatient.uhid}</strong>
                    </div>
                    <div>
                      <span>Gender</span>
                      <strong>{selectedPatient.gender}</strong>
                    </div>
                    <div>
                      <span>Age</span>
                      <strong>{selectedPatient.age}</strong>
                    </div>
                    <div>
                      <span>Mobile</span>
                      <strong>{selectedPatient.mobile}</strong>
                    </div>
                    <div>
                      <span>Status</span>
                      <strong>{selectedPatient.status}</strong>
                    </div>
                    <div>
                      <span>Patient type</span>
                      <strong>{selectedPatient.patientType}</strong>
                    </div>
                  </div>
                </div>
              ) : (
                <p className="appointment-helper">
                  No patient is selected. Choose a result to continue.
                </p>
              )}
            </section>
            <section className="appointment-section" aria-labelledby="appointment-section-title">
              <div className="appointment-section-title">
                <span className="section-number">B</span>
                <div>
                  <h3 id="appointment-section-title">Appointment information</h3>
                  <p>Choose the department, provider, date, and visit type.</p>
                </div>
              </div>
              <fieldset className="appointment-type-field">
                <legend>
                  Appointment type <span>*</span>
                </legend>
                <div className="appointment-type-options">
                  <label className={appointmentType === 'New' ? 'chosen' : ''}>
                    <input
                      type="radio"
                      name="appointment-type"
                      value="New"
                      checked={appointmentType === 'New'}
                      onChange={() => {
                        setAppointmentType('New');
                        setRecommendation('');
                      }}
                    />
                    New
                  </label>
                  <label className={appointmentType === 'Follow-up' ? 'chosen' : ''}>
                    <input
                      type="radio"
                      name="appointment-type"
                      value="Follow-up"
                      checked={appointmentType === 'Follow-up'}
                      onChange={() => setAppointmentType('Follow-up')}
                    />
                    Follow-up
                  </label>
                </div>
              </fieldset>
              {appointmentType === 'Follow-up' && (
                <div className="appointment-field followup-field">
                  <label htmlFor="followup-reference">
                    Follow-up recommendation <span>*</span>
                  </label>
                  <select
                    id="followup-reference"
                    value={recommendation}
                    onChange={(event) => {
                      setRecommendation(event.target.value);
                      selectDepartment('Cardiology');
                      setDoctor('Dr. James Chen');
                    }}
                    required
                  >
                    <option value="">Select an existing recommendation</option>
                    <option value="REC-0381">REC-0381 · Cardiology follow-up</option>
                  </select>
                  {recommendation && (
                    <div className="followup-details">
                      <span>
                        Original doctor <strong>Dr. James Chen</strong>
                      </span>
                      <span>
                        Recommended date <strong>December 8, 2026</strong>
                      </span>
                      <span>
                        Status <strong>Open</strong>
                      </span>
                      <small>Recommendation details are read-only and clinician-controlled.</small>
                    </div>
                  )}
                </div>
              )}
              <div className="appointment-grid">
                <div className="appointment-field">
                  <label htmlFor="appointment-department">
                    Department <span>*</span>
                  </label>
                  <select
                    id="appointment-department"
                    value={department}
                    onChange={(event) => selectDepartment(event.target.value)}
                    required
                  >
                    <option value="">Select department</option>
                    {departments.map((d) => (
                      <option key={d.id} value={d.name}>
                        {d.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="appointment-field">
                  <label htmlFor="appointment-doctor">
                    Doctor <span>*</span>
                  </label>
                  <select
                    id="appointment-doctor"
                    value={doctor}
                    onChange={(event) => {
                      setDoctor(event.target.value);
                      setSlot('');
                    }}
                    required
                    disabled={!department || (appointmentType === 'Follow-up' && !!recommendation)}
                  >
                    <option value="">
                      {department ? 'Select doctor' : 'Choose a department first'}
                    </option>
                    {doctors.map((d) => {
                      const label = d.specialization
                        ? `${d.specialization} · ${d.qualification}`
                        : 'Doctor';
                      const filtered = schedulesByDoctor.get(d.id) ?? [];
                      const hasSchedules = filtered.some((s) => s.status === 'ACTIVE');
                      return hasSchedules ? (
                        <option key={d.id} value={d.specialization || d.id}>
                          {label}
                        </option>
                      ) : null;
                    })}
                  </select>
                  {appointmentType === 'Follow-up' && recommendation && (
                    <span className="field-hint">Locked to the original recommendation.</span>
                  )}
                </div>
                <div className="appointment-field">
                  <label htmlFor="appointment-date">
                    Appointment date <span>*</span>
                  </label>
                  <div className="appointment-input-icon">
                    <CalendarDays size={15} />
                    <input
                      id="appointment-date"
                      type="date"
                      value={date}
                      min={minimumDate}
                      onChange={(event) => {
                        setDate(event.target.value);
                        setSlot('');
                      }}
                      required
                    />
                  </div>
                </div>
                <div className="appointment-field">
                  <label htmlFor="appointment-slot">
                    Available time slot <span>*</span>
                  </label>
                  <select
                    id="appointment-slot"
                    value={slot}
                    onChange={(event) => setSlot(event.target.value)}
                    required
                    disabled={!doctor || !date}
                  >
                    <option value="">
                      {!doctor || !date ? 'Choose doctor and date first' : 'Select a time slot'}
                    </option>
                  </select>
                </div>
                <div className="appointment-field">
                  <label htmlFor="visit-mode">
                    Visit mode <span>*</span>
                  </label>
                  <select
                    id="visit-mode"
                    value={visitMode}
                    onChange={(event) => setVisitMode(event.target.value)}
                    required
                  >
                    <option>Hospital Visit</option>
                    <option>Online Consultation</option>
                  </select>
                </div>
                <div className="appointment-field">
                  <label htmlFor="appointment-branch">Branch</label>
                  <input id="appointment-branch" value={branchName} readOnly />
                </div>
              </div>
              {doctor && date && (
                <p className="appointment-helper slot-helper">
                  <Clock3 size={13} /> Checking live availability…
                </p>
              )}
              {feeLoading && <p>Checking consultation fee…</p>}
              {feeError && <p className="error">{feeError}</p>}
            </section>
            <section className="appointment-section" aria-labelledby="purpose-section-title">
              <div className="appointment-section-title">
                <span className="section-number">C</span>
                <div>
                  <h3 id="purpose-section-title">Appointment purpose & details</h3>
                  <p>Capture the reason for visit and any notes.</p>
                </div>
              </div>
              <div className="appointment-grid">
                <div className="appointment-field appointment-reason">
                  <label htmlFor="appointment-reason">
                    Appointment reason <span>*</span>
                  </label>
                  <input
                    id="appointment-reason"
                    value={reasonBrief}
                    onChange={(event) => setReasonBrief(event.target.value)}
                    placeholder="e.g. Cardiology consultation"
                    required
                    maxLength={120}
                  />
                </div>
                <div className="appointment-field">
                  <label htmlFor="consultation-fee">Consultation fee</label>
                  <input
                    id="consultation-fee"
                    value={
                      fee
                        ? formatCurrencyAmount(fee.amount, fee.currency)
                        : feeLoading
                          ? 'Checking…'
                          : 'Not configured'
                    }
                    readOnly
                  />
                </div>
                <div className="appointment-field appointment-notes">
                  <label htmlFor="appointment-notes">
                    Additional notes <span className="optional-label">Optional</span>
                  </label>
                  <textarea
                    id="appointment-notes"
                    value={notes}
                    onChange={(event) => setNotes(event.target.value)}
                    rows={3}
                    maxLength={500}
                    placeholder="Add relevant scheduling notes"
                  />
                </div>
              </div>
              <p className="booking-timestamp">
                Booking date & time{' '}
                <span>
                  {new Date().toLocaleString(undefined, {
                    dateStyle: 'medium',
                    timeStyle: 'short',
                  })}
                </span>
              </p>
            </section>
            <div className="appointment-form-footer">
              <button type="button" className="appointment-secondary-button" onClick={resetForm}>
                Reset
              </button>
              <button
                type="button"
                className="appointment-secondary-button"
                onClick={returnToAppointments}
              >
                Cancel
              </button>
              <button
                type="button"
                className="appointment-primary-button"
                disabled={!selectedPatient || feeLoading || Boolean(feeError)}
                onClick={() => {
                  setStep('review');
                }}
              >
                Review appointment <ArrowRight size={15} />
              </button>
            </div>
          </div>
        </div>
      </div>
    );
  }

  if (step === 'review') {
    return (
      <div className="appointment-booking-page">
        <div className="appointment-page-inner">
          <div className="appointment-page-header">
            <div>
              <div className="appointment-eyebrow">
                APPOINTMENT MANAGEMENT <span>•</span> REVIEW
              </div>
              <h1>Review appointment</h1>
              <p>Check the details before booking.</p>
            </div>
            <button type="button" className="appointment-page-back" onClick={returnToAppointments}>
              ← Back to appointments
            </button>
          </div>
          <div className="appointment-review">
            <section className="review-card">
              <div className="review-card-header">
                <div>
                  <span className="field-kicker">APPOINTMENT DETAILS</span>
                  <strong>Confirm booking information</strong>
                </div>
              </div>
              <div className="review-grid">
                <div><span>Patient</span><strong>{selectedPatient?.name} ({selectedPatient?.uhid})</strong></div>
                <div><span>Department</span><strong>{department || '—'}</strong></div>
                <div><span>Doctor</span><strong>{doctor || '—'}</strong></div>
                <div><span>Date & time</span><strong>{date} · {slot || '—'}</strong></div>
                <div><span>Visit mode</span><strong>{visitMode}</strong></div>
                <div><span>Reason</span><strong>{reasonBrief || '—'}</strong></div>
                <div><span>Consultation fee</span><strong>{fee ? formatCurrencyAmount(fee.amount, fee.currency) : feeLoading ? 'Checking…' : 'Not configured'}{fee?.eligibility?.eligible ? ' (follow-up eligible)' : ''}</strong></div>
              </div>
              {feeError && <p className="error">Fee not configured: {feeError}</p>}
            </section>
            <div className="review-callout">
              <ShieldCheck size={14} />
              <p><strong>Confirm booking.</strong> Creating appointment will record this visit in the hospital schedule.</p>
            </div>
            {submitting && <p className="appointment-helper">Creating appointment…</p>}
            {success && <div className="review-callout"><ShieldCheck size={17} /><p><strong>Appointment created successfully.</strong> Appointment ID: {success}</p></div>}
            {submitError && <p className="error">{submitError}</p>}
            <div className="appointment-form-footer">
              <button type="button" className="appointment-secondary-button" onClick={() => setStep('details')}>Back</button>
              {!submitting && !success && (
                <button type="button" className="appointment-primary-button" onClick={createNewAppointment}>Confirm booking</button>
              )}
            </div>
            <div className="appointment-security-note">
              <ShieldCheck size={14} /> Live booking is connected. Changes are validated against live doctor availability and audit logged.
            </div>
          </div>
        </div>
      </div>
    );
  }

  // --- Appointment creation ---
  async function createNewAppointment() {
    if (!selectedPatient || !doctorId || !slot || !appointmentTypeId) {
      setSubmitError('Please fill all required fields.');
      return;
    }
    setSubmitting(true);
    setSubmitError(null);
    try {
      const payload = buildAppointmentPayload({
        patient: {
          backendId: selectedPatient.backendId,
          name: selectedPatient.name,
          uhid: selectedPatient.uhid,
        },
        doctorId,
        departmentId: selectedDeptId,
        appointmentTypeId,
        slot: { startAt: slotStartAt, endAt: slotEndAt },
        reason: reasonBrief,
        notes,
        visitMode,
      });
      const response = await createAppointment(payload);
      setSubmitting(false);
      setSuccess(true);
      setSubmitError(null);
      onToast?.(`${selectedPatient.name} booked · ${response.id}`);
      resetForm();
      navigate(-1);
    } catch (err) {
      setSubmitting(false);
      setSubmitError(err.message || 'Failed to create appointment.');
      setSuccess(false);
    }
  }

  return step === 'details' ? null : step === 'review' ? null : null;
}
