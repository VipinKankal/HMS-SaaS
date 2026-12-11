import '../styles/AppointmentManagement.css';

import dayjs from 'dayjs';
import { useNavigate } from 'react-router-dom';
<<<<<<< Updated upstream
import { AdapterDayjs } from '@mui/x-date-pickers/AdapterDayjs';
import { useRef, useMemo, useState, useEffect, useCallback } from 'react';
import { DesktopDatePicker } from '@mui/x-date-pickers/DesktopDatePicker';
import { DesktopTimePicker } from '@mui/x-date-pickers/DesktopTimePicker';
import { LocalizationProvider } from '@mui/x-date-pickers/LocalizationProvider';
import { Button, Dialog, DialogTitle, DialogActions, DialogContent } from '@mui/material';
import {
  X,
  Info,
  Video,
  Check,
  Search,
  Clock3,
  Pencil,
  UserRound,
  ArrowRight,
  CreditCard,
  ShieldCheck,
  Stethoscope,
  CalendarDays,
} from 'lucide-react';
=======
import { useMemo, useState, useEffect } from 'react';
import { Search, Clock3, ArrowRight, ShieldCheck, CalendarDays } from 'lucide-react';
>>>>>>> Stashed changes

import { initialsOf } from '../../patients/services/patientMappers';
import { fetchGenderMasters } from '../../patients/services/patientApi';
import { fetchPaymentMethods } from '../../billing/services/billingApi';
import PopupFilterMenu from '../../../../../components/common/PopupFilterMenu';
import {
  ageFromDob,
  toUiAppointment,
  buildDoctorOptions,
  mapAppointmentStatus,
  formatBookingDateTime,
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
  fetchAppointmentBookingContext,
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
  const [doctorsLoading, setDoctorsLoading] = useState(false);
  const [doctorLoadError, setDoctorLoadError] = useState(null);
  const [genderMap, setGenderMap] = useState(new Map());
<<<<<<< Updated upstream
  const [branchId, setBranchId] = useState('');
  const [bookingContext, setBookingContext] = useState(null);
=======
  const [branchName, setBranchName] = useState('Current branch');
>>>>>>> Stashed changes
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState('All appointments');
  // --- Booking form state ---
  const [patientResults, setPatientResults] = useState([]);
  const [patientSearching, setPatientSearching] = useState(false);
  const [patientError, setPatientError] = useState(null);
  const [selectedPatient, setSelectedPatient] = useState(null);
<<<<<<< Updated upstream
  const [patientSearchFocused, setPatientSearchFocused] = useState(false);
  const [departmentId, setDepartmentId] = useState('');
  const [doctor, setDoctor] = useState('');
  const [date, setDate] = useState('');
  const [time, setTime] = useState('');
  const [visitMode, setVisitMode] = useState('Hospital Visit');
  const [reason, setReason] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
=======
  const [appointmentType, setAppointmentType] = useState('New');
  const [department, setDepartment] = useState('');
  const [doctor, setDoctor] = useState('');
  const [date, setDate] = useState('');
  const [slot, setSlot] = useState('');
  const [visitMode, setVisitMode] = useState('Hospital Visit');
  const [reasonBrief, setReasonBrief] = useState('');
  const [notes, setNotes] = useState('');
  const [recommendation, setRecommendation] = useState('');
>>>>>>> Stashed changes
  const [fee, setFee] = useState(null);
  const [feeLoading, setFeeLoading] = useState(false);
  const [feeError, setFeeError] = useState(null);
  const [recommendedDate, setRecommendedDate] = useState('');
  const [eligibility, setEligibility] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState(null);
  const [success, setSuccess] = useState(null);
  const [step, setStep] = useState('details');
  const [patientQuery, setPatientQuery] = useState('');
  const [consultationType, setConsultationType] = useState('');
  const [paymentChoice, setPaymentChoice] = useState('PAY_LATER');
  const [paymentDialogOpen, setPaymentDialogOpen] = useState(false);
  const [paymentMethods, setPaymentMethods] = useState([]);
  const [paymentMethodsLoading, setPaymentMethodsLoading] = useState(true);
  const [paymentMethodsError, setPaymentMethodsError] = useState('');
  const [paymentMethodId, setPaymentMethodId] = useState('');
  const [amountReceived, setAmountReceived] = useState('');
  const lastFollowUpToastKey = useRef('');
  const followUpToastTimer = useRef(null);
  const [followUpToast, setFollowUpToast] = useState('');

  // Derived computed values
<<<<<<< Updated upstream
  const selectedDeptId = departmentId;
  const appointmentTypeId = consultationType;
  const selectedAppointmentType = appointmentTypes.find((type) => type.id === appointmentTypeId);
  const selectedPaymentMethod = paymentMethods.find((method) => method.id === paymentMethodId);
  const defaultAppointmentTypeId =
    resolveAppointmentTypeId(appointmentTypes, 'New') || appointmentTypes[0]?.id || '';
  const doctorId = doctor;
  const doctorOptions = useMemo(() => buildDoctorOptions(doctors), [doctors]);
  const selectedDoctor = doctorOptions.find((item) => item.id === doctorId);
  const doctorLabel = selectedDoctor?.label ?? '—';
=======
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
>>>>>>> Stashed changes
  const matchingPatients = useMemo(() => {
    const q = (patientQuery || '').trim().toLowerCase();
    if (selectedPatient) return [];
    if (!q) return patientResults;
    return patientResults.filter((patient) =>
      `${patient.name} ${patient.id} ${patient.uhid} ${patient.mobile}`.toLowerCase().includes(q)
    );
  }, [patientQuery, selectedPatient, patientResults]);
  const minimumDate = bookingContext?.currentDate || tiValue();
  const isFollowUpType = /follow.?up/i.test(
    `${selectedAppointmentType?.name || ''} ${selectedAppointmentType?.code || ''}`
  );
  const visibleFeeError = isFollowUpType ? null : feeError;
  const showPatientResults =
    (patientSearchFocused || patientQuery.trim().length > 0) && !selectedPatient;

  function resetForm() {
    setStep('details');
    setConsultationType(defaultAppointmentTypeId);
    setPatientSearchFocused(false);
    setPatientQuery('');
    setSelectedPatient(null);
<<<<<<< Updated upstream
    setDepartmentId('');
    setDoctor('');
    setDoctors([]);
    setDoctorLoadError(null);
    setDate(bookingContext?.currentDate || '');
    setTime(bookingContext?.currentTime?.slice(0, 5) || '');
    setVisitMode('Hospital Visit');
    setReason('');
    setFieldErrors({});
=======
    setAppointmentType('New');
    setDepartment('');
    setDoctor('');
    setDate('');
    setSlot('');
    setVisitMode('Hospital Visit');
    setReasonBrief('');
    setNotes('');
    setRecommendation('');
>>>>>>> Stashed changes
    setSubmitting(false);
    setSubmitError(null);
    setSuccess(null);
    setFee(null);
    setFeeLoading(false);
    setFeeError(null);
<<<<<<< Updated upstream
    setPaymentChoice('PAY_LATER');
    setPaymentMethodId('');
    setAmountReceived('');
=======
    setRecommendedDate('');
    setEligibility(null);
>>>>>>> Stashed changes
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

  function cancelPayNow() {
    setPaymentDialogOpen(false);
    setPaymentChoice('PAY_LATER');
    setPaymentMethodId('');
    setAmountReceived('');
    clearFieldErrors('paymentMethod', 'amountReceived');
  }

  function savePayNowDetails() {
    const errors = {};
    if (paymentMethodsLoading) errors.paymentMethod = 'Wait while payment methods load.';
    else if (!paymentMethods.length)
      errors.paymentMethod = paymentMethodsError || 'No active payment methods are configured.';
    else if (!paymentMethodId) errors.paymentMethod = 'Select a payment method.';

    const received = Number(amountReceived);
    if (!amountReceived || !Number.isFinite(received) || received <= 0) {
      errors.amountReceived = 'Enter an amount greater than zero.';
    } else if (fee && received > Number(fee.amount)) {
      errors.amountReceived = 'Amount cannot be more than the consultation fee.';
    }

    if (Object.keys(errors).length) {
      setFieldErrors((current) => ({ ...current, ...errors }));
      return;
    }

    clearFieldErrors('paymentMethod', 'amountReceived');
    setPaymentDialogOpen(false);
  }

  function validateBookingForm() {
    const errors = {};
    if (!selectedPatient?.backendId) errors.patient = 'Select a patient.';
    if (!selectedDeptId) errors.department = 'Select a department.';
    if (!doctorId) errors.doctor = 'Select a doctor.';
    if (!date) errors.date = 'Select an appointment date.';
    else if (date < minimumDate) errors.date = 'Appointment date cannot be in the past.';
    if (!time || !/^([01]\d|2[0-3]):[0-5]\d$/.test(time))
      errors.time = 'Select a valid appointment time.';
    if (!visitMode) errors.consultationMode = 'Select a consultation mode.';
    if (!appointmentTypeId) errors.consultationType = 'Select a consultation type.';
    if (paymentChoice === 'PAY_NOW') {
      if (paymentMethodsLoading) errors.paymentMethod = 'Wait while payment methods load.';
      else if (!paymentMethods.length)
        errors.paymentMethod = paymentMethodsError || 'No active payment methods are configured.';
      else if (!paymentMethodId) errors.paymentMethod = 'Select a payment method.';
      const received = Number(amountReceived);
      if (!amountReceived || !Number.isFinite(received) || received <= 0) {
        errors.amountReceived = 'Enter an amount greater than zero.';
      } else if (fee && received > Number(fee.amount)) {
        errors.amountReceived = 'Amount cannot be more than the consultation fee.';
      }
    }
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  }

  async function handleReview(event) {
    event.preventDefault();
    if (!validateBookingForm()) {
      setSubmitError('Complete the required fields and choose a valid appointment date and time.');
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
        appointmentDate: date,
        appointmentTime: time,
      });
      const followUpError = followUpFeeError(feeResult);
      if (followUpError) {
        setFee(null);
        setFeeError(followUpError);
        showFollowUpEligibilityToast(followUpError);
        return;
      }
      if (paymentChoice === 'PAY_NOW' && Number(amountReceived) > Number(feeResult.fee)) {
        setFieldErrors((current) => ({
          ...current,
          amountReceived: 'Amount cannot be more than the consultation fee.',
        }));
        setSubmitError('Adjust the amount received to match the consultation fee.');
        return;
      }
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
      setSubmitError(error.message || 'Consultation fee could not be loaded.');
      setFeeError(error.message || 'Consultation fee could not be loaded.');
      showFollowUpEligibilityToast(error.message || '');
    } finally {
      setFeeLoading(false);
    }
  }

  function selectDepartment(value) {
    setDepartmentId(value);
    setDoctor('');
<<<<<<< Updated upstream
    setDoctors([]);
    setDoctorLoadError(null);
    clearFieldErrors('department', 'doctor');
=======
    setSlot('');
>>>>>>> Stashed changes
  }

  function selectConsultationType(value) {
    if (value !== consultationType) lastFollowUpToastKey.current = '';
    setConsultationType(value);
    setFee(null);
    setFeeError(null);
    clearFieldErrors('consultationType');
  }

  const showFollowUpEligibilityToast = useCallback((message) => {
    if (!isFollowUpType) return;
    const key = `${selectedPatient?.backendId || ''}:${doctorId}:${appointmentTypeId}`;
    if (lastFollowUpToastKey.current === key) return;
    lastFollowUpToastKey.current = key;
    setFollowUpToast(
      message || 'Follow-up eligibility and fee could not be verified. Select another consultation type or try again.'
    );
    window.clearTimeout(followUpToastTimer.current);
    followUpToastTimer.current = window.setTimeout(() => setFollowUpToast(''), 6500);
  }, [appointmentTypeId, doctorId, isFollowUpType, selectedPatient?.backendId]);

  const followUpFeeError = useCallback((result) => {
    if (!isFollowUpType) return '';
    if (result.eligibility && !result.eligibility.eligible) {
      return 'This patient is not eligible for a follow-up consultation; choose a new consultation';
    }
    if (result.consultationType && result.consultationType !== 'FOLLOW_UP') {
      return 'The follow-up fee could not be verified; choose a new consultation or try again';
    }
    return '';
  }, [isFollowUpType]);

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

  function formatAppointmentTime(value) {
    if (!value) return '—';
    const parsed = dayjs(`2000-01-01T${value}`);
    return parsed.isValid() ? parsed.format('hh:mm A') : '—';
  }

  useEffect(() => {
<<<<<<< Updated upstream
    if (!doctorId || !selectedPatient?.backendId || !date || !time || !appointmentTypeId) {
      setFee(null);
      setFeeError(null);
      setFeeLoading(false);
      return () => {};
    }
=======
    if (step !== 'review' || !doctor || !selectedPatient?.backendId) return () => {};
>>>>>>> Stashed changes
    let cancelled = false;
    setFeeLoading(true);
    setFeeError(null);
    fetchConsultationFee({
      doctorId,
      appointmentTypeId,
      patientId: selectedPatient.backendId,
<<<<<<< Updated upstream
      appointmentDate: date,
      appointmentTime: time,
    })
      .then((res) => {
        if (cancelled) return;
        const followUpError = followUpFeeError(res);
        if (followUpError) {
          setFee(null);
          setFeeError(followUpError);
          showFollowUpEligibilityToast(followUpError);
          return;
        }
        setFee({
          amount: res.fee,
          currency: res.currencyCode,
          consultationType: res.consultationType,
          eligibleUntil: res.eligibleUntil ?? res.eligibility?.eligibilityExpiresOn,
          followUpEligible: Boolean(res.eligibility?.eligible),
          readOnly: res.readOnly !== false,
        });
=======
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
>>>>>>> Stashed changes
      })
      .catch((e) => {
        if (!cancelled) {
          setFeeError(e.message);
          showFollowUpEligibilityToast(e.message || '');
        }
      })
      .finally(() => {
        if (!cancelled) setFeeLoading(false);
      });
    return () => {
      cancelled = true;
    };
<<<<<<< Updated upstream
  }, [
    doctorId,
    appointmentTypeId,
    selectedPatient?.backendId,
    date,
    time,
    followUpFeeError,
    showFollowUpEligibilityToast,
  ]);
=======
  }, [step, doctor, doctorId, appointmentTypeId, selectedPatient?.backendId, slotStartAt]);
>>>>>>> Stashed changes

  useEffect(() => {
    let cancelled = false;
    async function load() {
      try {
<<<<<<< Updated upstream
        const { branchId: contextBranchId } = await getReceptionistContext();
        if (!contextBranchId) throw new Error('Branch session missing.');
        setBranchId(contextBranchId);
        const bookingDefaults = await fetchAppointmentBookingContext();
        setBookingContext(bookingDefaults);
        setDate(bookingDefaults.currentDate);
        setTime(bookingDefaults.currentTime?.slice(0, 5) || '');
        const deptsRes = await fetchDepartments();
        setDepartments(deptsRes);
        const [typesRes, genderRes] = await Promise.all([
=======
        const { branchId, branchName: bname } = await getReceptionistContext();
        if (!branchId) throw new Error('Branch session missing.');
        setBranchName(bname);
        const [deptsRes, typesRes, doctorsRes, schedRes, genderRes] = await Promise.all([
          fetchDepartments(branchId),
>>>>>>> Stashed changes
          fetchAppointmentTypes(),
          fetchGenderMasters(),
        ]);
        const availableAppointmentTypes = typesRes?.content ?? [];
        setAppointmentTypes(availableAppointmentTypes);
        setConsultationType(
          resolveAppointmentTypeId(availableAppointmentTypes, 'New') ||
            availableAppointmentTypes[0]?.id ||
            ''
        );
        const gm = new Map(genderRes.map((g) => [g.id, text(g.name) || g.code]));
        setGenderMap(gm);
        const list = await fetchAppointmentList({ date: bookingDefaults.currentDate, size: 100 });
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
    let cancelled = false;
    fetchPaymentMethods()
      .then((rows) => {
        if (cancelled) return;
        setPaymentMethods(rows);
        setPaymentMethodsError('');
      })
      .catch((failure) => {
        if (!cancelled) {
          setPaymentMethods([]);
          setPaymentMethodsError(failure.message || 'Payment methods could not be loaded.');
        }
      })
      .finally(() => {
        if (!cancelled) setPaymentMethodsLoading(false);
      });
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
                APPOINTMENT MANAGEMENT <span>•</span>Book appointment
              </div>
            </div>
          </div>
          {error && <p className="error" role="alert">{error}</p>}
          {followUpToast && (
            <div role="status" className="toast appointment-follow-up-toast">
              <Info size={16} aria-hidden="true" />
              <span>{followUpToast}</span>
              <button
                type="button"
                aria-label="Dismiss follow-up message"
                onClick={() => setFollowUpToast('')}
              >
                <X size={15} />
              </button>
            </div>
          )}
          <div className="appointment-booking-layout">
            <div className="appointment-form appointment-form-main">
              <section
                className="appointment-section appointment-section-patient"
                aria-labelledby="patient-section-title"
              >
                <div className="appointment-section-title">
                  <span className="section-number">01</span>
                  <div>
                    <h3 id="patient-section-title">Patient</h3>
                    <p>Search by name, patient ID, UHID, or mobile.</p>
                  </div>
                </div>
                <div className="appointment-patient-layout">
                  <div className="appointment-field patient-search-field">
                    <label htmlFor="patient-search">Patient search</label>
                    <div className="appointment-search-control">
                      <Search size={16} />
                      <input
                        id="patient-search"
                        aria-label="Select patient *"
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
                                setPatientQuery(patient.name);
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
                        {!selectedPatient &&
                          patientQuery.trim() &&
                          matchingPatients.length === 0 &&
                          !patientSearching && (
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
                  {fieldErrors.patient && (
                    <span className="field-hint error" role="alert">
                      {fieldErrors.patient}
                    </span>
                  )}
                  {selectedPatient ? (
                    <div className="appointment-field appointment-selected-patient-field">
                      <label>Selected patient</label>
                      <div className="selected-patient-card">
                        <UserRound size={14} aria-hidden="true" />
                        <strong>
                          {selectedPatient.name} · {selectedPatient.id}
                        </strong>
                        <Check size={14} aria-label="Patient selected" />
                      </div>
                    </div>
                  ) : (
                    <div className="appointment-field appointment-selected-patient-field">
                      <label>Selected patient</label>
                      <div className="selected-patient-card appointment-patient-placeholder">
                        <UserRound size={14} aria-hidden="true" />
                        <span className="appointment-helper">No patient selected</span>
                      </div>
                    </div>
                  )}
                </div>
              </section>
              <section
                className="appointment-section appointment-section-department"
                aria-labelledby="appointment-section-title"
              >
                <div className="appointment-section-title">
                  <span className="section-number">02</span>
                  <div>
                    <h3 id="appointment-section-title">Department &amp; doctor</h3>
                    <p>Choose the department and provider for this visit.</p>
                  </div>
                </div>
                <div className="appointment-grid">
                  <div className="appointment-field">
                    <label htmlFor="appointment-department">
                      Department <span>*</span>
                    </label>
                    <div
                      className="appointment-department-control"
                      aria-invalid={Boolean(fieldErrors.department)}
                    >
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
                                  <span className="active-doctor-count">
                                    ● {d.activeDoctorCount ?? 0} Active
                                  </span>
                                  <span className="inactive-doctor-count">
                                    ● {d.inactiveDoctorCount ?? 0} Inactive
                                  </span>
                                </span>
                              </span>
                            ),
                          })),
                        ]}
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
                            {d.name} — {d.activeDoctorCount ?? 0} Active |{' '}
                            {d.inactiveDoctorCount ?? 0} Inactive
                          </option>
                        ))}
                      </select>
                    </div>
                    {fieldErrors.department && (
                      <span className="field-hint error" role="alert">
                        {fieldErrors.department}
                      </span>
                    )}
                  </div>
<<<<<<< Updated upstream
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
                          clearFieldErrors('doctor', 'time');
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
                          clearFieldErrors('doctor', 'time');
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
                          <option key={option.id} value={option.id}>
                            {option.label}
                          </option>
                        ))}
                      </select>
                    </div>
                    {fieldErrors.doctor && (
                      <span className="field-hint error" role="alert">
                        {fieldErrors.doctor}
                      </span>
                    )}
                    {doctorLoadError && (
                      <span className="field-hint error" role="alert">
                        {doctorLoadError}
                      </span>
                    )}
                  </div>
=======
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
>>>>>>> Stashed changes
                </div>
              </section>
              <section
                className="appointment-section appointment-section-time-mode"
                aria-labelledby="appointment-time-section-title"
              >
                <div className="appointment-section-title">
                  <span className="section-number">03</span>
                  <div>
                    <h3 id="appointment-time-section-title">Date, time &amp; consultation</h3>
                    <p>
                      Choose the appointment time, consultation details, and payment preference.
                    </p>
                  </div>
                </div>
                <div className="appointment-grid">
                  <div className="appointment-date-time-fields">
                    <div className="appointment-field">
                      <label htmlFor="appointment-date">
                        Appointment date <span>*</span>
                      </label>
                      <LocalizationProvider dateAdapter={AdapterDayjs}>
                        <DesktopDatePicker
                          value={date ? dayjs(date) : null}
                          format="DD/MM/YYYY"
                          minDate={dayjs(minimumDate)}
                          disabled={!bookingContext}
                          onChange={(value) => {
                            const nextDate =
                              value && value.isValid() ? value.format('YYYY-MM-DD') : '';
                            setDate(nextDate);
                            clearFieldErrors('date');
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
                      <label htmlFor="appointment-time">
                        Appointment time <span>*</span>
                      </label>
                      <LocalizationProvider dateAdapter={AdapterDayjs}>
                        <DesktopTimePicker
                          value={time ? dayjs(`${date || minimumDate}T${time}`) : null}
                          format="hh:mm A"
                          ampm
                          views={['hours', 'minutes']}
                          disabled={!bookingContext || !date}
                          onChange={(value) => {
                            if (!value || !value.isValid()) {
                              setTime('');
                              clearFieldErrors('time');
                              return;
                            }
                            setTime(value.format('HH:mm'));
                            clearFieldErrors('time');
                          }}
                          slotProps={{
                            textField: {
                              id: 'appointment-time',
                              size: 'small',
                              fullWidth: true,
                              placeholder: 'Select appointment time',
                              required: true,
                              error: Boolean(fieldErrors.time),
                              helperText: fieldErrors.time,
                            },
                          }}
                        />
                      </LocalizationProvider>
                    </div>
                  </div>
                  <fieldset
                    className="appointment-choice-field appointment-mode-field"
                    aria-invalid={Boolean(fieldErrors.consultationMode)}
                  >
                    <legend>
                      Consultation mode <span>*</span>
                    </legend>
                    <div className="appointment-choice-options">
                      <label className={visitMode === 'Hospital Visit' ? 'chosen' : ''}>
                        <input
                          type="radio"
                          name="consultation-mode-choice"
                          value="Hospital Visit"
                          checked={visitMode === 'Hospital Visit'}
                          onChange={() => {
                            setVisitMode('Hospital Visit');
                            clearFieldErrors('consultationMode');
                          }}
                        />
                        <Stethoscope size={15} aria-hidden="true" />
                        <span>
                          <strong>In person</strong>
                          <small>Hospital visit</small>
                        </span>
                        {visitMode === 'Hospital Visit' && (
                          <Check
                            size={14}
                            className="appointment-choice-check"
                            aria-hidden="true"
                          />
                        )}
                      </label>
                      <label className={visitMode === 'Online Consultation' ? 'chosen' : ''}>
                        <input
                          type="radio"
                          name="consultation-mode-choice"
                          value="Online Consultation"
                          checked={visitMode === 'Online Consultation'}
                          onChange={() => {
                            setVisitMode('Online Consultation');
                            clearFieldErrors('consultationMode');
                          }}
                        />
                        <Video size={15} aria-hidden="true" />
                        <span>
                          <strong>Video call</strong>
                          <small>Online consultation</small>
                        </span>
                        {visitMode === 'Online Consultation' && (
                          <Check
                            size={14}
                            className="appointment-choice-check"
                            aria-hidden="true"
                          />
                        )}
                      </label>
                    </div>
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
                    {fieldErrors.consultationMode && (
                      <span className="field-hint error" role="alert">
                        {fieldErrors.consultationMode}
                      </span>
                    )}
                  </fieldset>
                  <fieldset
                    className="appointment-choice-field appointment-type-field"
                    aria-invalid={Boolean(fieldErrors.consultationType)}
                  >
                    <legend id="appointment-consultation-type-label">
                      Consultation type <span>*</span>
                    </legend>
                    <div
                      className="appointment-choice-options appointment-type-choice-optConsultation mode *
                    ions"
                    >
                      {appointmentTypes.map((type) => (
                        <label
                          className={consultationType === type.id ? 'chosen' : ''}
                          key={type.id}
                        >
                          <input
                            type="radio"
                            name="appointment-type-choice"
                            value={type.id}
                            checked={consultationType === type.id}
                            onChange={() => selectConsultationType(type.id)}
                          />
                          <span>
                            <strong>{type.name}</strong>
                            <small>
                              {/follow/i.test(`${type.name} ${type.code || ''}`)
                                ? 'For an ongoing concern or a return visit.'
                                : 'For a first visit or a new concern.'}
                            </small>
                          </span>
                          {consultationType === type.id && (
                            <Check
                              size={14}
                              className="appointment-choice-check"
                              aria-hidden="true"
                            />
                          )}
                        </label>
                      ))}
                    </div>
                    <select
                      id="appointment-consultation-type"
                      className="appointment-consultation-type-native-select"
                      value={consultationType}
                      onChange={(event) => selectConsultationType(event.target.value)}
                      aria-label="Consultation type *"
                      required
                    >
                      <option value="">Select consultation type</option>
                      {appointmentTypes.map((type) => (
                        <option key={type.id} value={type.id}>
                          {type.name}
                        </option>
                      ))}
                    </select>
                    {!appointmentTypes.length && (
                      <span className="field-hint error">
                        No active consultation types are configured for this branch.
                      </span>
                    )}
                    {fee?.followUpEligible && fee.eligibleUntil && (
                      <small className="appointment-consultation-type-eligibility">
                        Follow-up eligible through{' '}
                        {new Date(`${fee.eligibleUntil}T00:00:00+05:30`).toLocaleDateString(
                          'en-IN'
                        )}
                      </small>
                    )}
                  </fieldset>
                  <fieldset
                    className="appointment-choice-field appointment-payment-field"
                    aria-invalid={Boolean(fieldErrors.paymentMethod || fieldErrors.amountReceived)}
                  >
                    <legend>
                      <CreditCard size={12} aria-hidden="true" /> Payment choice
                    </legend>
                    <div className="appointment-choice-options appointment-payment-options">
                      <label className={paymentChoice === 'PAY_NOW' ? 'chosen' : ''}>
                        <input
                          type="radio"
                          name="appointment-payment-choice"
                          value="PAY_NOW"
                          checked={paymentChoice === 'PAY_NOW'}
                          onChange={() => {
                            setPaymentChoice('PAY_NOW');
                            setPaymentDialogOpen(true);
                            clearFieldErrors('paymentMethod', 'amountReceived');
                          }}
                        />
                        <span>
                          <strong>Pay now</strong>
                          <small>Collect at booking</small>
                        </span>
                      </label>
                      <label className={paymentChoice === 'PAY_LATER' ? 'chosen' : ''}>
                        <input
                          type="radio"
                          name="appointment-payment-choice"
                          value="PAY_LATER"
                          checked={paymentChoice === 'PAY_LATER'}
                          onChange={() => {
                            setPaymentChoice('PAY_LATER');
                            setPaymentMethodId('');
                            setAmountReceived('');
                            clearFieldErrors('paymentMethod', 'amountReceived');
                          }}
                        />
                        <span>
                          <strong>Pay later</strong>
                          <small>Keep balance due</small>
                        </span>
                      </label>
                    </div>
                    {paymentChoice === 'PAY_NOW' && (
                      <Dialog
                        open={paymentDialogOpen}
                        onClose={cancelPayNow}
                        fullWidth
                        maxWidth="xs"
                        aria-labelledby="appointment-payment-dialog-title"
                      >
                        <DialogTitle id="appointment-payment-dialog-title">
                          Collect consultation payment
                        </DialogTitle>
                        <DialogContent dividers className="appointment-payment-dialog-content">
                          <label className="appointment-field">
                            <span>
                              Payment method <span>*</span>
                            </span>
                            <select
                              aria-label="Payment method *"
                              required
                              value={paymentMethodId}
                              disabled={paymentMethodsLoading || !paymentMethods.length}
                              onChange={(event) => {
                                setPaymentMethodId(event.target.value);
                                clearFieldErrors('paymentMethod');
                              }}
                            >
                              <option value="">
                                {paymentMethodsLoading ? 'Loading methods…' : 'Select method'}
                              </option>
                              {paymentMethods.map((method) => (
                                <option key={method.id} value={method.id}>
                                  {method.name}
                                </option>
                              ))}
                            </select>
                            {(fieldErrors.paymentMethod ||
                              paymentMethodsError ||
                              (!paymentMethodsLoading && !paymentMethods.length)) && (
                              <span className="field-hint error" role="alert">
                                {fieldErrors.paymentMethod ||
                                  paymentMethodsError ||
                                  'No active payment methods are configured.'}
                              </span>
                            )}
                          </label>
                          <label className="appointment-field">
                            <span>
                              Amount received ({fee?.currency || 'INR'}) <span>*</span>
                            </span>
                            <input
                              aria-label="Amount received *"
                              type="number"
                              min="0.01"
                              max={fee?.amount ?? undefined}
                              step="0.01"
                              required
                              value={amountReceived}
                              onChange={(event) => {
                                setAmountReceived(event.target.value);
                                clearFieldErrors('amountReceived');
                              }}
                              placeholder="Enter amount"
                            />
                            {fieldErrors.amountReceived && (
                              <span className="field-hint error" role="alert">
                                {fieldErrors.amountReceived}
                              </span>
                            )}
                          </label>
                          {fee && (
                            <p className="appointment-payment-balance">
                              Balance due:{' '}
                              {formatCurrencyAmount(
                                Math.max(Number(fee.amount) - (Number(amountReceived) || 0), 0),
                                fee.currency
                              )}
                            </p>
                          )}
                        </DialogContent>
                        <DialogActions>
                          <Button type="button" onClick={cancelPayNow}>
                            Cancel
                          </Button>
                          <Button type="button" variant="contained" onClick={savePayNowDetails}>
                            Save payment details
                          </Button>
                        </DialogActions>
                      </Dialog>
                    )}
                  </fieldset>
                  <div className="appointment-field appointment-reason">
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
                </div>
<<<<<<< Updated upstream
                {feeLoading && <p>Checking consultation fee…</p>}
                {visibleFeeError && <p className="error">{visibleFeeError}</p>}
              </section>
              {submitError && (
                <p className="error" role="alert">
                  {submitError}
                </p>
              )}
            </div>
            <aside className="appointment-summary-sidebar" aria-label="Appointment summary">
              <section className="appointment-live-summary">
                <header>
                  <h2>APPOINTMENT SUMMARY</h2>
                  <div className="appointment-summary-date">
                    <CalendarDays size={17} aria-hidden="true" />
                    <div>
                      <strong>{date ? dayjs(date).format('dddd, MMMM D') : 'Choose a date'}</strong>
                      <small>
                        <Clock3 size={11} aria-hidden="true" />
                        {date ? dayjs(date).format('YYYY') : ''}
                        {time ? ` · ${formatAppointmentTime(time)}` : ''}
                      </small>
                    </div>
                  </div>
                </header>
                <div className="appointment-summary-items">
                  <div>
                    <span className="appointment-summary-icon">
                      <UserRound size={15} />
                    </span>
                    <div>
                      <small>Patient</small>
                      <strong>{selectedPatient?.name || 'Select patient'}</strong>
                      <small>Patient ID: {selectedPatient?.id || '—'}</small>
                    </div>
                  </div>
                  <div>
                    <span className="appointment-summary-icon">
                      <Stethoscope size={15} />
                    </span>
                    <div>
                      <small>Department &amp; doctor</small>
                      <strong>{doctorLabel === '—' ? 'Select doctor' : doctorLabel}</strong>
                      <small>
                        {departments.find((item) => item.id === departmentId)?.name ||
                          'Select department'}
                      </small>
                    </div>
                  </div>
                  <div>
                    <span className="appointment-summary-icon">
                      <CalendarDays size={15} />
                    </span>
                    <div>
                      <small>Consultation</small>
                      <strong>{selectedAppointmentType?.name || 'Select consultation type'}</strong>
                      <small>
                        {visitMode === 'Hospital Visit'
                          ? 'In person'
                          : visitMode === 'Online Consultation'
                            ? 'Video call'
                            : 'Select a mode'}
                      </small>
                    </div>
                  </div>
                  {paymentChoice === 'PAY_NOW' && paymentMethodId && amountReceived && (
                    <div className="appointment-summary-payment">
                      <span className="appointment-summary-icon">
                        <CreditCard size={15} aria-hidden="true" />
                      </span>
                      <div>
                        <small>Payment</small>
                        <strong>{selectedPaymentMethod?.name || 'Payment method'}</strong>
                        <small>
                          Received {formatCurrencyAmount(Number(amountReceived), fee?.currency)}
                        </small>
                      </div>
                      <span className="appointment-summary-payment-actions">
                        <button
                          type="button"
                          aria-label="Edit payment details"
                          title="Edit payment details"
                          onClick={() => setPaymentDialogOpen(true)}
                        >
                          <Pencil size={13} aria-hidden="true" />
                        </button>
                        <button
                          type="button"
                          aria-label="Cancel Pay Now payment"
                          title="Cancel Pay Now payment"
                          onClick={cancelPayNow}
                        >
                          <X size={14} aria-hidden="true" />
                        </button>
                      </span>
                    </div>
                  )}
                  <div className="appointment-summary-fee">
                    <span>Consultation fee</span>
                    <strong>
                      {fee
=======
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
>>>>>>> Stashed changes
                        ? formatCurrencyAmount(fee.amount, fee.currency)
                        : feeLoading
                          ? 'Checking…'
                          : 'Not configured'}
                    </strong>
                  </div>
                  {visibleFeeError && (
                    <p className="error" role="alert">
                      {visibleFeeError}
                    </p>
                  )}
                </div>
              </section>
              <section className="appointment-type-help">
                <h3>
                  <Info size={14} aria-hidden="true" /> Choosing a consultation type
                </h3>
                {appointmentTypes.length ? (
                  appointmentTypes.map((type) => (
                    <div key={type.id}>
                      <strong>{type.name}</strong>
                      <p>
                        {/follow/i.test(`${type.name} ${type.code || ''}`)
                          ? 'For an ongoing concern or a return visit.'
                          : 'For a first visit or a new concern.'}
                      </p>
                    </div>
                  ))
                ) : (
                  <p>No active consultation types are configured for this branch.</p>
                )}
              </section>
              <div className="appointment-summary-actions">
                <button
                  type="button"
                  className="appointment-summary-cancel-button"
                  aria-label="Cancel appointment booking from summary"
                  onClick={returnToAppointments}
                >
                  Cancel
                </button>
                <button
                  type="button"
                  className="appointment-summary-review-button"
                  aria-label="Review appointment from summary"
                  onClick={handleReview}
                >
                  Review appointment <ArrowRight size={15} aria-hidden="true" />
                </button>
                <button
                  type="button"
                  className="appointment-summary-back-button"
                  aria-label="Back to appointments from summary"
                  onClick={returnToAppointments}
                >
                  ← Back to appointments
                </button>
              </div>
<<<<<<< Updated upstream
            </aside>
=======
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
>>>>>>> Stashed changes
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
<<<<<<< Updated upstream
                <div>
                  <span>Patient</span>
                  <strong>
                    {selectedPatient?.name} ({selectedPatient?.uhid})
                  </strong>
                </div>
                <div>
                  <span>Department</span>
                  <strong>
                    {departments.find((item) => item.id === departmentId)?.name || '—'}
                  </strong>
                </div>
                <div>
                  <span>Doctor</span>
                  <strong>{doctorLabel}</strong>
                </div>
                <div>
                  <span>Date & time</span>
                  <strong>
                    {date ? dayjs(date).format('DD/MM/YYYY') : '—'} · {formatAppointmentTime(time)}
                  </strong>
                </div>
                <div>
                  <span>Consultation mode</span>
                  <strong>{visitMode}</strong>
                </div>
                <div>
                  <span>Reason</span>
                  <strong>{reason || '—'}</strong>
                </div>
                <div>
                  <span>Consultation type</span>
                  <strong>{selectedAppointmentType?.name || '—'}</strong>
                </div>
                <div>
                  <span>Consultation fee</span>
                  <strong>
                    {fee
                      ? formatCurrencyAmount(fee.amount, fee.currency)
                      : feeLoading
                        ? 'Checking…'
                        : 'Not configured'}
                  </strong>
                </div>
                <div>
                  <span>Payment choice</span>
                  <strong>{paymentChoice === 'PAY_NOW' ? 'Pay now' : 'Pay later'}</strong>
                </div>
                {paymentChoice === 'PAY_NOW' && (
                  <>
                    <div>
                      <span>Payment method</span>
                      <strong>{selectedPaymentMethod?.name || '—'}</strong>
                    </div>
                    <div>
                      <span>Amount received</span>
                      <strong>{formatCurrencyAmount(Number(amountReceived), fee?.currency)}</strong>
                    </div>
                    <div>
                      <span>Balance due</span>
                      <strong>
                        {formatCurrencyAmount(
                          Math.max(Number(fee?.amount || 0) - (Number(amountReceived) || 0), 0),
                          fee?.currency
                        )}
                      </strong>
                    </div>
                  </>
                )}
                {fee?.followUpEligible && fee.eligibleUntil && (
                  <div>
                    <span>Follow-up eligible through</span>
                    <strong>{fee.eligibleUntil}</strong>
                  </div>
                )}
=======
                <div><span>Patient</span><strong>{selectedPatient?.name} ({selectedPatient?.uhid})</strong></div>
                <div><span>Department</span><strong>{department || '—'}</strong></div>
                <div><span>Doctor</span><strong>{doctor || '—'}</strong></div>
                <div><span>Date & time</span><strong>{date} · {slot || '—'}</strong></div>
                <div><span>Visit mode</span><strong>{visitMode}</strong></div>
                <div><span>Reason</span><strong>{reasonBrief || '—'}</strong></div>
                <div><span>Consultation fee</span><strong>{fee ? formatCurrencyAmount(fee.amount, fee.currency) : feeLoading ? 'Checking…' : 'Not configured'}{fee?.eligibility?.eligible ? ' (follow-up eligible)' : ''}</strong></div>
>>>>>>> Stashed changes
              </div>
              {visibleFeeError && <p className="error">Fee not configured: {visibleFeeError}</p>}
            </section>
            <div className="review-callout">
              <ShieldCheck size={14} />
              <p>
                <strong>Confirm booking.</strong> The consultation fee and billing record will be
                saved with the appointment.
                {paymentChoice === 'PAY_NOW'
                  ? ' The amount received will be recorded and a receipt generated.'
                  : ' The fee will remain due for later payment.'}
              </p>
            </div>
            {submitting && <p className="appointment-helper">Creating appointment…</p>}
            {success && (
              <div className="review-callout" role="status">
                <ShieldCheck size={17} />
                <p>
                  <strong>Appointment created successfully.</strong> Appointment ID: {success.id}
                  <br />
                  Booking date & time: {formatBookingDateTime(success.bookedAt)}
                  <br />
                  Payment status: {success.paymentStatus || 'UNPAID'}
                  {success.billNumber && <> · Bill: {success.billNumber}</>}
                  {success.receiptNumber && (
                    <>
                      <br />
                      Receipt: {success.receiptNumber}
                    </>
                  )}
                </p>
              </div>
            )}
            {submitError && <p className="error">{submitError}</p>}
            <div className="appointment-form-footer">
              {!success && (
                <button
                  type="button"
                  className="appointment-secondary-button"
                  onClick={() => setStep('details')}
                >
                  Back
                </button>
              )}
              {success && (
                <button
                  type="button"
                  className="appointment-secondary-button"
                  onClick={returnToAppointments}
                >
                  Back to appointments
                </button>
              )}
              {!submitting && !success && (
<<<<<<< Updated upstream
                <button
                  type="button"
                  className="appointment-primary-button"
                  disabled={!fee || feeLoading || Boolean(feeError)}
                  onClick={createNewAppointment}
                >
                  Confirm booking
                </button>
=======
                <button type="button" className="appointment-primary-button" onClick={createNewAppointment}>Confirm booking</button>
>>>>>>> Stashed changes
              )}
            </div>
            <div className="appointment-security-note">
              <ShieldCheck size={14} /> Appointment details are validated and audit logged.
            </div>
          </div>
        </div>
      </div>
    );
  }

  // --- Appointment creation ---
  async function createNewAppointment() {
<<<<<<< Updated upstream
    if (!validateBookingForm()) {
      setStep('details');
      setSubmitError('Complete the required fields and choose a valid appointment date and time.');
      return;
    }
    if (!branchId || !appointmentTypeId || !fee) {
      setStep('details');
      setSubmitError('Appointment details or consultation fee are not ready. Try again.');
=======
    if (!selectedPatient || !doctorId || !slot || !appointmentTypeId) {
      setSubmitError('Please fill all required fields.');
>>>>>>> Stashed changes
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
        appointmentDate: date,
        appointmentTime: time,
        consultationMode: visitMode,
        reason,
        paymentChoice,
        paymentMethodId,
        amountReceived,
      });
      const response = await createAppointment(payload);
      setSubmitting(false);
      setSuccess(response);
      setSubmitError(null);
      onToast?.(
        `${selectedPatient.name} booked · ${response.id}${response.receiptNumber ? ` · Receipt ${response.receiptNumber}` : ''}`
      );
    } catch (err) {
      setSubmitting(false);
      const message = err.message || 'Failed to create appointment.';
      setSubmitError(message);
      if (/date.*past|past.*date/i.test(message)) {
        setFieldErrors((current) => ({ ...current, date: message }));
        setStep('details');
      }
      setSuccess(null);
    }
  }

  return step === 'details' ? null : step === 'review' ? null : null;
}
