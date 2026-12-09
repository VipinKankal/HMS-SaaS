import '../styles/AppointmentManagement.css';

import { useNavigate } from 'react-router-dom';
import { useMemo, useState, useEffect } from 'react';
import { Search, ArrowRight, ShieldCheck, CalendarDays } from 'lucide-react';

import { initialsOf } from '../../patients/services/patientMappers';
import { fetchGenderMasters } from '../../patients/services/patientApi';
import {
  ageFromDob,
  toUiAppointment,
  mapAppointmentStatus,
  buildAppointmentPayload,
  resolveAppointmentTypeId,
  todayInputValue as tiValue,
} from '../../appointments/services/appointmentMappers';
import {
  fetchDepartments,
  createAppointment,
  fetchBookingDoctors,
  fetchAvailableSlots,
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
  const [branchId, setBranchId] = useState('');
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState('All appointments');
  // --- Booking form state ---
  const [patientResults, setPatientResults] = useState([]);
  const [patientSearching, setPatientSearching] = useState(false);
  const [patientError, setPatientError] = useState(null);
  const [selectedPatient, setSelectedPatient] = useState(null);
  const [department, setDepartment] = useState('');
  const [doctor, setDoctor] = useState('');
  const [date, setDate] = useState('');
  const [slot, setSlot] = useState('');
  const [availableSlots, setAvailableSlots] = useState([]);
  const [slotsLoading, setSlotsLoading] = useState(false);
  const [slotsError, setSlotsError] = useState(null);
  const [visitMode, setVisitMode] = useState('Hospital Visit');
  const [reasonBrief, setReasonBrief] = useState('');
  const [notes, setNotes] = useState('');
  const [fee, setFee] = useState(null);
  const [feeLoading, setFeeLoading] = useState(false);
  const [feeError, setFeeError] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState(null);
  const [success, setSuccess] = useState(false);
  const [step, setStep] = useState('details');
  const [patientQuery, setPatientQuery] = useState('');

  // Derived computed values
  const selectedDeptId = department
    ? (departments.find((d) => d.name === department)?.id ?? '')
    : '';
  const newAppointmentTypeId = resolveAppointmentTypeId(appointmentTypes, 'New');
  const appointmentTypeId = resolveAppointmentTypeId(
    appointmentTypes,
    fee?.consultationType === 'FOLLOW_UP' ? 'Follow-up' : 'New'
  ) || newAppointmentTypeId;
  const slotStartAt = slot ? slot : '';
  const slotEndAt = availableSlots.find((item) => item.startAt === slot)?.endAt ?? '';
  const doctorId = doctor;
  const selectedDoctor = doctors.find((item) => item.id === doctorId);
  const doctorLabel = selectedDoctor
    ? [selectedDoctor.name, selectedDoctor.specialization, selectedDoctor.qualification]
        .filter(Boolean)
        .join(' · ')
    : '—';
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
    setDepartment('');
    setDoctor('');
    setDate('');
    setSlot('');
    setAvailableSlots([]);
    setSlotsError(null);
    setVisitMode('Hospital Visit');
    setReasonBrief('');
    setNotes('');
    setSubmitting(false);
    setSubmitError(null);
    setSuccess(false);
    setFee(null);
    setFeeLoading(false);
    setFeeError(null);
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
    setAvailableSlots([]);
    setAvailableSlots([]);
  }

  function formatSlotLabel(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    return d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', hour12: true });
  }

  useEffect(() => {
    if (!doctorId || !selectedPatient?.backendId || !date || !newAppointmentTypeId) {
      setFee(null);
      setFeeError(null);
      setFeeLoading(false);
      return () => {};
    }
    let cancelled = false;
    setFee(null);
    setFeeLoading(true);
    setFeeError(null);
    fetchConsultationFee({
      doctorId,
      appointmentTypeId: newAppointmentTypeId,
      patientId: selectedPatient.backendId,
      scheduledAt: slotStartAt || new Date(`${date}T12:00:00+05:30`).toISOString(),
    })
      .then((res) => {
        if (cancelled) return;
        setFee({
          amount: res.fee,
          currency: res.currencyCode,
          consultationType: res.consultationType,
          eligibleUntil: res.eligibleUntil ?? res.eligibility?.eligibilityExpiresOn,
          followUpEligible: Boolean(res.eligibility?.eligible),
          readOnly: res.readOnly !== false,
        });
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
  }, [doctorId, newAppointmentTypeId, selectedPatient?.backendId, date, slotStartAt]);

  useEffect(() => {
    if (!doctorId || !selectedDeptId || !date) {
      setAvailableSlots([]);
      setSlot('');
      setSlotsError(null);
      setSlotsLoading(false);
      return () => {};
    }
    let cancelled = false;
    setSlotsLoading(true);
    setSlotsError(null);
    fetchAvailableSlots({ doctorId, departmentId: selectedDeptId, date })
      .then((payload) => {
        if (cancelled) return;
        const rows = payload?.content ?? payload;
        setAvailableSlots(Array.isArray(rows) ? rows : []);
        setSlot('');
      })
      .catch((failure) => {
        if (!cancelled) {
          setAvailableSlots([]);
          setSlot('');
          setSlotsError(failure.message || 'Available slots could not be loaded.');
        }
      })
      .finally(() => {
        if (!cancelled) setSlotsLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [doctorId, selectedDeptId, date]);

  useEffect(() => {
    let cancelled = false;
    async function load() {
      try {
        const { branchId: contextBranchId, branchName: bname } = await getReceptionistContext();
        if (!contextBranchId) throw new Error('Branch session missing.');
        setBranchId(contextBranchId);
        setBranchName(bname);
        const [deptsRes, typesRes, doctorsRes, schedRes, genderRes] = await Promise.all([
          fetchDepartments(contextBranchId),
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
              <div className="appointment-type-field" aria-live="polite">
                <span>Consultation type</span>
                <strong>
                  {fee?.consultationType === 'FOLLOW_UP'
                    ? 'Follow-up consultation'
                    : fee?.consultationType === 'NEW'
                      ? 'New consultation'
                      : feeLoading
                        ? 'Checking eligibility…'
                        : 'Select patient, doctor and date'}
                </strong>
                {fee?.followUpEligible && fee.eligibleUntil && (
                  <small>
                    Follow-up eligible through{' '}
                    {new Date(`${fee.eligibleUntil}T00:00:00+05:30`).toLocaleDateString('en-IN')}
                  </small>
                )}
              </div>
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
                    disabled={!department}
                  >
                    <option value="">
                      {department ? 'Select doctor' : 'Choose a department first'}
                    </option>
                    {doctors.map((d) => {
                      const filtered = schedulesByDoctor.get(d.id) ?? [];
                      const hasSchedules = filtered.some(
                        (s) => s.status === 'ACTIVE' && s.departmentId === selectedDeptId
                      );
                      return hasSchedules ? (
                        <option key={d.id} value={d.id}>
                          {[d.name, d.specialization, d.qualification].filter(Boolean).join(' · ') || 'Doctor'}
                        </option>
                      ) : null;
                    })}
                  </select>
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
                    <option value="">{slotsLoading ? 'Loading slots…' : 'Select a time slot'}</option>
                    {availableSlots.map((available) => (
                      <option key={available.startAt} value={available.startAt}>
                        {formatSlotLabel(available.startAt)}
                      </option>
                    ))}
                  </select>
                  {slotsError && <span className="field-hint error">{slotsError}</span>}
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
                disabled={!selectedPatient || !doctorId || !date || !slot || feeLoading || !fee || Boolean(feeError)}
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
                <div><span>Doctor</span><strong>{doctorLabel}</strong></div>
                <div><span>Date & time</span><strong>{date} · {slot || '—'}</strong></div>
                <div><span>Visit mode</span><strong>{visitMode}</strong></div>
                <div><span>Reason</span><strong>{reasonBrief || '—'}</strong></div>
                <div><span>Consultation type</span><strong>{fee?.consultationType === 'FOLLOW_UP' ? 'Follow-up' : 'New'}</strong></div>
                <div><span>Consultation fee</span><strong>{fee ? formatCurrencyAmount(fee.amount, fee.currency) : feeLoading ? 'Checking…' : 'Not configured'}</strong></div>
                {fee?.followUpEligible && fee.eligibleUntil && (
                  <div><span>Follow-up eligible through</span><strong>{fee.eligibleUntil}</strong></div>
                )}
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
                <button type="button" className="appointment-primary-button" disabled={!fee || feeLoading || Boolean(feeError)} onClick={createNewAppointment}>Confirm booking</button>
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
    if (!selectedPatient || !branchId || !doctorId || !slot || !appointmentTypeId || !fee) {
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
