import '../styles/AppointmentManagement.css';

import dayjs from 'dayjs';
import { useNavigate } from 'react-router-dom';
import { useMemo, useState, useEffect } from 'react';
import { Search, ArrowRight, ShieldCheck, Stethoscope, Monitor, Repeat2 } from 'lucide-react';
import { AdapterDayjs } from '@mui/x-date-pickers/AdapterDayjs';
import { DesktopDatePicker } from '@mui/x-date-pickers/DesktopDatePicker';
import { DesktopTimePicker } from '@mui/x-date-pickers/DesktopTimePicker';
import { LocalizationProvider } from '@mui/x-date-pickers/LocalizationProvider';
import PopupFilterMenu from '../../../../../components/common/PopupFilterMenu';

import { initialsOf } from '../../patients/services/patientMappers';
import { fetchGenderMasters } from '../../patients/services/patientApi';
import {
  ageFromDob,
  toUiAppointment,
  buildDoctorOptions,
  mapAppointmentStatus,
  formatBookingDateTime,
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

function currentBookingDefaults() {
  const now = new Date();
  now.setSeconds(0, 0);
  return { date: tiValue(now), slot: now.toISOString() };
}

function localDateTimeToIso(dateValue, hour, minute) {
  const [year, month, day] = dateValue.split('-').map(Number);
  return new Date(year, month - 1, day, hour, minute, 0, 0).toISOString();
}

export function AppointmentBookingPage({ onBack, onToast }) {
  const navigate = useNavigate();
  const [bookingDefaults] = useState(currentBookingDefaults);

  // --- Live data state ---
  const [appointments, setAppointments] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [departments, setDepartments] = useState([]);
  const [appointmentTypes, setAppointmentTypes] = useState([]);
  const [doctors, setDoctors] = useState([]);
  const [doctorsLoading, setDoctorsLoading] = useState(false);
  const [doctorLoadError, setDoctorLoadError] = useState(null);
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
  const [patientSearchFocused, setPatientSearchFocused] = useState(false);
  const [departmentId, setDepartmentId] = useState('');
  const [doctor, setDoctor] = useState('');
  const [date, setDate] = useState(bookingDefaults.date);
  const [slot, setSlot] = useState(bookingDefaults.slot);
  const [availableSlots, setAvailableSlots] = useState([]);
  const [slotsLoading, setSlotsLoading] = useState(false);
  const [slotsError, setSlotsError] = useState(null);
  const [visitMode, setVisitMode] = useState('Hospital Visit');
  const [reason, setReason] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [fee, setFee] = useState(null);
  const [feeLoading, setFeeLoading] = useState(false);
  const [feeError, setFeeError] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState(null);
  const [success, setSuccess] = useState(null);
  const [step, setStep] = useState('details');
  const [patientQuery, setPatientQuery] = useState('');
  const [consultationType, setConsultationType] = useState('NEW');

  // Derived computed values
  const selectedDeptId = departmentId;
  const newAppointmentTypeId = resolveAppointmentTypeId(appointmentTypes, 'New');
  const appointmentTypeId = resolveAppointmentTypeId(
    appointmentTypes,
    consultationType === 'FOLLOW_UP' ? 'Follow-up' : 'New'
  ) || newAppointmentTypeId;
  const slotStartAt = slot ? slot : '';
  const doctorId = doctor;
  const doctorOptions = useMemo(() => buildDoctorOptions(doctors), [doctors]);
  const selectedDoctor = doctorOptions.find((item) => item.id === doctorId);
  const doctorLabel = selectedDoctor?.label ?? '—';
  const matchingPatients = useMemo(() => {
    const q = (patientQuery || '').trim().toLowerCase();
    if (selectedPatient) return [];
    if (!q) return patientResults;
    return patientResults.filter((patient) =>
      `${patient.name} ${patient.id} ${patient.uhid} ${patient.mobile}`.toLowerCase().includes(q)
    );
  }, [patientQuery, selectedPatient, patientResults]);
  const today2 = new Date();
  const minimumDate = `${today2.getFullYear()}-${String(today2.getMonth() + 1).padStart(2, '0')}-${String(today2.getDate()).padStart(2, '0')}`;
  const showPatientResults = (patientSearchFocused || patientQuery.trim().length > 0) && !selectedPatient;

  function resetForm() {
    const defaults = currentBookingDefaults();
    setStep('details');
    setConsultationType('NEW');
    setPatientSearchFocused(false);
    setPatientQuery('');
    setSelectedPatient(null);
    setDepartmentId('');
    setDoctor('');
    setDoctors([]);
    setDoctorLoadError(null);
    setDate(defaults.date);
    setSlot(defaults.slot);
    setAvailableSlots([]);
    setSlotsError(null);
    setVisitMode('Hospital Visit');
    setReason('');
    setNotes('');
    setFieldErrors({});
    setSubmitting(false);
    setSubmitError(null);
    setSuccess(null);
    setFee(null);
    setFeeLoading(false);
    setFeeError(null);
  }

  function returnToAppointments() {
    resetForm();
    onToast?.('Returned to appointments.');
    navigate(-1);
  }

  function clearFieldErrors(...fields) {
    setFieldErrors((current) => {
      const next = { ...current };
      fields.forEach((field) => delete next[field]);
      return next;
    });
  }

  function selectedBookingSlot() {
    if (!slot) return null;
    const selectedStart = new Date(slot).getTime();
    return availableSlots.find((item) => new Date(item.startAt).getTime() === selectedStart) ?? null;
  }

  function validateBookingForm() {
    const errors = {};
    if (!selectedPatient?.backendId) errors.patient = 'Select a patient.';
    if (!selectedDeptId) errors.department = 'Select a department.';
    if (!doctorId) errors.doctor = 'Select a doctor.';
    if (!date) errors.date = 'Select an appointment date.';
    if (!slot) {
      errors.slot = 'Select an available time.';
    } else if (doctorId && selectedDeptId && date) {
      if (slotsLoading) {
        errors.slot = 'Wait while available times are checked.';
      } else if (slotsError) {
        errors.slot = slotsError;
      } else if (!selectedBookingSlot()) {
        errors.slot = availableSlots.length
          ? 'That time is unavailable. Choose a time during the doctor’s available slots.'
          : 'No available time slots for this doctor on the selected date.';
      }
    }
    if (!visitMode) errors.consultationMode = 'Select a consultation mode.';
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  }

  async function handleReview(event) {
    event.preventDefault();
    if (!validateBookingForm()) {
      setSubmitError('Complete the required fields and choose an available time.');
      return;
    }
    if (!appointmentTypeId) {
      setSubmitError('No active appointment type is configured.');
      return;
    }
    setSubmitError(null);
    try {
      setFeeLoading(true);
      setFeeError(null);
      const feeResult = await fetchConsultationFee({
        doctorId,
        appointmentTypeId,
        patientId: selectedPatient.backendId,
        scheduledAt: selectedBookingSlot().startAt,
      });
      setFee({
        amount: feeResult.fee,
        currency: feeResult.currencyCode,
        consultationType: feeResult.consultationType,
        eligibleUntil: feeResult.eligibleUntil ?? feeResult.eligibility?.eligibilityExpiresOn,
        followUpEligible: Boolean(feeResult.eligibility?.eligible),
        readOnly: feeResult.readOnly !== false,
      });
      setStep('review');
    } catch (error) {
      setSubmitError(error.message || 'Automatic appointment slot could not be found.');
      setFeeError(error.message || 'Consultation fee could not be loaded.');
    } finally {
      setFeeLoading(false);
    }
  }

  function selectDepartment(value) {
    setDepartmentId(value);
    setDoctor('');
    setDoctors([]);
    setDoctorLoadError(null);
    setAvailableSlots([]);
    setSlotsError(null);
    clearFieldErrors('department', 'doctor', 'slot');
  }

  useEffect(() => {
    if (!selectedDeptId) {
      setDoctors([]);
      setDoctorLoadError(null);
      setDoctorsLoading(false);
      return () => {};
    }

    let cancelled = false;
    setDoctors([]);
    setDoctorLoadError(null);
    setDoctorsLoading(true);
    fetchBookingDoctors(selectedDeptId)
      .then((rows) => {
        if (!cancelled) setDoctors(rows);
      })
      .catch((failure) => {
        if (!cancelled) {
          setDoctors([]);
          setDoctorLoadError(failure.message || 'Doctors could not be loaded for this department.');
        }
      })
      .finally(() => {
        if (!cancelled) setDoctorsLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [selectedDeptId]);

  function formatSlotLabel(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    return d.toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', hour12: true });
  }


  useEffect(() => {
    if (!doctorId || !selectedPatient?.backendId || !date || !appointmentTypeId) {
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
      appointmentTypeId,
      patientId: selectedPatient.backendId,
      scheduledAt: slotStartAt || undefined,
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
  }, [doctorId, appointmentTypeId, selectedPatient?.backendId, date, slotStartAt]);

  useEffect(() => {
    if (!doctorId || !selectedDeptId || !date) {
      setAvailableSlots([]);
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
      })
      .catch((failure) => {
        if (!cancelled) {
          setAvailableSlots([]);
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
        const deptsRes = await fetchDepartments();
        setDepartments(deptsRes);
        const [typesRes, genderRes] = await Promise.all([
          fetchAppointmentTypes(),
          fetchGenderMasters(),
        ]);
        setAppointmentTypes(typesRes?.content ?? []);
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
    if ((!q && !patientSearchFocused) || selectedPatient) {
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
  }, [patientQuery, patientSearchFocused, selectedPatient, genderMap]);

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
                  Select patient <span>*</span>
                </label>
                <div className="appointment-search-control">
                  <Search size={16} />
                  <input
                    id="patient-search"
                    value={patientQuery}
                    onFocus={() => setPatientSearchFocused(true)}
                    onChange={(event) => {
                      setPatientSearchFocused(true);
                      setPatientQuery(event.target.value);
                      setSelectedPatient(null);
                      clearFieldErrors('patient');
                    }}
                    placeholder="Search registered patients…"
                    autoComplete="off"
                    required={!selectedPatient}
                    aria-expanded={showPatientResults}
                    aria-controls="patient-search-results"
                  />
                  <select
                    id="appointment-department"
                    className="appointment-department-native-select"
                    value={departmentId}
                    onChange={(event) => selectDepartment(event.target.value)}
                    aria-label="Department *"
                    aria-invalid={Boolean(fieldErrors.department)}
                    required
                  >
                    <option value="">Select department</option>
                    {departments.map((d) => (
                      <option key={d.id} value={d.id}>
                        {d.name} — {d.activeDoctorCount ?? 0} Active | {d.inactiveDoctorCount ?? 0} Inactive
                      </option>
                    ))}
                  </select>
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
                            clearFieldErrors('patient');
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
                    {!selectedPatient && patientQuery.trim() && matchingPatients.length === 0 && !patientSearching && (
                      <button
                        type="button"
                        className="appointment-secondary-button"
                        onClick={() => navigate('/receptionist/patients')}
                      >
                        Register a new patient
                      </button>
                    )}
                  </div>
                )}
              </div>
              {fieldErrors.patient && <span className="field-hint error" role="alert">{fieldErrors.patient}</span>}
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
                        clearFieldErrors('patient');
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
              <div className="appointment-consultation-type-field">
                <label htmlFor="appointment-consultation-type">
                  Consultation type <span>*</span>
                </label>
                <div className="appointment-consultation-type-control">
                  <PopupFilterMenu
                    ariaLabel="Choose consultation type"
                    hideLabelPrefix
                    label=""
                    value={consultationType}
                    onChange={(value) => setConsultationType(value)}
                    className="appointment-consultation-type-menu-button"
                    menuClassName="appointment-consultation-type-menu"
                    menuItemClassName="appointment-consultation-type-menu-item"
                    startIcon={<Repeat2 size={16} />}
                    options={[
                      { value: 'NEW', label: 'New consultation' },
                      { value: 'FOLLOW_UP', label: 'Follow-up consultation' },
                    ]}
                  />
                  <select
                    id="appointment-consultation-type"
                    className="appointment-consultation-type-native-select"
                    value={consultationType}
                    onChange={(event) => setConsultationType(event.target.value)}
                    aria-label="Consultation type *"
                    required
                  >
                    <option value="NEW">New consultation</option>
                    <option value="FOLLOW_UP">Follow-up consultation</option>
                  </select>
                </div>
                {fee?.followUpEligible && fee.eligibleUntil && (
                  <small className="appointment-consultation-type-eligibility">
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
                  <div className="appointment-department-control" aria-invalid={Boolean(fieldErrors.department)}>
                    <PopupFilterMenu
                      ariaLabel="Choose department"
                      hideLabelPrefix
                      label=""
                      value={departmentId}
                      onChange={selectDepartment}
                      className="appointment-department-menu-button"
                      menuClassName="appointment-department-menu"
                      menuItemClassName="appointment-department-menu-item"
                      startIcon={<Stethoscope size={16} />}
                      options={[
                        {
                          value: '',
                          label: 'Select department',
                        },
                        ...departments.map((d) => ({
                          value: d.id,
                          label: (
                            <span className="department-option-row">
                              <strong>{d.name}</strong>
                              <span className="department-doctor-counts">
                                <span className="active-doctor-count">● {d.activeDoctorCount ?? 0} Active</span>
                                <span className="inactive-doctor-count">● {d.inactiveDoctorCount ?? 0} Inactive</span>
                              </span>
                            </span>
                          ),
                        })),
                      ]}
                    />
                  </div>
                  {fieldErrors.department && <span className="field-hint error" role="alert">{fieldErrors.department}</span>}
                </div>
                <div className="appointment-field">
                  <label htmlFor="appointment-doctor">
                    Doctor <span>*</span>
                  </label>
                  <div className="appointment-doctor-control">
                    <PopupFilterMenu
                      ariaLabel="Choose doctor"
                      hideLabelPrefix
                      label=""
                      value={doctor}
                      disabled={!departmentId || doctorsLoading || Boolean(doctorLoadError)}
                      onChange={(value) => {
                        setDoctor(value);
                        setSlotsError(null);
                        clearFieldErrors('doctor', 'slot');
                      }}
                      className="appointment-doctor-menu-button"
                      menuClassName="appointment-doctor-menu"
                      menuItemClassName="appointment-doctor-menu-item"
                      startIcon={<Stethoscope size={16} />}
                      options={[
                        {
                          value: '',
                          label: !departmentId
                            ? 'Choose a department first'
                            : doctorsLoading
                              ? 'Loading doctors…'
                              : doctorLoadError
                                ? 'Doctors unavailable'
                                : doctors.length
                                  ? 'Select doctor'
                                  : 'No active doctors assigned',
                        },
                        ...doctorOptions.map((option) => ({
                          value: option.id,
                          label: (
                            <span className="doctor-option-row">
                              <strong>{option.label}</strong>
                              <span className="doctor-active-status">● Active</span>
                            </span>
                          ),
                        })),
                      ]}
                    />
                    <select
                      id="appointment-doctor"
                      className="appointment-doctor-native-select"
                      value={doctor}
                      onChange={(event) => {
                        setDoctor(event.target.value);
                        setSlotsError(null);
                        clearFieldErrors('doctor', 'slot');
                      }}
                      aria-label="Doctor *"
                      aria-invalid={Boolean(fieldErrors.doctor)}
                      required
                      disabled={!departmentId || doctorsLoading || Boolean(doctorLoadError)}
                    >
                      <option value="">
                        {!departmentId
                          ? 'Choose a department first'
                          : doctorsLoading
                            ? 'Loading doctors…'
                            : doctorLoadError
                              ? 'Doctors unavailable'
                              : doctors.length
                                ? 'Select doctor'
                                : 'No active doctors assigned'}
                      </option>
                      {doctorOptions.map((option) => (
                        <option key={option.id} value={option.id}>{option.label}</option>
                      ))}
                    </select>
                  </div>
                  {fieldErrors.doctor && <span className="field-hint error" role="alert">{fieldErrors.doctor}</span>}
                  {doctorLoadError && <span className="field-hint error" role="alert">{doctorLoadError}</span>}
                </div>
                <div className="appointment-field">
                  <label htmlFor="appointment-date">
                    Appointment date <span>*</span>
                  </label>
                  <LocalizationProvider dateAdapter={AdapterDayjs}>
                    <DesktopDatePicker
                      value={date ? dayjs(date) : null}
                      format="DD/MM/YYYY"
                      minDate={dayjs(minimumDate)}
                      onChange={(value) => {
                        const nextDate = value && value.isValid() ? value.format('YYYY-MM-DD') : '';
                        setDate(nextDate);
                        if (!nextDate) {
                          setSlot('');
                        } else if (slot) {
                          const currentTime = new Date(slot);
                          setSlot(localDateTimeToIso(nextDate, currentTime.getHours(), currentTime.getMinutes()));
                        } else {
                          const now = new Date();
                          setSlot(localDateTimeToIso(nextDate, now.getHours(), now.getMinutes()));
                        }
                        setAvailableSlots([]);
                        setSlotsError(null);
                        clearFieldErrors('date', 'slot');
                      }}
                      slotProps={{
                        textField: {
                          id: 'appointment-date',
                          size: 'small',
                          fullWidth: true,
                          placeholder: 'Select appointment date',
                          required: true,
                          error: Boolean(fieldErrors.date),
                          helperText: fieldErrors.date,
                        },
                      }}
                    />
                  </LocalizationProvider>
                </div>
                <div className="appointment-field">
                  <label htmlFor="appointment-slot">
                    Available time slot <span>*</span>
                  </label>
                  <LocalizationProvider dateAdapter={AdapterDayjs}>
                    <DesktopTimePicker
                      value={slot ? dayjs(slot) : null}
                      format="hh:mm A"
                      ampm
                      views={['hours', 'minutes']}
                      disabled={!doctor || !date || slotsLoading}
                      onChange={(value) => {
                        if (!value || !value.isValid()) {
                          setSlot('');
                          clearFieldErrors('slot');
                          return;
                        }
                        if (date) {
                          setSlot(localDateTimeToIso(date, value.hour(), value.minute()));
                        }
                        clearFieldErrors('slot');
                      }}
                      slotProps={{
                        textField: {
                          id: 'appointment-slot',
                          size: 'small',
                          fullWidth: true,
                          placeholder: 'Select available time',
                          required: true,
                          error: Boolean(fieldErrors.slot || slotsError),
                          helperText: fieldErrors.slot || (slotsError && !fieldErrors.slot ? slotsError : ''),
                        },
                      }}
                    />
                  </LocalizationProvider>
                  {!fieldErrors.slot && !slotsError && doctorId && (
                    <span className="field-hint">Time is checked against this doctor’s available slots.</span>
                  )}
                </div>
                <div className="appointment-field">
                  <label htmlFor="visit-mode">
                    Consultation mode <span>*</span>
                  </label>
                  <div className="appointment-consultation-mode-control" aria-invalid={Boolean(fieldErrors.consultationMode)}>
                    <PopupFilterMenu
                      ariaLabel="Choose consultation mode"
                      hideLabelPrefix
                      label=""
                      value={visitMode}
                      onChange={(value) => {
                        setVisitMode(value);
                        clearFieldErrors('consultationMode');
                      }}
                      className="appointment-consultation-mode-menu-button"
                      menuClassName="appointment-consultation-mode-menu"
                      menuItemClassName="appointment-consultation-mode-menu-item"
                      startIcon={<Monitor size={16} />}
                      options={[
                        { value: '', label: 'Select consultation mode' },
                        { value: 'Hospital Visit', label: 'Hospital Visit' },
                        { value: 'Online Consultation', label: 'Online Consultation' },
                      ]}
                    />
                    <select
                      id="visit-mode"
                      className="appointment-consultation-mode-native-select"
                      value={visitMode}
                      onChange={(event) => {
                        setVisitMode(event.target.value);
                        clearFieldErrors('consultationMode');
                      }}
                      aria-label="Consultation mode *"
                      aria-invalid={Boolean(fieldErrors.consultationMode)}
                      required
                    >
                      <option value="">Select consultation mode</option>
                      <option value="Hospital Visit">Hospital Visit</option>
                      <option value="Online Consultation">Online Consultation</option>
                    </select>
                  </div>
                  {fieldErrors.consultationMode && <span className="field-hint error" role="alert">{fieldErrors.consultationMode}</span>}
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
                  <p>Capture the visit reason and consultation details.</p>
                </div>
              </div>
              <div className="appointment-grid">
                <div className="appointment-field">
                  <label htmlFor="appointment-reason">
                    Appointment reason <span className="optional-label">Optional</span>
                  </label>
                  <input
                    id="appointment-reason"
                    value={reason}
                    onChange={(event) => setReason(event.target.value)}
                    maxLength={500}
                    placeholder="Reason for the visit"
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
              </div>
            </section>
            {submitError && <p className="error" role="alert">{submitError}</p>}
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
                onClick={handleReview}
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
                <div>
                  <span>Department</span>
                  <strong>{departments.find((item) => item.id === departmentId)?.name || '—'}</strong>
                </div>
                <div><span>Doctor</span><strong>{doctorLabel}</strong></div>
                <div><span>Date & time</span><strong>{date ? dayjs(date).format('DD/MM/YYYY') : '—'} · {formatSlotLabel(slot)}</strong></div>
                <div><span>Consultation mode</span><strong>{visitMode}</strong></div>
                <div><span>Reason</span><strong>{reason || '—'}</strong></div>
                <div><span>Consultation type</span><strong>{consultationType === 'FOLLOW_UP' ? 'Follow-up' : 'New'}</strong></div>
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
            {success && (
              <div className="review-callout" role="status">
                <ShieldCheck size={17} />
                <p>
                  <strong>Appointment created successfully.</strong> Appointment ID: {success.id}
                  <br />
                  Booking date & time: {formatBookingDateTime(success.bookedAt)}
                </p>
              </div>
            )}
            {submitError && <p className="error">{submitError}</p>}
            <div className="appointment-form-footer">
              {!success && <button type="button" className="appointment-secondary-button" onClick={() => setStep('details')}>Back</button>}
              {success && (
                <button type="button" className="appointment-secondary-button" onClick={returnToAppointments}>Back to appointments</button>
              )}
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
    if (!validateBookingForm()) {
      setStep('details');
      setSubmitError('Complete the required fields and choose an available time.');
      return;
    }
    const bookingSlot = selectedBookingSlot();
    if (!bookingSlot || !branchId || !appointmentTypeId || !fee) {
      setStep('details');
      setSubmitError('The selected time is no longer available. Choose an available time and try again.');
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
        slot: bookingSlot,
        consultationMode: visitMode,
        reason,
      });
      const response = await createAppointment(payload);
      setSubmitting(false);
      setSuccess(response);
      setSubmitError(null);
      onToast?.(`${selectedPatient.name} booked · ${response.id}`);
    } catch (err) {
      setSubmitting(false);
      const message = err.message || 'Failed to create appointment.';
      setSubmitError(message);
      if (/slot|availability|conflict/i.test(message)) {
        setFieldErrors((current) => ({ ...current, slot: message }));
        setStep('details');
      }
      setSuccess(null);
    }
  }

  return step === 'details' ? null : step === 'review' ? null : null;
}
