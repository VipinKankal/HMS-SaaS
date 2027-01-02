import '../styles/PatientServiceBookingModal.css';

import { useRef, useMemo, useState, useEffect } from 'react';
import {
  X,
  Clock,
  Search,
  Trash2,
  Calendar,
  ScanLine,
  ArrowRight,
  ChevronDown,
  ShieldCheck,
  CheckCircle2,
  FlaskConical,
} from 'lucide-react';
import {
  Alert,
  Radio,
  Button,
  Dialog,
  Checkbox,
  MenuItem,
  TextField,
  RadioGroup,
  DialogActions,
  DialogContent,
  CircularProgress,
  FormControlLabel,
} from '@mui/material';

import { hasSessionPermission } from '../../../../../services/sessionManager';
import {
  fetchPatientBill,
  fetchPatientBills,
  fetchPaymentMethods,
  recordPatientPayment,
  fetchPatientReceiptByPayment,
} from '../services/billingApi';
import {
  fetchAllAdmissions,
  fetchBookingDoctors,
  createRadiologyOrder,
  createLaboratoryOrder,
  fetchBookableServices,
  fetchPatientOpdVisits,
  searchBookingPatients,
  getReceptionistContext,
} from '../services/serviceBookingApi';

const money = (amount) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 4,
  }).format(Number(amount) || 0);

function patientName(patient) {
  if (!patient) return ' ';

  return (
    [patient.firstName, patient.middleName, patient.lastName].filter(Boolean).join(' ') ||
    'Unnamed patient'
  );
}

function toInputDate(date = new Date()) {
  const dd = String(date.getDate()).padStart(2, '0');
  const mm = String(date.getMonth() + 1).padStart(2, '0');
  const yyyy = date.getFullYear();
  return `${dd}-${mm}-${yyyy}`;
}

function toInputTime(date = new Date()) {
  const hh = String(date.getHours()).padStart(2, '0');
  const min = String(date.getMinutes()).padStart(2, '0');
  return `${hh}:${min}`;
}

function toApiLocalDateTime(date, time) {
  const [day, month, year] = date.split('-');
  return `${year}-${month}-${day}T${time}:00`;
}

function createKey() {
  return (
    globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`
  );
}

function storageKey(kind, fingerprint) {
  return `hms.service-booking.v1:${kind}:${fingerprint}`;
}

function readStored(kind, fingerprint) {
  const value = window.sessionStorage.getItem(storageKey(kind, fingerprint));
  if (!value) return null;
  try {
    return JSON.parse(value);
  } catch {
    throw new Error('Saved booking retry data is invalid. Verify the existing order before retrying.');
  }
}

function writeStored(kind, fingerprint, value) {
  window.sessionStorage.setItem(storageKey(kind, fingerprint), JSON.stringify(value));
}

function clearStored(kind, fingerprint) {
  window.sessionStorage.removeItem(storageKey(kind, fingerprint));
}

function keyFor(keys, fingerprint, kind) {
  if (!keys.current.has(fingerprint)) {
    const stored = readStored(kind, fingerprint);
    keys.current.set(fingerprint, stored?.key || createKey());
    if (!stored?.key) writeStored(kind, fingerprint, { key: keys.current.get(fingerprint) });
  }
  return keys.current.get(fingerprint);
}

function rememberCreatedOrder(fingerprint, key, order) {
  writeStored('order', fingerprint, {
    key,
    order: {
      id: order.id,
      orderNumber: order.orderNumber,
      accessionNumber: order.accessionNumber,
      patientBillId: order.patientBillId,
      billingStatus: order.billingStatus,
    },
  });
}

function storedOrder(fingerprint) {
  return readStored('order', fingerprint)?.order ?? null;
}

function amountFromBill(bill, field) {
  const amount = Number(bill?.[field]);
  if (!Number.isFinite(amount) || amount < 0) {
    throw new Error(`The linked invoice has an invalid ${field}.`);
  }
  return amount;
}

function billPaymentStatus(bill) {
  const paid = Number(bill.paidAmount) || 0;
  const outstanding = Number.isFinite(Number(bill.outstandingAmount))
    ? Number(bill.outstandingAmount)
    : Math.max(0, (Number(bill.grandTotal) || 0) - paid);
  return outstanding <= 0 ? 'PAID' : paid > 0 ? 'PARTIAL' : 'DUE';
}

function paymentStatusForBills(bills) {
  if (bills.length === 0) return 'PENDING';
  const statuses = bills.map(billPaymentStatus);
  if (statuses.some((status) => status === 'PARTIAL')) return 'PARTIAL';
  return statuses.includes('DUE') ? 'DUE' : 'PAID';
}

export default function PatientServiceBookingModal({ open, type, onClose, onBooked, onToast }) {
  const [activeType, setActiveType] = useState(type || 'LAB');
  const isActiveLab = activeType === 'LAB';
  const title = isActiveLab ? 'Book laboratory tests' : 'Book radiology procedures';
  const BookingIcon = isActiveLab ? FlaskConical : ScanLine;

  const [query, setQuery] = useState('');
  const [serviceQuery, setServiceQuery] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [appointmentDate, setAppointmentDate] = useState(() => toInputDate());
  const [appointmentTime, setAppointmentTime] = useState(() => toInputTime());

  const [patientResults, setPatientResults] = useState([]);
  const [patient, setPatient] = useState(null);
  const [doctorOptions, setDoctorOptions] = useState([]);
  const [orderingDoctorId, setOrderingDoctorId] = useState('');
  const [orderingDoctorTouched, setOrderingDoctorTouched] = useState(false);
  const [doctorOptionsLoading, setDoctorOptionsLoading] = useState(false);
  const [doctorOptionsError, setDoctorOptionsError] = useState('');
  const [branch, setBranch] = useState(null);
  const [admissions, setAdmissions] = useState([]);
  const [admissionId, setAdmissionId] = useState('');
  const [admissionsLoading, setAdmissionsLoading] = useState(false);
  const [opdVisits, setOpdVisits] = useState([]);
  const [opdVisitId, setOpdVisitId] = useState('');
  const [opdVisitsLoading, setOpdVisitsLoading] = useState(false);
  const [opdVisitError, setOpdVisitError] = useState('');
  const [services, setServices] = useState([]);
  const [selectedIds, setSelectedIds] = useState([]);
  const [paymentChoice, setPaymentChoice] = useState('PAY_LATER');
  const [paymentMethods, setPaymentMethods] = useState([]);
  const [paymentMethodsLoaded, setPaymentMethodsLoaded] = useState(false);
  const [paymentMethodsLoading, setPaymentMethodsLoading] = useState(false);
  const [paymentMethodsError, setPaymentMethodsError] = useState('');
  const [paymentMethodId, setPaymentMethodId] = useState('');
  const [amountReceived, setAmountReceived] = useState('');
  const [amountEdited, setAmountEdited] = useState(false);
  const [invoiceSummary, setInvoiceSummary] = useState(null);
  const [receiptDetails, setReceiptDetails] = useState(null);
  const [loading, setLoading] = useState(false);
  const [searching, setSearching] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [catalogError, setCatalogError] = useState('');
  const [admissionError, setAdmissionError] = useState('');
  const [finished, setFinished] = useState(false);
  const [orders, setOrders] = useState([]);

  const inFlight = useRef(false);
  const orderKeys = useRef(new Map());
  const paymentKeys = useRef(new Map());

  const activeAdmissionPermission =
    hasSessionPermission('RECEPTIONIST', 'RECEP_ADMISSION_VIEW') ||
    hasSessionPermission('RECEPTIONIST', 'IPD_ADMISSION_VIEW');

  const categories = useMemo(() => {
    const set = new Set();
    services.forEach((s) => {
      const cat = isActiveLab ? s.category : s.modality || s.bodyPart;
      if (cat) set.add(cat);
    });
    return ['ALL', ...Array.from(set)];
  }, [services, isActiveLab]);

  const selectedServices = useMemo(
    () => services.filter((service) => selectedIds.includes(service.id)),
    [services, selectedIds]
  );

  const duplicateDoctorNames = useMemo(() => {
    const counts = new Map();
    doctorOptions.forEach((doctor) => {
      const name = [doctor.firstName, doctor.middleName, doctor.lastName]
        .filter(Boolean)
        .join(' ')
        .trim()
        .toLowerCase();
      counts.set(name, (counts.get(name) || 0) + 1);
    });
    return new Set([...counts].filter(([, count]) => count > 1).map(([name]) => name));
  }, [doctorOptions]);

  const filteredServices = useMemo(() => {
    const term = serviceQuery.trim().toLowerCase();
    return services.filter((service) => {
      const cat = isActiveLab ? service.category : service.modality || service.bodyPart;
      if (categoryFilter !== 'ALL' && cat !== categoryFilter) return false;
      if (!term) return true;
      return [
        service.name,
        service.code,
        service.category,
        service.sampleType,
        service.modality,
        service.bodyPart,
      ]
        .filter(Boolean)
        .some((val) => String(val).toLowerCase().includes(term));
    });
  }, [services, serviceQuery, categoryFilter, isActiveLab]);

  const total = selectedServices.reduce((sum, service) => sum + service.price, 0);
  const patientAdmissions = admissions.filter((admission) => admission.patientId === patient?.id);
  const selectedPatientId = patient?.id;

  const canConfirm =
    Boolean(
      patient?.id && branch?.branchId && selectedServices.length && !submitting && !finished
    ) &&
    !loading &&
    !admissionsLoading &&
    !admissionError &&
    !opdVisitsLoading &&
    !opdVisitError &&
    (patientAdmissions.length < 2 || Boolean(admissionId)) &&
    (patientAdmissions.length > 0 || opdVisits.length < 2 || Boolean(opdVisitId)) &&
    (paymentChoice !== 'PAY_NOW' ||
      total === 0 ||
      (!paymentMethodsLoading &&
        Boolean(paymentMethodId) &&
        Number.isFinite(Number(amountReceived)) &&
        Number(amountReceived) > 0));

  useEffect(() => {
    if (!open) return undefined;
    const controller = new AbortController();
    let active = true;
    const nextType = type || 'LAB';
    setActiveType(nextType);
    setLoading(true);
    setError('');
    setSuccess('');
    setReceiptDetails(null);
    setCatalogError('');
    setAdmissionError('');
    setFinished(false);
    setOrders([]);
    setBranch(null);
    setPatient(null);
    setDoctorOptions([]);
    setOrderingDoctorId('');
    setOrderingDoctorTouched(false);
    setDoctorOptionsError('');
    setQuery('');
    setServiceQuery('');
    setCategoryFilter('ALL');
    setAppointmentDate(toInputDate());
    setAppointmentTime(toInputTime());
    setSelectedIds([]);
    setAdmissions([]);
    setOpdVisits([]);
    setOpdVisitId('');
    setOpdVisitError('');
    setAdmissionsLoading(activeAdmissionPermission);
    setPaymentMethods([]);
    setPaymentMethodsLoaded(false);
    setPaymentMethodsError('');
    orderKeys.current.clear();
    paymentKeys.current.clear();
    setPaymentChoice('PAY_LATER');
    setPaymentMethodId('');
    setAmountReceived('');
    setAmountEdited(false);
    setInvoiceSummary(null);

    Promise.resolve()
      .then(getReceptionistContext)
      .then((branchInfo) => {
        if (!active) return;
        if (!branchInfo.branchId)
          throw new Error('The current branch is not available in this session.');
        setBranch(branchInfo);
      })
      .catch((failure) => {
        if (!active) return;
        setCatalogError(failure.message || 'Booking details could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    if (!activeAdmissionPermission) {
      setAdmissionError(
        'Cannot verify an active IPD admission with your current permissions. Contact an administrator before booking.'
      );
    } else {
      fetchAllAdmissions('RECEPTIONIST', 'ADMITTED', { signal: controller.signal })
        .then((response) => {
          if (active) setAdmissions(response.content.filter((item) => item.status === 'ADMITTED'));
        })
        .catch((failure) => {
          if (active)
            setAdmissionError(failure.message || 'Active IPD admissions could not be verified.');
        })
        .finally(() => {
          if (active) setAdmissionsLoading(false);
        });
    }

    return () => {
      active = false;
      controller.abort();
    };
  }, [open, type, activeAdmissionPermission]);

  useEffect(() => {
    if (!open) return undefined;
    const controller = new AbortController();
    let active = true;
    setDoctorOptionsLoading(true);
    setDoctorOptionsError('');
    fetchBookingDoctors({ signal: controller.signal })
      .then((rows) => {
        if (active) setDoctorOptions(rows);
      })
      .catch((failure) => {
        if (active && !controller.signal.aborted) {
          setDoctorOptionsError(failure.message || 'Active branch doctors could not be loaded.');
        }
      })
      .finally(() => {
        if (active) setDoctorOptionsLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [open]);

  useEffect(() => {
    if (!open || !selectedPatientId || patientAdmissions.length > 0) {
      setOpdVisits([]);
      setOpdVisitId('');
      setOpdVisitError('');
      setOpdVisitsLoading(false);
      return () => {};
    }
    if (!hasSessionPermission('RECEPTIONIST', 'OPD_VIEW')) {
      setOpdVisitError(
        'Cannot verify an active OPD visit with your current permissions. Contact an administrator before booking.'
      );
      return () => {};
    }
    const controller = new AbortController();
    let active = true;
    setOpdVisitsLoading(true);
    setOpdVisitError('');
    fetchPatientOpdVisits(selectedPatientId, { signal: controller.signal })
      .then((rows) => {
        if (active) {
          setOpdVisits(rows);
          setOpdVisitId(rows.length === 1 ? rows[0].id : '');
        }
      })
      .catch((failure) => {
        if (active) setOpdVisitError(failure.message || 'Active OPD visits could not be verified.');
      })
      .finally(() => {
        if (active) setOpdVisitsLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [open, selectedPatientId, patientAdmissions.length]);

  useEffect(() => {
    if (!open || !selectedPatientId || orderingDoctorTouched || !doctorOptions.length) {
      return;
    }
    const latestAdmission = admissions
      .filter((admission) => admission.patientId === selectedPatientId)
      .slice()
      .sort((left, right) =>
        String(right.admittedAt || right.createdAt || '')
          .localeCompare(String(left.admittedAt || left.createdAt || ''))
      )[0];
    const candidateIds = [
      latestAdmission?.attendingDoctorId,
      latestAdmission?.admittingDoctorId,
      ...opdVisits.map((visit) => visit.doctorId),
    ].filter(Boolean);
    const defaultDoctor = candidateIds
      .map((candidateId) =>
        doctorOptions.find((option) => option.doctorId === candidateId)
          || doctorOptions.find((option) => option.userId === candidateId)
      )
      .find(Boolean);
    if (defaultDoctor) setOrderingDoctorId(defaultDoctor.doctorId);
  }, [
    open,
    selectedPatientId,
    admissions,
    opdVisits,
    doctorOptions,
    orderingDoctorTouched,
  ]);

  useEffect(() => {
    if (!open || !branch?.branchId) return undefined;
    const controller = new AbortController();
    let active = true;
    setLoading(true);
    setServices([]);
    setSelectedIds([]);
    setCategoryFilter('ALL');
    fetchBookableServices(activeType, branch.branchId, { signal: controller.signal })
      .then((rows) => {
        if (active) {
          setServices(rows);
          setCatalogError('');
        }
      })
      .catch((failure) => {
        if (active) setCatalogError(failure.message || 'Service prices could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [open, activeType, branch?.branchId]);

  useEffect(() => {
    const term = query.trim();
    if (!open || patient || term.length < 2) {
      setPatientResults([]);
      setSearching(false);
      return undefined;
    }
    const controller = new AbortController();
    let active = true;
    const timer = window.setTimeout(async () => {
      setSearching(true);
      setError('');
      try {
        const result = await searchBookingPatients(term, { signal: controller.signal });
        if (active) setPatientResults(result?.content ?? []);
      } catch (failure) {
        if (active) setError(failure.message || 'Patient search failed.');
      } finally {
        if (active) setSearching(false);
      }
    }, 300);
    return () => {
      active = false;
      window.clearTimeout(timer);
      controller.abort();
    };
  }, [open, patient, query]);

  useEffect(() => {
    if (!open || paymentChoice !== 'PAY_NOW' || paymentMethodsLoaded) return undefined;
    const controller = new AbortController();
    let active = true;
    setPaymentMethodsLoading(true);
    setPaymentMethodsError('');
    fetchPaymentMethods({ signal: controller.signal })
      .then((rows) => {
        if (active) setPaymentMethods(rows);
      })
      .catch((failure) => {
        if (active) setPaymentMethodsError(failure.message || 'Payment methods could not be loaded.');
      })
      .finally(() => {
        if (active) {
          setPaymentMethodsLoading(false);
          setPaymentMethodsLoaded(true);
        }
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [open, paymentChoice, paymentMethodsLoaded]);

  function resetPatientBoundState() {
    setSelectedIds([]);
    setPaymentChoice('PAY_LATER');
    setPaymentMethodId('');
    setAmountReceived('');
    setAmountEdited(false);
    setInvoiceSummary(null);
    setError('');
    setSuccess('');
    setOrders([]);
    setOpdVisitError('');
    setOpdVisits([]);
    setOpdVisitId('');
    setAdmissionId('');
    setOrderingDoctorId('');
    setOrderingDoctorTouched(false);
  }

  function choosePatient(value) {
    if (submitting || !value?.id || String(value.status).toUpperCase() !== 'ACTIVE') return;
    resetPatientBoundState();
    setPatient(value);
    setQuery('');
    setPatientResults([]);
    const matches = admissions.filter((admission) => admission.patientId === value.id);
    setAdmissionId(matches.length === 1 ? matches[0].id : '');
    setOpdVisits([]);
    setOpdVisitId('');
  }

  function clearPatient() {
    if (submitting || finished) return;
    resetPatientBoundState();
    setPatient(null);
    setQuery('');
    setPatientResults([]);
  }

  function toggleService(id) {
    const next = selectedIds.includes(id)
      ? selectedIds.filter((value) => value !== id)
      : [...selectedIds, id];
    setSelectedIds(next);
    if (paymentChoice === 'PAY_NOW') {
      const nextTotal = services
        .filter((service) => next.includes(service.id))
        .reduce((sum, service) => sum + service.price, 0);
      setAmountReceived(nextTotal ? String(nextTotal) : '');
      setAmountEdited(false);
    }
  }

  function clearSelection() {
    if (submitting || finished) return;
    setSelectedIds([]);
    setAmountReceived('');
    setAmountEdited(false);
    setInvoiceSummary(null);
  }

  function choosePayment(choice) {
    setPaymentChoice(choice);
    setError('');
    setInvoiceSummary(null);
    if (choice === 'PAY_NOW') {
      setAmountReceived(total ? String(total) : '');
      setAmountEdited(false);
    }
    else {
      setPaymentMethodId('');
      setAmountReceived('');
      setAmountEdited(false);
    }
  }

  async function submit(event) {
    event.preventDefault();
    if (inFlight.current || !canConfirm) return;
    if (
      paymentChoice === 'PAY_NOW' &&
      total > 0 &&
      (!Number.isFinite(Number(amountReceived)) ||
        Number(amountReceived) <= 0)
    ) {
      setError('Enter a payment amount greater than zero.');
      return;
    }

    inFlight.current = true;
    setSubmitting(true);
    setError('');
    setSuccess('');
    const contextAdmission =
      patientAdmissions.length > 1 ? admissionId : patientAdmissions[0]?.id || '';
    const contextOpdVisit = contextAdmission
      ? ''
      : opdVisits.length > 1
        ? opdVisitId
        : opdVisits[0]?.id || '';
    const bookingFingerprint = JSON.stringify([
      activeType,
      patient.id,
      branch.branchId,
      contextAdmission || null,
      contextOpdVisit || null,
      selectedServices.map((service) => service.id),
    ]);
    const storedDisplayedBookingAt = readStored('displayed-at', bookingFingerprint);
    const displayedBookingAt =
      storedDisplayedBookingAt || toApiLocalDateTime(appointmentDate, appointmentTime);
    if (!storedDisplayedBookingAt) {
      writeStored('displayed-at', bookingFingerprint, displayedBookingAt);
    }
    const created = [];
    const orderFingerprints = [];
    let linkedBillIds = [];
    let collectedThisAttempt = 0;
    let bookingDueForAttempt = 0;
    let receiptUnavailable = false;
    const paymentReceiptNumbers = [];
    try {
      let baselineTotals = {};
      if (paymentChoice === 'PAY_NOW' && total > 0) {
        baselineTotals = readStored('baseline', bookingFingerprint);
        if (!baselineTotals) {
          const previousBills = await fetchPatientBills(patient.id);
          baselineTotals = Object.fromEntries(
            previousBills.map((bill) => [bill.id, amountFromBill(bill, 'grandTotal')])
          );
          writeStored('baseline', bookingFingerprint, baselineTotals);
        }
      }

      const requests = isActiveLab
        ? [
            {
              payload: {
                patientId: patient.id,
                opdVisitId: contextOpdVisit || null,
                admissionId: contextAdmission || null,
                orderedBy: orderingDoctorId || null,
                displayedBookingAt,
                items: selectedServices.map((service) => ({ labTestMasterId: service.id })),
              },
            },
          ]
        : selectedServices.map((service) => ({
            payload: {
              patientId: patient.id,
              opdVisitId: contextOpdVisit || null,
              admissionId: contextAdmission || null,
              displayedBookingAt,
              procedureId: service.id,
              orderedBy: orderingDoctorId || null,
            },
          }));

      for (const request of requests) {
        const fingerprint = JSON.stringify([activeType, request.payload]);
        orderFingerprints.push(fingerprint);
        const legacyRadiologyPayload = activeType === 'RADIOLOGY'
          ? Object.fromEntries(
              Object.entries(request.payload).filter(([key]) => key !== 'orderedBy')
            )
          : null;
        const legacyRadiologyFingerprint = legacyRadiologyPayload
          ? JSON.stringify([activeType, legacyRadiologyPayload])
          : null;
        const legacyRadiologyOrder = legacyRadiologyFingerprint
          ? readStored('order', legacyRadiologyFingerprint)
          : null;
        const existingOrder = storedOrder(fingerprint) || legacyRadiologyOrder?.order || null;
        if (existingOrder) {
          if (legacyRadiologyOrder?.order === existingOrder) {
            orderFingerprints.push(legacyRadiologyFingerprint);
          }
          created.push(existingOrder);
          continue;
        }
        if (legacyRadiologyOrder?.key) {
          const order = await createRadiologyOrder(
            legacyRadiologyPayload,
            legacyRadiologyOrder.key
          );
          rememberCreatedOrder(legacyRadiologyFingerprint, legacyRadiologyOrder.key, order);
          orderFingerprints.push(legacyRadiologyFingerprint);
          created.push(order);
          continue;
        }
        const key = keyFor(orderKeys, fingerprint, 'order');
        const order = isActiveLab
          ? await createLaboratoryOrder(request.payload, key)
          : await createRadiologyOrder(request.payload, key);
        rememberCreatedOrder(fingerprint, key, order);
        created.push(order);
      }

      setOrders(created);
      linkedBillIds = [...new Set(created.map((order) => order.patientBillId).filter(Boolean))];
      if (!linkedBillIds.length) {
        throw new Error(
          'Service orders were created, but no invoice was linked. Refresh billing and verify before retrying.'
        );
      }
      let targetBills = await Promise.all(linkedBillIds.map((id) => fetchPatientBill(id)));
      if (
        targetBills.some(
          (bill, index) =>
            !bill ||
            bill.id !== linkedBillIds[index] ||
            bill.patientId !== patient.id ||
            bill.branchId !== branch.branchId ||
            bill.status !== 'ISSUED'
        )
      ) {
        throw new Error('The linked issued invoice could not be verified.');
      }
      let invoiceTotal = targetBills.reduce((sum, bill) => sum + amountFromBill(bill, 'grandTotal'), 0);
      let available = targetBills.reduce(
        (sum, bill) => sum + amountFromBill(bill, 'outstandingAmount'),
        0
      );
      let bookingDue = targetBills.reduce(
        (sum, bill) =>
          sum + Math.max(0, amountFromBill(bill, 'grandTotal') - (baselineTotals[bill.id] || 0)),
        0
      );
      bookingDueForAttempt = bookingDue;
      setInvoiceSummary({
        invoiceTotal,
        amountReceived: 0,
        outstandingAmount: available,
        bookingDue: Math.min(bookingDue, available),
      });

      let noPaymentDue = false;
      if (paymentChoice === 'PAY_NOW' && total > 0) {
        if (available <= 0 || bookingDue <= 0) {
          noPaymentDue = true;
        } else {
          const maxForBooking = Math.min(bookingDue, available);
          bookingDueForAttempt = maxForBooking;
          const requestedAmount = amountEdited ? Number(amountReceived) : maxForBooking;
          if (!Number.isFinite(requestedAmount) || requestedAmount <= 0 || requestedAmount > maxForBooking) {
            throw new Error(
              `The linked invoice has ${money(maxForBooking)} due for this booking. Adjust the payment amount.`
            );
          }
          setAmountReceived(String(requestedAmount));
          setAmountEdited(true);

          const pendingPlan = readStored('payment-plan', bookingFingerprint);
          if (
            pendingPlan &&
            (pendingPlan.paymentMethodId !== paymentMethodId ||
              Number(pendingPlan.amount) !== requestedAmount)
          ) {
            setPaymentMethodId(pendingPlan.paymentMethodId);
            setAmountReceived(String(pendingPlan.amount));
            throw new Error(
              'A previous payment attempt is unresolved. The original amount and method were restored; review and retry to avoid a duplicate payment.'
            );
          }

          let plan = pendingPlan?.plan;
          if (!plan) {
            let remaining = requestedAmount;
            plan = {};
            targetBills.forEach((bill) => {
              const chargeDue = Math.max(
                0,
                amountFromBill(bill, 'grandTotal') - (baselineTotals[bill.id] || 0)
              );
              const amount = Math.min(
                amountFromBill(bill, 'outstandingAmount'),
                chargeDue,
                remaining
              );
              if (amount > 0) plan[bill.id] = amount;
              remaining -= amount;
            });
            writeStored('payment-plan', bookingFingerprint, {
              paymentMethodId,
              amount: requestedAmount,
              plan,
            });
          }

          for (const bill of targetBills) {
            const amount = plan[bill.id] || 0;
            if (!amount) continue;
            const payment = await recordPatientPayment(
              bill.id,
              {
                paymentMethodId,
                amount,
                currencyCode: 'INR',
                referenceNumber: null,
              },
              keyFor(
                paymentKeys,
                JSON.stringify(['PAYMENT', bookingFingerprint, bill.id]),
                'payment'
              )
            );
            if (
              !payment?.id ||
              !['SUCCESS', 'COMPLETED'].includes(String(payment.status).toUpperCase()) ||
              payment.patientBillId !== bill.id
            ) {
              throw new Error('Payment could not be confirmed. Verify payment history before retrying.');
            }
            collectedThisAttempt += Number(payment.amount ?? amount);
            try {
              const receipt = await fetchPatientReceiptByPayment(payment.id);
              if (receipt?.receiptNumber) paymentReceiptNumbers.push(receipt.receiptNumber);
              else receiptUnavailable = true;
            } catch {
              receiptUnavailable = true;
            }
          }

          targetBills = await Promise.all(linkedBillIds.map((id) => fetchPatientBill(id)));
          if (targetBills.some((bill, index) => !bill || bill.id !== linkedBillIds[index])) {
            throw new Error('The updated invoice balance could not be verified.');
          }
          invoiceTotal = targetBills.reduce(
            (sum, bill) => sum + amountFromBill(bill, 'grandTotal'),
            0
          );
          available = targetBills.reduce(
            (sum, bill) => sum + amountFromBill(bill, 'outstandingAmount'),
            0
          );
        }
      }

      setInvoiceSummary({
        invoiceTotal,
        amountReceived: collectedThisAttempt,
        outstandingAmount: available,
        bookingDue: Math.min(bookingDue, available + collectedThisAttempt),
      });
      setReceiptDetails({
        tokenNumbers: created.map((order) => order.tokenNumber || order.orderNumber || order.accessionNumber)
          .filter(Boolean),
        invoiceReferences: targetBills.map((bill) => bill.billNumber).filter(Boolean),
        paymentReceiptNumbers,
        paymentStatus: paymentStatusForBills(targetBills),
      });
      await onBooked?.({ type: activeType, patient, orders: created, billIds: linkedBillIds });

      if (paymentChoice === 'PAY_NOW' && total > 0 && !noPaymentDue) {
        orderFingerprints.forEach((fingerprint) => clearStored('order', fingerprint));
        clearStored('displayed-at', bookingFingerprint);
        clearStored('baseline', bookingFingerprint);
        clearStored('payment-plan', bookingFingerprint);
        linkedBillIds.forEach((billId) =>
          clearStored('payment', JSON.stringify(['PAYMENT', bookingFingerprint, billId]))
        );
        orderKeys.current.clear();
        paymentKeys.current.clear();
      } else if (!readStored('payment-plan', bookingFingerprint)) {
        orderFingerprints.forEach((fingerprint) => clearStored('order', fingerprint));
        clearStored('displayed-at', bookingFingerprint);
        clearStored('baseline', bookingFingerprint);
        orderKeys.current.clear();
      }

      const successMessage =
        paymentChoice === 'PAY_NOW' && total > 0
          ? noPaymentDue
            ? 'Booking completed. No payment was due for these linked invoices.'
            : receiptUnavailable
              ? 'Payment was recorded, but the receipt reference could not be loaded. Check payment history.'
              : available > 0
                ? `Booking completed. Partial payment recorded; ${money(available)} remains outstanding.`
                : 'Booking and payment completed. Receipts are available in billing.'
          : 'Booking completed. The issued invoice remains due for later payment.';
      setSuccess(successMessage);
      setFinished(true);
      onToast?.(successMessage);
    } catch (failure) {
      const partialMessage =
        activeType === 'RADIOLOGY' && created.length < selectedServices.length
          ? ` ${created.length} procedure(s) were booked; retry will continue with procedures not yet completed.`
          : '';
      setError(`${failure.message || 'The service booking could not be completed.'}${partialMessage}`);
      if (created.length) {
        setOrders(created);
        linkedBillIds = [...new Set(created.map((order) => order.patientBillId).filter(Boolean))];
        if (linkedBillIds.length) {
          try {
            const refreshedBills = await Promise.all(
              linkedBillIds.map((id) => fetchPatientBill(id))
            );
            const invoiceTotal = refreshedBills.reduce(
              (sum, bill) => sum + amountFromBill(bill, 'grandTotal'),
              0
            );
            const outstandingAmount = refreshedBills.reduce(
              (sum, bill) => sum + amountFromBill(bill, 'outstandingAmount'),
              0
            );
            setInvoiceSummary({
              invoiceTotal,
              amountReceived: collectedThisAttempt,
              outstandingAmount,
              bookingDue: Math.min(bookingDueForAttempt, outstandingAmount + collectedThisAttempt),
            });
          } catch (refreshFailure) {
            setError(
              `${failure.message || 'The service booking could not be completed.'}${partialMessage} Invoice balance refresh failed: ${refreshFailure.message || 'Please refresh billing.'}`
            );
          }
        }
        try {
          await onBooked?.({
            type: activeType,
            patient,
            orders: created,
            billIds: linkedBillIds,
            collectPayment: false,
          });
        } catch (refreshFailure) {
          setError(
            `${failure.message || 'The service booking could not be completed.'}${partialMessage} Billing refresh failed: ${refreshFailure.message || 'Please refresh billing.'}`
          );
        }
      }
    } finally {
      setSubmitting(false);
      inFlight.current = false;
    }
  }

  return (
    <Dialog
      open={open}
      onClose={() => {
        if (!submitting) onClose?.();
      }}
      className="service-booking-dialog"
      aria-labelledby="patient-service-booking-title"
    >
      <form onSubmit={submit}>
        {/* MODAL HEADER */}
        <header className="booking-modal-header">
          <div className="booking-modal-title-wrap">
            <span className="booking-modal-icon">
              <BookingIcon size={18} aria-hidden="true" />
            </span>
                <div>
              <h2 id="patient-service-booking-title">{title}</h2>
            </div>
          </div>

          <button
            type="button"
            className="booking-modal-close"
            aria-label="Close"
            disabled={submitting}
            onClick={onClose}
          >
            <X size={17} aria-hidden="true" />
          </button>
        </header>

        {/* MODAL BODY */}
        <DialogContent className="service-booking-content">
          {catalogError && <Alert severity="error">{catalogError}</Alert>}
          {admissionError && <Alert severity="error">{admissionError}</Alert>}
          {opdVisitError && <Alert severity="error">{opdVisitError}</Alert>}
          {doctorOptionsError && <Alert severity="error">{doctorOptionsError}</Alert>}
          {error && (
            <Alert severity="error" role="alert">
              {error}
            </Alert>
          )}
          {success && <Alert severity="success">{success}</Alert>}
          {receiptDetails && (
            <section className="service-booking-receipt" aria-label="Booking receipt">
              <h3>Booking receipt</h3>
              <p>
                Token number{receiptDetails.tokenNumbers.length === 1 ? '' : 's'}:{' '}
                <strong>{receiptDetails.tokenNumbers.join(', ') || '—'}</strong>
              </p>
              <p>
                Invoice reference{receiptDetails.invoiceReferences.length === 1 ? '' : 's'}:{' '}
                <strong>{receiptDetails.invoiceReferences.join(', ') || '—'}</strong>
              </p>
              <p>
                Payment status:{' '}
                <strong>{receiptDetails.paymentStatus}</strong>
              </p>
              {receiptDetails.paymentReceiptNumbers.length > 0 && (
                <p>
                  Payment receipt reference{receiptDetails.paymentReceiptNumbers.length === 1 ? '' : 's'}:{' '}
                  <strong>{receiptDetails.paymentReceiptNumbers.join(', ')}</strong>
                </p>
              )}
              {isActiveLab && <p>Present this token at the laboratory sample collection desk.</p>}
            </section>
          )}
          {orders.length > 0 && (
            <p className="service-booking-muted">
              Order reference{orders.length === 1 ? '' : 's'}:{' '}
              <strong>
                {orders
                  .map((order) => order.orderNumber || order.accessionNumber)
                  .filter(Boolean)
                  .join(', ')}
              </strong>
            </p>
          )}

          {/* STEP 01: BOOKING DETAILS */}
          <section className="booking-step-card" aria-label="Booking details">
            <div className="booking-step-head">
              <div className="booking-step-left">
                 <div>
                  <h3>Booking details</h3>
                  <p>Patient and appointment information</p>
                </div>
              </div>
              <span className={`booking-status-pill ${finished ? 'is-done' : ''}`}>
                <span className="booking-status-dot" />
                {finished ? 'Booked' : 'Draft'}
              </span>
            </div>

            <div className="booking-meta-grid">
              <div className="booking-field-group service-booking-search-wrapper">
                <label htmlFor="service-booking-patient-search">Search patient</label>
                <div className="booking-input-shell">
                  <Search size={16} className="booking-input-icon" />
                  <input
                    id="service-booking-patient-search"
                    aria-label="Search patient by name, UHID or mobile"
                    value={patient ? patientName(patient) : query}
                    placeholder="Patient name, UHID, or mobile"
                    disabled={submitting}
                    onChange={(event) => {
                      if (patient) {
                        resetPatientBoundState();
                        setPatient(null);
                      }
                      setQuery(event.target.value);
                    }}
                  />
                  {searching && <CircularProgress size={16} aria-label="Searching patients" />}
                  {(patient || query) && !submitting && (
                    <button
                      type="button"
                      className="booking-clear-btn"
                      aria-label="Clear patient"
                      onClick={clearPatient}
                    >
                      <X size={15} />
                    </button>
                  )}
                </div>

                {!searching && patientResults.length > 0 && (
                  <div
                    className="service-booking-patient-results"
                    role="listbox"
                    aria-label="Patient search results"
                  >
                    {patientResults.map((item) => (
                      <button
                        type="button"
                        role="option"
                        key={item.id}
                        onClick={() => choosePatient(item)}
                      >
                        <strong>{patientName(item)}</strong>
                        <span>{item.uhid || 'No UHID'}</span>
                      </button>
                    ))}
                  </div>
                )}
              </div>
            </div>

            
              <div className="booking-selected-meta-grid">
                <div className="booking-field-group">
                  <label htmlFor="service-booking-patient-name">
                    Patient Name <span className="booking-autofilled">Auto-filled</span>
                  </label>
                  <div className="booking-input-shell">
                    <input
                      id="service-booking-patient-name"
                      aria-label="Patient Name (Auto-filled)"
                      value={patientName ? patientName(patient) : ''}
                      readOnly
                    />
                  </div>
                </div>

                <div className="booking-field-group">
                  <label htmlFor="service-booking-date">Current date</label>
                  <div className="booking-input-shell">
                    <Calendar size={16} className="booking-input-icon" />
                    <input
                      id="service-booking-date"
                      aria-label="Current date"
                      value={appointmentDate}
                      readOnly
                    />
                  </div>
                </div>

                <div className="booking-field-group">
                  <label htmlFor="service-booking-time">Current time</label>
                  <div className="booking-input-shell">
                    <Clock size={16} className="booking-input-icon" />
                    <input
                      id="service-booking-time"
                      aria-label="Current time"
                      value={appointmentTime}
                      readOnly
                    />
                  </div>
                </div>
              </div>

            <div className="booking-ordering-doctor-field">
              <TextField
                select
                fullWidth
                size="small"
                label="Referring / Ordering Doctor"
                value={orderingDoctorId}
                disabled={submitting || doctorOptionsLoading || !patient}
                onChange={(event) => {
                  setOrderingDoctorId(event.target.value);
                  setOrderingDoctorTouched(true);
                }}
                helperText={
                  doctorOptionsLoading
                    ? 'Loading active doctors for this branch…'
                    : doctorOptions.length
                      ? 'Optional; defaults to the patient’s latest active doctor when available.'
                      : 'No active branch doctors are available.'
                }
              >
                <MenuItem value="">No doctor selected</MenuItem>
                {doctorOptions.map((doctor) => {
                  const doctorName = [
                    doctor.firstName,
                    doctor.middleName,
                    doctor.lastName,
                  ].filter(Boolean).join(' ');
                  const duplicateKey = doctorName.trim().toLowerCase();
                  const disambiguator = duplicateDoctorNames.has(duplicateKey)
                    ? ` · ${doctor.qualification ? `${doctor.qualification} · ` : ''}ID ${doctor.doctorId}`
                    : '';
                  return (
                    <MenuItem key={doctor.doctorId} value={doctor.doctorId}>
                      {`Dr. ${doctorName}${disambiguator}`}
                    </MenuItem>
                  );
                })}
              </TextField>
            </div>

            <p className="service-booking-muted">
                Orders are placed immediately.
                {' '}The displayed date and time are saved with the order.
                {' '}These fields do not schedule a service.
            </p>
           
            {!searching && query.trim().length >= 2 && patientResults.length === 0 && !error && (
              <p className="service-booking-muted">No matching patients found.</p>
            )}

            {patient && patientAdmissions.length > 1 && (
              <TextField
                select
                size="small"
                label="Active IPD admission"
                value={admissionId}
                onChange={(event) => setAdmissionId(event.target.value)}
                required
              >
                {patientAdmissions.map((admission) => (
                  <MenuItem value={admission.id} key={admission.id}>
                    {admission.admissionNumber || admission.id}
                  </MenuItem>
                ))}
              </TextField>
            )}

            {patient && patientAdmissions.length === 0 && opdVisits.length > 1 && (
              <TextField
                select
                size="small"
                label="Active OPD visit"
                value={opdVisitId}
                onChange={(event) => setOpdVisitId(event.target.value)}
                required
              >
                {opdVisits.map((visit) => (
                  <MenuItem value={visit.id} key={visit.id}>
                    {visit.visitNumber || visit.id} · {visit.status}
                  </MenuItem>
                ))}
              </TextField>
            )}
          </section>

          {/* STEP 02: SELECT SERVICES */}
          <section
            className="booking-step-card"
            aria-label={isActiveLab ? 'Laboratory services' : 'Radiology services'}
          >
            <div className="booking-step-head">
              <div className="booking-step-left">
                 <div>
                  <h3>Select services</h3>
                  <p>
                    {isActiveLab
                      ? 'Choose one or more tests for this booking'
                      : 'Choose one or more procedures for this booking'}
                  </p>
                </div>
              </div>

              <div className="booking-type-switch">
                <BookingIcon size={15} />
                <select
                  aria-label="Service category type"
                  value={activeType}
                  disabled={submitting || finished}
                  onChange={(e) => setActiveType(e.target.value)}
                >
                  <option value="LAB">Laboratory</option>
                  <option value="RADIOLOGY">Radiology</option>
                </select>
                <ChevronDown size={15} className="booking-select-chevron" />
              </div>
            </div>

            <div className="booking-split-grid">
              {/* LEFT: CATALOG */}
              <div className="booking-catalog-card">
                <div className="booking-catalog-toolbar">
                  <div className="booking-input-shell booking-catalog-search">
                    <Search size={16} className="booking-input-icon" />
                    <input
                      value={serviceQuery}
                      placeholder={
                        isActiveLab
                          ? 'Search tests or categories'
                          : 'Search procedures or modalities'
                      }
                      onChange={(e) => setServiceQuery(e.target.value)}
                    />
                  </div>

                  <div className="booking-filter-shell">
                    <select
                      aria-label="Filter services"
                      value={categoryFilter}
                      onChange={(e) => setCategoryFilter(e.target.value)}
                    >
                      {categories.map((cat) => (
                        <option key={cat} value={cat}>
                          {cat === 'ALL' ? 'All services' : cat}
                        </option>
                      ))}
                    </select>
                    <ChevronDown size={15} className="booking-select-chevron" />
                  </div>
                </div>

                <div className="booking-catalog-meta">
                  <span>{isActiveLab ? 'AVAILABLE TESTS' : 'AVAILABLE PROCEDURES'}</span>
                  <span>
                    {filteredServices.length}{' '}
                    {isActiveLab
                      ? filteredServices.length === 1
                        ? 'test'
                        : 'tests'
                      : filteredServices.length === 1
                        ? 'procedure'
                        : 'procedures'}
                  </span>
                </div>

                <div className="booking-catalog-list">
                  {loading && (
                    <div className="service-booking-loading">
                      <CircularProgress size={20} /> Loading configured prices…
                    </div>
                  )}

                  {!loading && !catalogError && filteredServices.length === 0 && (
                    <p className="service-booking-empty-text">
                      No active, priced services are available for this branch.
                    </p>
                  )}

                  {!loading &&
                    filteredServices.map((service) => {
                      const checked = selectedIds.includes(service.id);
                      const disabled = submitting || !patient;
                      const subMeta = isActiveLab
                        ? [service.code, service.sampleType, service.turnaroundTime || '1 day']
                            .filter(Boolean)
                            .join(' · ')
                        : [service.code, service.bodyPart].filter(Boolean).join(' · ');
                      const categoryLabel = isActiveLab
                        ? service.category || 'General'
                        : service.modality || 'Imaging';

                      return (
                        <label
                          key={service.id}
                          className={`booking-service-row ${checked ? 'is-selected' : ''} ${
                            disabled ? 'is-disabled' : ''
                          }`}
                        >
                          <Checkbox
                            checked={checked}
                            disabled={disabled}
                            onChange={() => toggleService(service.id)}
                            inputProps={{ 'aria-label': `Select ${service.name}` }}
                            sx={{
                              color: '#cbd5d3',
                              '&.Mui-checked': { color: '#176f65' },
                            }}
                          />
                          <div className="booking-service-main">
                            <div style={{ fontWeight: 'revert-layer', marginBottom: '4px' ,size: '14px'}}>{service.name}</div>
                            <small>{subMeta} - {categoryLabel}</small>
                          </div>
                           <strong className="booking-service-price">{money(service.price)}</strong>
                        </label>
                      );
                    })}
                </div>

                <div className="booking-catalog-footer">
                  <CheckCircle2 size={14} />
                  <span>Prices shown are for the current branch</span>
                </div>
              </div>

              {/* RIGHT: BOOKING SUMMARY */}
              <aside className="booking-summary-card" aria-label="Booking summary">
                <div className="booking-summary-head">
                  <div>
                    <div style={{ fontFamily:'revert-layer'}}>Booking summary</div>
                    <p>Review selected services</p>
                  </div>
                  <span className="booking-summary-badge">{selectedServices.length}</span>
                </div>

                <div className="booking-summary-items">
                  {selectedServices.length === 0 ? (
                    <p className="booking-summary-empty">No services selected yet.</p>
                  ) : (
                    selectedServices.map((service) => (
                      <div key={service.id} className="booking-summary-item">
                        <div className="booking-summary-item-left">
                          <div style={{ fontWeight: 'revert-layer', marginBottom: '4px' ,size: '14px'}}>{service.name}</div>
                          <small>
                            {isActiveLab
                              ? service.category || 'Laboratory'
                              : service.modality || 'Radiology'}
                          </small>
                        </div>
                        <div className="booking-summary-item-right">
                          <span>{money(service.price)}</span>
                          <button
                            type="button"
                            aria-label={`Remove ${service.name}`}
                            disabled={submitting || finished}
                            onClick={() => toggleService(service.id)}
                          >
                            <Trash2 size={15} />
                          </button>
                        </div>
                      </div>
                    ))
                  )}
                </div>

                <div className="booking-summary-total" aria-label="Booking total">
                  <div>Total amount</div>
                  <div>{money(total)}</div>
                  <span className="sr-only">{selectedServices.length} services selected</span>
                </div>

                <div className="booking-payment-block">
                  <RadioGroup
                    row
                    aria-label="Payment preference"
                    className="booking-payment-choices"
                    value={paymentChoice}
                    onChange={(event) => choosePayment(event.target.value)}
                  >
                    <FormControlLabel
                      value="PAY_LATER"
                      control={<Radio size="small" />}
                      label="Pay Later"
                      disabled={submitting}
                    />
                    <FormControlLabel
                      value="PAY_NOW"
                      control={<Radio size="small" />}
                      label="Pay Now"
                      disabled={submitting}
                    />
                  </RadioGroup>

                  {paymentChoice === 'PAY_NOW' && total > 0 && (
                    <div className="booking-payment-inputs">
                      <div className="booking-pay-field">
                        <label htmlFor="booking-payment-method">Payment method</label>
                        <TextField
                          select
                          size="small"
                          id="booking-payment-method"
                          aria-label="Payment method"
                          value={paymentMethodId}
                          disabled={paymentMethodsLoading || submitting}
                          onChange={(e) => setPaymentMethodId(e.target.value)}
                          SelectProps={{ displayEmpty: true }}
                        >
                          <MenuItem value="">Select method</MenuItem>
                          {paymentMethods.map((method) => (
                            <MenuItem key={method.id} value={method.id}>
                              {method.name || method.code}
                            </MenuItem>
                          ))}
                        </TextField>
                      </div>

                      <div className="booking-pay-field">
                        <label htmlFor="booking-amount-collect">Amount to collect</label>
                        <div className="booking-currency-input">
                          <span>₹</span>
                          <input
                            id="booking-amount-collect"
                            aria-label="Amount received now"
                            type="number"
                            min={0.0001}
                            step={0.0001}
                            value={amountReceived}
                            disabled={submitting}
                            onChange={(e) => {
                              setAmountReceived(e.target.value);
                              setAmountEdited(true);
                            }}
                          />
                        </div>
                      </div>

                      <p className="booking-pay-hint">
                        The issued invoice determines the final amount. You may collect a partial payment.
                      </p>

                      {invoiceSummary && (
                        <Alert severity="info" aria-label="Issued invoice summary">
                          <div>Invoice total: {money(invoiceSummary.invoiceTotal)}</div>
                          <div>Amount received now: {money(invoiceSummary.amountReceived)}</div>
                          <div>
                            Remaining outstanding: {money(invoiceSummary.outstandingAmount)}
                          </div>
                        </Alert>
                      )}
                      {paymentMethodsError && <Alert severity="error">{paymentMethodsError}</Alert>}
                      {paymentMethodsLoaded && !paymentMethods.length && (
                        <Alert severity="error">No active payment methods are configured.</Alert>
                      )}
                    </div>
                  )}
                </div>
              </aside>
            </div>
          </section>
        </DialogContent>

        {/* MODAL FOOTER */}
        <DialogActions className="booking-footer-bar">
          <div className="booking-footer-left">
            
            <span>·</span>
            <span className="booking-secure-text">
              <ShieldCheck size={14} /> Secure booking
            </span>
          </div>

          <div className="booking-footer-right">
            {finished ? (
              <Button variant="contained" onClick={onClose}>
                Done
              </Button>
            ) : (
              <>
                <button
                  type="button"
                  className="booking-clear-selection-btn"
                  disabled={submitting || selectedIds.length === 0}
                  onClick={clearSelection}
                >
                  Clear selection
                </button>
                <button type="submit" className="booking-confirm-btn" disabled={!canConfirm}>
                  <span>
                    {submitting
                      ? 'Booking…'
                      : paymentChoice === 'PAY_NOW' && total > 0
                        ? 'Confirm booking & Pay Now'
                        : 'Confirm booking'}
                  </span>
                  <ArrowRight size={16} />
                </button>
              </>
            )}
          </div>
        </DialogActions>
      </form>
    </Dialog>
  );
}