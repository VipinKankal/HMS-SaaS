import '../styles/AppointmentManagement.css';

import { useRef, useMemo, Fragment, useState, useEffect } from 'react';
import { X, Plus, Check, Clock3, Search, AlertCircle, CalendarDays } from 'lucide-react';

import RefundReceiptPreview from '../components/RefundReceiptPreview';
import { formatBookingDateTime } from '../services/appointmentMappers';
import PaymentReceiptPreview from '../components/PaymentReceiptPreview';
import { fetchPaymentMethods } from '../../billing/services/billingApi';
import { hasSessionPermission } from '../../../../../services/sessionManager';
import PopupFilterMenu from '../../../../../components/common/PopupFilterMenu';
import PaymentCollectionReceiptPreview from '../components/PaymentCollectionReceiptPreview';
import {
  cancelAppointment,
  checkInAppointment,
  confirmAppointment,
  fetchRefundMethods,
  fetchAppointmentList,
  requestPatientRefund,
  approvePatientRefund,
  processPatientRefund,
  fetchPatientReceiptPdf,
  fetchAppointmentDetails,
  collectAppointmentPayment,
  fetchPatientRefundReceipt,
  fetchPatientRefundReceiptPdf,
  fetchPatientCollectionReceipt,
  fetchPatientReceiptForPayment,
  collectMixedAppointmentPayment,
  fetchAppointmentBookingContext,
  fetchAppointmentPaymentHistory,
  fetchPatientCollectionReceiptPdf,
} from '../services/appointmentApi';

function normalizePaymentMethodCode(method) {
  return String(method?.code ?? method?.name ?? '')
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9]+/g, '_')
    .replace(/^_|_$/g, '');
}

function formatCurrency(value, currency = 'INR') {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(Number(value) || 0);
}

function formatOptionalCurrency(value, currency = 'INR') {
  return value == null ? '—' : formatCurrency(value, currency);
}

function createIdempotencyKey() {
  return globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`;
}

function createMixedPaymentEntry() {
  return {
    id: createIdempotencyKey(),
    paymentMethodId: '',
    amount: '',
    referenceNumber: '',
  };
}

function parseMoneyUnits(value) {
  const match = /^(\d+)(?:\.(\d{1,4}))?$/.exec(String(value ?? '').trim());
  if (!match) return null;
  return BigInt(match[1]) * 10000n + BigInt((match[2] || '').padEnd(4, '0') || '0');
}

function hasPositiveAmount(value) {
  const units = parseMoneyUnits(value);
  return units !== null && units > 0n;
}

function formatTime(value, timezone) {
  if (!value) return '—';
  return new Intl.DateTimeFormat('en-IN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
    ...(timezone ? { timeZone: timezone } : {}),
  }).format(new Date(value));
}

function canCheckIn(status) {
  return ['BOOKED', 'SCHEDULED', 'CONFIRMED'].includes(String(status).toUpperCase());
}

function canCancel(status) {
  return ['BOOKED', 'SCHEDULED', 'CONFIRMED', 'CHECKED_IN', 'WAITING'].includes(
    String(status).toUpperCase()
  );
}

function savePdf({ blob, fileName }) {
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = fileName;
  anchor.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function AppointmentManagement({ onBook, onToast }) {
  const [appointments, setAppointments] = useState([]);
  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [submittingId, setSubmittingId] = useState('');
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);
  const [timezone, setTimezone] = useState('');
  const [selectedAppointment, setSelectedAppointment] = useState(null);
  const [paymentHistory, setPaymentHistory] = useState([]);
  const [paymentMethods, setPaymentMethods] = useState([]);
  const [refundMethods, setRefundMethods] = useState([]);
  const [paymentMethodId, setPaymentMethodId] = useState('');
  const [paymentAmount, setPaymentAmount] = useState('');
  const [paymentReference, setPaymentReference] = useState('');
  const [collectionMode, setCollectionMode] = useState('SINGLE');
  const [mixedPaymentEntries, setMixedPaymentEntries] = useState(() => [createMixedPaymentEntry()]);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [paymentSubmitting, setPaymentSubmitting] = useState(false);
  const [detailsError, setDetailsError] = useState('');
  const [refundDraft, setRefundDraft] = useState(null);
  const [refundSubmitting, setRefundSubmitting] = useState(false);
  const [refundActionSubmitting, setRefundActionSubmitting] = useState('');
  const [refundExecutionDraft, setRefundExecutionDraft] = useState(null);
  const [refundReceipt, setRefundReceipt] = useState(null);
  const [refundReceiptLoading, setRefundReceiptLoading] = useState(false);
  const [refundReceiptPdfUrl, setRefundReceiptPdfUrl] = useState('');
  const [paymentReceipt, setPaymentReceipt] = useState(null);
  const [paymentReceiptPdfUrl, setPaymentReceiptPdfUrl] = useState('');
  const [paymentReceiptLoading, setPaymentReceiptLoading] = useState(false);
  const [paymentCollectionReceipt, setPaymentCollectionReceipt] = useState(null);
  const [paymentCollectionReceiptPdfUrl, setPaymentCollectionReceiptPdfUrl] = useState('');
  const detailsRequest = useRef(0);
  const paymentAttempt = useRef(null);
  const refundAttempt = useRef(null);
  const canViewRefunds = hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_VIEW');
  const canViewPayments = hasSessionPermission('RECEPTIONIST', 'PATIENT_PAYMENT_VIEW');
  const canRequestRefunds = hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_REQUEST');
  const canApproveRefunds = hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_APPROVE');
  const canProcessRefunds = hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_PROCESS');
  const selectedPaymentMethod = paymentMethods.find((method) => method.id === paymentMethodId);
  const outstandingBalance = Number(
    selectedAppointment?.outstandingBalance ?? selectedAppointment?.outstandingAmount
  ) || 0;
  const mixedCollectionAmount = mixedPaymentEntries.reduce(
    (totalCents, entry) => totalCents + Math.round((Number(entry.amount) || 0) * 100),
    0
  ) / 100;

  useEffect(() => () => {
    if (paymentReceiptPdfUrl) URL.revokeObjectURL(paymentReceiptPdfUrl);
  }, [paymentReceiptPdfUrl]);

  useEffect(() => () => {
    if (paymentCollectionReceiptPdfUrl) URL.revokeObjectURL(paymentCollectionReceiptPdfUrl);
  }, [paymentCollectionReceiptPdfUrl]);

  useEffect(() => () => {
    if (refundReceiptPdfUrl) URL.revokeObjectURL(refundReceiptPdfUrl);
  }, [refundReceiptPdfUrl]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    Promise.allSettled([fetchAppointmentList({ size: 100 }), fetchAppointmentBookingContext()])
      .then(([appointmentsResult, contextResult]) => {
        if (!active) return;
        const failures = [];
        if (appointmentsResult.status === 'fulfilled') {
          const page = appointmentsResult.value;
          setAppointments(page?.content ?? page ?? []);
        } else {
          failures.push(appointmentsResult.reason.message || 'Appointments could not be loaded.');
        }
        if (contextResult.status === 'fulfilled') {
          setTimezone(contextResult.value.timezone);
        } else {
          failures.push(contextResult.reason.message || 'Branch timezone could not be loaded.');
        }
        setError(failures.join(' '));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [reloadKey]);

  const filtered = useMemo(() => {
    const term = query.trim().toLowerCase();
    return appointments.filter((appointment) => {
      const matchesQuery = [
        appointment.appointmentNumber,
        appointment.patientName,
        appointment.patientMrn,
        appointment.doctorDisplayName,
        appointment.departmentName,
      ]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
        .includes(term);
      return matchesQuery && (!statusFilter || appointment.status === statusFilter);
    });
  }, [appointments, query, statusFilter]);

  async function performAction(appointment, action) {
    setSubmittingId(appointment.id);
    setError('');
    try {
      if (action === 'confirm') await confirmAppointment(appointment.id);
      if (action === 'check-in') await checkInAppointment(appointment.id);
      if (action === 'cancel') await cancelAppointment(appointment.id);
      onToast?.(`Appointment ${action === 'check-in' ? 'checked in' : action === 'cancel' ? 'cancelled' : 'confirmed'}.`);
      setReloadKey((key) => key + 1);
    } catch (failure) {
      setError(failure.message || `Appointment could not be ${action === 'cancel' ? 'cancelled' : action === 'check-in' ? 'checked in' : 'confirmed'}.`);
    } finally {
      setSubmittingId('');
    }
  }

  async function openAppointmentDetails(appointment) {
    const requestId = detailsRequest.current + 1;
    detailsRequest.current = requestId;
    setSelectedAppointment(appointment);
    setPaymentHistory([]);
    setRefundMethods([]);
    setDetailsError('');
    setDetailsLoading(true);
    paymentAttempt.current = null;
    refundAttempt.current = null;
    setCollectionMode('SINGLE');
    setMixedPaymentEntries([createMixedPaymentEntry()]);
    setRefundDraft(null);
    setRefundExecutionDraft(null);
    setRefundReceipt(null);
    setRefundReceiptPdfUrl('');
    setPaymentReceipt(null);
    setPaymentReceiptPdfUrl('');
    setPaymentCollectionReceipt(null);
    setPaymentCollectionReceiptPdfUrl('');
    try {
      const [details, history, methods] = await Promise.all([
        fetchAppointmentDetails(appointment.id),
        fetchAppointmentPaymentHistory(appointment.id),
        fetchPaymentMethods(),
      ]);
      if (requestId !== detailsRequest.current) return;
      let availableRefundMethods = [];
      let refundMethodsError = '';
      if (canRequestRefunds) {
        try {
          availableRefundMethods = await fetchRefundMethods();
        } catch (failure) {
          refundMethodsError = failure.message || 'Refund methods could not be loaded.';
        }
      }
      if (requestId !== detailsRequest.current) return;
      const supportedMethods = methods.filter((method) =>
        ['CASH', 'UPI', 'CARD', 'BANK_TRANSFER'].includes(normalizePaymentMethodCode(method))
      );
      setSelectedAppointment(details);
      setPaymentHistory(history);
      setPaymentMethods(supportedMethods);
      setRefundMethods(availableRefundMethods.filter((method) =>
        String(method.status ?? 'ACTIVE').toUpperCase() === 'ACTIVE'
      ));
      setPaymentMethodId(supportedMethods[0]?.id ?? '');
      setPaymentAmount(Number(details.outstandingAmount) > 0
        ? String(details.outstandingAmount)
        : '');
      setDetailsError(refundMethodsError);
    } catch (failure) {
      if (requestId === detailsRequest.current) {
        setDetailsError(failure.message || 'Appointment payment details could not be loaded.');
      }
    } finally {
      if (requestId === detailsRequest.current) setDetailsLoading(false);
    }
  }

  function closeAppointmentDetails() {
    detailsRequest.current += 1;
    setSelectedAppointment(null);
    setDetailsError('');
    setPaymentHistory([]);
    paymentAttempt.current = null;
    refundAttempt.current = null;
    setRefundDraft(null);
    setRefundExecutionDraft(null);
    setRefundReceipt(null);
    setRefundReceiptPdfUrl('');
    setPaymentReceipt(null);
    setPaymentReceiptPdfUrl('');
    setPaymentCollectionReceipt(null);
    setPaymentCollectionReceiptPdfUrl('');
  }

  async function submitAppointmentPayment(event) {
    event.preventDefault();
    if (!selectedAppointment?.id || !selectedAppointment.patientBillId || !paymentMethodId) return;
    const amount = Number(paymentAmount);
    if (!Number.isFinite(amount) || amount <= 0) {
      setDetailsError('Enter an amount greater than zero.');
      return;
    }
    const method = paymentMethods.find((item) => item.id === paymentMethodId);
    if (!method) {
      setDetailsError('Select an active consultation payment method.');
      return;
    }
    const methodCode = normalizePaymentMethodCode(method);
    const payload = {
      paymentMethodId,
      amount,
      currencyCode: selectedAppointment.currency || 'INR',
      referenceNumber: methodCode === 'CASH' ? null : paymentReference.trim() || null,
    };
    const fingerprint = JSON.stringify([selectedAppointment.id, payload]);
    if (paymentAttempt.current?.fingerprint !== fingerprint) {
      paymentAttempt.current = { fingerprint, key: createIdempotencyKey() };
    }

    setPaymentSubmitting(true);
    setDetailsError('');
    let paymentRecorded = false;
    try {
      await collectAppointmentPayment(
        selectedAppointment.id,
        payload,
        paymentAttempt.current.key
      );
      paymentRecorded = true;
      paymentAttempt.current = null;
      setPaymentReference('');
      const [details, history] = await Promise.all([
        fetchAppointmentDetails(selectedAppointment.id),
        fetchAppointmentPaymentHistory(selectedAppointment.id),
      ]);
      setSelectedAppointment(details);
      setPaymentHistory(history);
      setPaymentAmount(Number(details.outstandingAmount) > 0
        ? String(details.outstandingAmount)
        : '');
      setReloadKey((key) => key + 1);
      onToast?.('Payment recorded.');
    } catch (failure) {
      setDetailsError(paymentRecorded
        ? `Payment was recorded, but the latest summary could not be refreshed: ${failure.message || 'Refresh failed.'}`
        : failure.message || 'Payment could not be recorded.');
    } finally {
      setPaymentSubmitting(false);
    }
  }

  function updateMixedPaymentEntry(entryId, field, value) {
    const method = field === 'paymentMethodId'
      ? paymentMethods.find((item) => item.id === value)
      : null;
    setMixedPaymentEntries((entries) => entries.map((entry) => (
      entry.id === entryId
        ? {
          ...entry,
          [field]: value,
          ...(method && normalizePaymentMethodCode(method) === 'CASH'
            ? { referenceNumber: '' }
            : {}),
        }
        : entry
    )));
  }

  async function submitMixedAppointmentPayment(event) {
    event.preventDefault();
    if (!selectedAppointment?.id || !selectedAppointment.patientBillId) return;
    if (!mixedPaymentEntries.length) {
      setDetailsError('Add at least one payment entry.');
      return;
    }

    const entries = mixedPaymentEntries.map((entry) => {
      const method = paymentMethods.find((item) => item.id === entry.paymentMethodId);
      const amount = Number(entry.amount);
      if (!method || !Number.isFinite(amount) || amount <= 0) return null;
      const methodCode = normalizePaymentMethodCode(method);
      return {
        paymentMethodId: entry.paymentMethodId,
        amount,
        referenceNumber: methodCode === 'CASH' ? null : entry.referenceNumber.trim() || null,
      };
    });
    if (entries.some((entry) => entry === null)) {
      setDetailsError('Choose an active method and enter a positive amount for every payment entry.');
      return;
    }
    if (mixedCollectionAmount > outstandingBalance) {
      setDetailsError('Combined payment amount cannot exceed the outstanding balance.');
      return;
    }

    const payload = {
      currencyCode: selectedAppointment.currency || 'INR',
      entries,
    };
    const fingerprint = JSON.stringify([selectedAppointment.id, 'MIXED', payload]);
    if (paymentAttempt.current?.fingerprint !== fingerprint) {
      paymentAttempt.current = { fingerprint, key: createIdempotencyKey() };
    }

    setPaymentSubmitting(true);
    setDetailsError('');
    let paymentRecorded = false;
    try {
      await collectMixedAppointmentPayment(
        selectedAppointment.id,
        payload,
        paymentAttempt.current.key
      );
      paymentRecorded = true;
      paymentAttempt.current = null;
      setMixedPaymentEntries([createMixedPaymentEntry()]);
      const [details, history] = await Promise.all([
        fetchAppointmentDetails(selectedAppointment.id),
        fetchAppointmentPaymentHistory(selectedAppointment.id),
      ]);
      setSelectedAppointment(details);
      setPaymentHistory(history);
      setPaymentAmount(Number(details.outstandingAmount) > 0
        ? String(details.outstandingAmount)
        : '');
      setReloadKey((key) => key + 1);
      onToast?.('Mixed payment recorded.');
    } catch (failure) {
      setDetailsError(paymentRecorded
        ? `Payment was recorded, but the latest summary could not be refreshed: ${failure.message || 'Refresh failed.'}`
        : failure.message || 'Mixed payment could not be recorded.');
    } finally {
      setPaymentSubmitting(false);
    }
  }

  function startRefundRequest(payment) {
    setDetailsError('');
    refundAttempt.current = null;
    setRefundReceipt(null);
    setRefundDraft({
      paymentId: payment.paymentId,
      refundMethodId: refundMethods[0]?.id ?? '',
      amount: String(payment.remainingRefundableAmount ?? ''),
      reason: '',
    });
  }

  async function submitRefundRequest(event, payment) {
    event.preventDefault();
    if (!selectedAppointment?.id || !payment?.paymentId || !refundDraft) return;
    const amountUnits = parseMoneyUnits(refundDraft.amount);
    const remainingUnits = parseMoneyUnits(payment.remainingRefundableAmount);
    if (amountUnits === null || amountUnits <= 0n) {
      setDetailsError('Enter a refund amount greater than zero with no more than four decimal places.');
      return;
    }
    if (remainingUnits === null || amountUnits > remainingUnits) {
      setDetailsError('Refund amount cannot exceed the remaining refundable amount for this payment.');
      return;
    }
    const method = refundMethods.find((item) => item.id === refundDraft.refundMethodId);
    if (!method || String(method.status ?? 'ACTIVE').toUpperCase() !== 'ACTIVE') {
      setDetailsError('Select an active refund method.');
      return;
    }

    const payload = {
      patientPaymentId: payment.paymentId,
      refundMethodId: method.id,
      amount: refundDraft.amount.trim(),
      reason: refundDraft.reason.trim() || null,
    };
    const fingerprint = JSON.stringify(payload);
    if (refundAttempt.current?.fingerprint !== fingerprint) {
      refundAttempt.current = { fingerprint, key: createIdempotencyKey() };
    }

    setRefundSubmitting(true);
    setDetailsError('');
    let refundRequested = false;
    try {
      await requestPatientRefund(payload, refundAttempt.current.key);
      refundRequested = true;
      refundAttempt.current = null;
      setRefundDraft(null);
      const [details, history] = await Promise.all([
        fetchAppointmentDetails(selectedAppointment.id),
        fetchAppointmentPaymentHistory(selectedAppointment.id),
      ]);
      setSelectedAppointment(details);
      setPaymentHistory(history);
      setReloadKey((key) => key + 1);
      onToast?.('Refund request submitted for approval.');
    } catch (failure) {
      setDetailsError(refundRequested
        ? `Refund was requested, but the latest history could not be refreshed: ${failure.message || 'Refresh failed.'}`
        : failure.message || 'Refund request could not be submitted.');
    } finally {
      setRefundSubmitting(false);
    }
  }

  async function refreshRefundHistory() {
    const [details, history] = await Promise.all([
      fetchAppointmentDetails(selectedAppointment.id),
      fetchAppointmentPaymentHistory(selectedAppointment.id),
    ]);
    setSelectedAppointment(details);
    setPaymentHistory(history);
    setReloadKey((key) => key + 1);
  }

  async function approveRefund(refundId) {
    setDetailsError('');
    setRefundActionSubmitting(refundId);
    try {
      await approvePatientRefund(refundId);
      await refreshRefundHistory();
      onToast?.('Refund approved.');
    } catch (failure) {
      setDetailsError(failure.message || 'Refund could not be approved.');
    } finally {
      setRefundActionSubmitting('');
    }
  }

  function startRefundExecution(refund) {
    setDetailsError('');
    setRefundExecutionDraft({
      refundId: refund.refundId,
      executionMethod: '',
      executedAmount: String(refund.amount ?? ''),
      executedAt: new Date().toISOString().slice(0, 16),
      executionReference: '',
      executionNotes: '',
    });
  }

  async function submitRefundExecution(event) {
    event.preventDefault();
    if (!refundExecutionDraft) return;
    const method = refundExecutionDraft.executionMethod;
    const amountUnits = parseMoneyUnits(refundExecutionDraft.executedAmount);
    if (!['CASH', 'UPI', 'CARD', 'BANK_TRANSFER'].includes(method)) {
      setDetailsError('Select an execution method.');
      return;
    }
    if (amountUnits === null || amountUnits <= 0n) {
      setDetailsError('Enter a valid executed amount.');
      return;
    }
    if (!refundExecutionDraft.executedAt) {
      setDetailsError('Enter the actual execution date and time.');
      return;
    }

    setDetailsError('');
    setRefundActionSubmitting(refundExecutionDraft.refundId);
    try {
      await processPatientRefund(
        refundExecutionDraft.refundId,
        {
          executionMethod: method,
          executedAmount: refundExecutionDraft.executedAmount.trim(),
          executedAt: new Date(refundExecutionDraft.executedAt).toISOString(),
          executionReference: refundExecutionDraft.executionReference.trim() || null,
          executionNotes: refundExecutionDraft.executionNotes.trim() || null,
        },
        createIdempotencyKey()
      );
      setRefundExecutionDraft(null);
      await refreshRefundHistory();
      onToast?.('Refund processed and receipt issued.');
    } catch (failure) {
      setDetailsError(failure.message || 'Manual refund could not be confirmed.');
    } finally {
      setRefundActionSubmitting('');
    }
  }

  async function showRefundReceipt(refundId) {
    setRefundReceiptLoading(true);
    setDetailsError('');
    try {
      const receipt = await fetchPatientRefundReceipt(refundId);
      const pdf = await fetchPatientRefundReceiptPdf(refundId);
      setRefundReceipt(receipt);
      setRefundReceiptPdfUrl(URL.createObjectURL(pdf.blob));
    } catch (failure) {
      setDetailsError(failure.message || 'Refund receipt could not be loaded.');
    } finally {
      setRefundReceiptLoading(false);
    }
  }

  async function showPaymentReceipt(paymentId) {
    setPaymentReceiptLoading(true);
    setDetailsError('');
    setPaymentCollectionReceipt(null);
    setPaymentCollectionReceiptPdfUrl('');
    try {
      const receipt = await fetchPatientReceiptForPayment(paymentId);
      const pdf = await fetchPatientReceiptPdf(receipt.id);
      setPaymentReceipt(receipt);
      setPaymentReceiptPdfUrl(URL.createObjectURL(pdf.blob));
    } catch (failure) {
      setDetailsError(failure.message || 'Payment receipt could not be loaded.');
    } finally {
      setPaymentReceiptLoading(false);
    }
  }

  async function downloadPaymentReceipt(paymentId) {
    setDetailsError('');
    try {
      const receipt = await fetchPatientReceiptForPayment(paymentId);
      savePdf(await fetchPatientReceiptPdf(receipt.id, { download: true }));
    } catch (failure) {
      setDetailsError(failure.message || 'Payment receipt could not be downloaded.');
    }
  }

  async function showPaymentCollectionReceipt(collectionId) {
    setPaymentReceiptLoading(true);
    setDetailsError('');
    setPaymentReceipt(null);
    setPaymentReceiptPdfUrl('');
    try {
      const receipt = await fetchPatientCollectionReceipt(collectionId);
      const pdf = await fetchPatientCollectionReceiptPdf(collectionId);
      setPaymentCollectionReceipt(receipt);
      setPaymentCollectionReceiptPdfUrl(URL.createObjectURL(pdf.blob));
    } catch (failure) {
      setDetailsError(failure.message || 'Mixed payment collection receipt could not be loaded.');
    } finally {
      setPaymentReceiptLoading(false);
    }
  }

  async function downloadPaymentCollectionReceipt(collectionId) {
    setDetailsError('');
    try {
      savePdf(await fetchPatientCollectionReceiptPdf(collectionId, { download: true }));
    } catch (failure) {
      setDetailsError(failure.message || 'Mixed payment collection receipt could not be downloaded.');
    }
  }

  async function downloadRefundReceipt(refundId) {
    setDetailsError('');
    try {
      savePdf(await fetchPatientRefundReceiptPdf(refundId, { download: true }));
    } catch (failure) {
      setDetailsError(failure.message || 'Refund receipt could not be downloaded.');
    }
  }

  return (
    <section className="appointments-page" aria-labelledby="appointments-title">
      <header className="welcome-row patient-welcome">
        <div>
          <div className="eyebrow">APPOINTMENT MANAGEMENT <span className="live-dot" /> LIVE SCHEDULE</div>
          <h1 id="appointments-title">Appointments</h1>
          <p className="welcome-sub">Review and update hospital appointments.</p>
        </div>
        <button type="button" className="primary-action" onClick={onBook}><Plus size={16} /> Book appointment</button>
      </header>

      <section className="appointment-metrics" aria-label="Appointment counts">
        <article><span className="appointment-metric-icon"><CalendarDays size={17} /></span><div><span>Appointments</span><strong>{appointments.length}</strong></div></article>
        <article><span className="appointment-metric-icon"><Clock3 size={17} /></span><div><span>Scheduled</span><strong>{appointments.filter((row) => canCheckIn(row.status)).length}</strong></div></article>
        <article><span className="appointment-metric-icon"><Check size={17} /></span><div><span>Checked in</span><strong>{appointments.filter((row) => String(row.status).toUpperCase() === 'CHECKED_IN').length}</strong></div></article>
      </section>

      {error && <div className="appointment-error" role="alert"><AlertCircle size={16} />{error}<button type="button" onClick={() => setReloadKey((key) => key + 1)}>Retry</button></div>}
      <section className="appointments-panel">
        <div className="table-controls">
          <label className="search-box"><Search size={15} /><input aria-label="Search appointments" value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search patient, appointment, or doctor" /></label>
          <PopupFilterMenu
            ariaLabel="Appointment status"
            className="appointment-filter-menu"
            label="Status"
            onChange={setStatusFilter}
            options={[
              { value: '', label: 'All statuses' },
              ...[...new Set(appointments.map((row) => row.status).filter(Boolean))].map((status) => ({
                value: status,
                label: status,
              })),
            ]}
            value={statusFilter}
          />
        </div>
        {loading ? <p className="appointment-empty" role="status">Loading appointments…</p> : (
          <div className="appointment-table-wrap"><table className="appointment-table"><thead><tr><th>TIME</th><th>APPOINTMENT</th><th>PATIENT</th><th>DOCTOR</th><th>DEPARTMENT</th><th>STATUS</th><th>ACTIONS</th></tr></thead><tbody>
            {filtered.map((appointment) => (
              <tr key={appointment.id}>
                <td>{formatTime(appointment.scheduledStartAt, timezone)}</td>
                <td>
                  <button
                    type="button"
                    className="appointment-number-link"
                    disabled={submittingId === appointment.id}
                    onClick={() => void openAppointmentDetails(appointment)}
                  >
                    {appointment.appointmentNumber || appointment.id}
                  </button>
                  {appointment.bookedAt && (
                    <small className="appointment-booking-time">
                      Booked {formatBookingDateTime(appointment.bookedAt)}
                    </small>
                  )}
                </td>
                <td>{appointment.patientName || appointment.patientMrn || appointment.patientId}</td>
                <td>{appointment.doctorDisplayName || '—'}</td>
                <td>{appointment.departmentName || '—'}</td>
                <td>
                  {appointment.status || '—'}
                  {appointment.paymentStatus && (
                    <small className="appointment-payment-status">
                      Payment · {appointment.paymentStatus.replaceAll('_', ' ')}
                    </small>
                  )}
                </td>
                <td><div className="appointment-row-actions">
                  {['BOOKED', 'SCHEDULED'].includes(String(appointment.status).toUpperCase()) && <button type="button" disabled={submittingId === appointment.id} onClick={() => void performAction(appointment, 'confirm')}>Confirm</button>}
                  {canCheckIn(appointment.status) && <button type="button" disabled={submittingId === appointment.id} onClick={() => void performAction(appointment, 'check-in')}>Check in</button>}
                  {canCancel(appointment.status) && <button type="button" disabled={submittingId === appointment.id} onClick={() => void performAction(appointment, 'cancel')}>Cancel</button>}
                </div></td>
              </tr>
            ))}
            {!filtered.length && <tr><td colSpan="7" className="appointment-empty">No appointments match this view.</td></tr>}
          </tbody></table></div>
        )}
      </section>
      {selectedAppointment && (
        <div className="appointment-details-backdrop">
          <section
            className="appointment-details-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="appointment-details-title"
          >
            <header className="appointment-details-header">
              <div>
                <h2 id="appointment-details-title">
                  {selectedAppointment.appointmentNumber || selectedAppointment.id}
                </h2>
              </div>
              <button
                type="button"
                className="appointment-details-close"
                aria-label="Close appointment details"
                onClick={closeAppointmentDetails}
              >
                <X size={18} />
              </button>
            </header>
            {detailsError && <div className="appointment-error" role="alert">{detailsError}</div>}
            {detailsLoading ? <p role="status">Loading appointment billing…</p> : (
              <>
                <dl className="appointment-billing-summary">
                  <div><dt>Appointment ID</dt><dd>{selectedAppointment.id}</dd></div>
                  <div><dt>Patient bill ID</dt><dd>{selectedAppointment.patientBillId || 'No linked bill'}</dd></div>
                  <div><dt>Bill number</dt><dd>{selectedAppointment.billNumber || '—'}</dd></div>
                  <div><dt>Consultation fee snapshot</dt><dd>{formatCurrency(selectedAppointment.consultationFee, selectedAppointment.currency)}</dd></div>
                  <div><dt>Total amount</dt><dd>{formatCurrency(selectedAppointment.totalAmount, selectedAppointment.currency)}</dd></div>
                  <div><dt>Gross collected</dt><dd>{formatOptionalCurrency(selectedAppointment.grossCollected, selectedAppointment.currency)}</dd></div>
                  <div><dt>Total refunded</dt><dd>{formatOptionalCurrency(selectedAppointment.totalRefunded, selectedAppointment.currency)}</dd></div>
                  <div><dt>Net retained</dt><dd>{formatOptionalCurrency(selectedAppointment.netRetained ?? selectedAppointment.paidAmount, selectedAppointment.currency)}</dd></div>
                  <div><dt>Outstanding balance</dt><dd>{formatOptionalCurrency(selectedAppointment.outstandingBalance ?? selectedAppointment.outstandingAmount, selectedAppointment.currency)}</dd></div>
                  <div><dt>Payment status</dt><dd>{String(selectedAppointment.paymentStatus || 'UNPAID').replaceAll('_', ' ')}</dd></div>
                </dl>
                {selectedAppointment.patientBillId && Number(selectedAppointment.outstandingAmount) > 0 && (
                  <form
                    className="appointment-collect-payment"
                    onSubmit={(event) => void (
                      collectionMode === 'MIXED'
                        ? submitMixedAppointmentPayment(event)
                        : submitAppointmentPayment(event)
                    )}
                  >
                    <h3>Collect payment</h3>
                    <fieldset className="appointment-collection-mode">
                      <legend>Collection type</legend>
                      <label>
                        <input
                          type="radio"
                          name="appointment-collection-mode"
                          value="SINGLE"
                          checked={collectionMode === 'SINGLE'}
                          onChange={() => setCollectionMode('SINGLE')}
                        />
                        Single payment
                      </label>
                      <label>
                        <input
                          type="radio"
                          name="appointment-collection-mode"
                          value="MIXED"
                          checked={collectionMode === 'MIXED'}
                          onChange={() => setCollectionMode('MIXED')}
                        />
                        Mixed payment
                      </label>
                    </fieldset>
                    {collectionMode === 'SINGLE' ? (
                      <>
                        <label>
                          Payment method
                          <select
                            aria-label="Payment method"
                            value={paymentMethodId}
                            onChange={(event) => setPaymentMethodId(event.target.value)}
                            required
                          >
                            <option value="">Select a method</option>
                            {paymentMethods.map((method) => (
                              <option key={method.id} value={method.id}>{method.name}</option>
                            ))}
                          </select>
                        </label>
                        <label>
                          Amount
                          <input
                            aria-label="Payment amount"
                            type="number"
                            min="0.01"
                            max={selectedAppointment.outstandingAmount}
                            step="0.01"
                            value={paymentAmount}
                            onChange={(event) => setPaymentAmount(event.target.value)}
                            required
                          />
                        </label>
                        {selectedPaymentMethod
                          && normalizePaymentMethodCode(selectedPaymentMethod) !== 'CASH' && (
                            <label>
                              Transaction reference (optional)
                              <input
                                aria-label="Transaction reference"
                                value={paymentReference}
                                onChange={(event) => setPaymentReference(event.target.value)}
                                maxLength={255}
                              />
                            </label>
                          )}
                      </>
                    ) : (
                      <div className="appointment-mixed-payment">
                        {mixedPaymentEntries.map((entry, index) => {
                          const method = paymentMethods.find((item) => item.id === entry.paymentMethodId);
                          const isCash = method && normalizePaymentMethodCode(method) === 'CASH';
                          return (
                            <fieldset className="appointment-mixed-payment-entry" key={entry.id}>
                              <legend>Payment entry {index + 1}</legend>
                              <label>
                                Payment method
                                <select
                                  aria-label={`Payment method ${index + 1}`}
                                  value={entry.paymentMethodId}
                                  onChange={(event) => updateMixedPaymentEntry(
                                    entry.id, 'paymentMethodId', event.target.value
                                  )}
                                  required
                                >
                                  <option value="">Select a method</option>
                                  {paymentMethods.map((option) => (
                                    <option key={option.id} value={option.id}>{option.name}</option>
                                  ))}
                                </select>
                              </label>
                              <label>
                                Amount
                                <input
                                  aria-label={`Payment amount ${index + 1}`}
                                  type="number"
                                  min="0.01"
                                  max={selectedAppointment.outstandingAmount}
                                  step="0.01"
                                  value={entry.amount}
                                  onChange={(event) => updateMixedPaymentEntry(
                                    entry.id, 'amount', event.target.value
                                  )}
                                  required
                                />
                              </label>
                              {method && !isCash && (
                                <label>
                                  Transaction reference (optional)
                                  <input
                                    aria-label={`Transaction reference ${index + 1}`}
                                    value={entry.referenceNumber}
                                    onChange={(event) => updateMixedPaymentEntry(
                                      entry.id, 'referenceNumber', event.target.value
                                    )}
                                    maxLength={255}
                                  />
                                </label>
                              )}
                              <button
                                type="button"
                                aria-label={`Remove payment entry ${index + 1}`}
                                onClick={() => setMixedPaymentEntries((entries) =>
                                  entries.filter((item) => item.id !== entry.id))}
                              >
                                Remove entry
                              </button>
                            </fieldset>
                          );
                        })}
                        <button
                          type="button"
                          onClick={() => setMixedPaymentEntries((entries) => [
                            ...entries,
                            createMixedPaymentEntry(),
                          ])}
                        >
                          Add payment entry
                        </button>
                        <dl className="appointment-mixed-payment-summary">
                          <div>
                            <dt>Total collection</dt>
                            <dd>{formatCurrency(mixedCollectionAmount, selectedAppointment.currency)}</dd>
                          </div>
                          <div>
                            <dt>Remaining balance</dt>
                            <dd>{formatCurrency(
                              Math.max(0, outstandingBalance - mixedCollectionAmount),
                              selectedAppointment.currency
                            )}</dd>
                          </div>
                        </dl>
                        {mixedCollectionAmount > outstandingBalance && (
                          <p className="appointment-mixed-payment-error" role="alert">
                            Combined payment amount cannot exceed the outstanding balance.
                          </p>
                        )}
                      </div>
                    )}
                    <button
                      type="submit"
                      className="primary-action"
                      disabled={paymentSubmitting || (collectionMode === 'SINGLE' && !paymentMethodId)}
                    >
                      {paymentSubmitting
                        ? 'Recording…'
                        : collectionMode === 'MIXED' ? 'Collect mixed payment' : 'Collect payment'}
                    </button>
                  </form>
                )}
                <section className="appointment-payment-history" aria-labelledby="appointment-payment-history-title">
                  <h3 id="appointment-payment-history-title">Payment history</h3>
                  {paymentHistory.length ? (
                    <div className="appointment-payment-history-table-wrap">
                      <table>
                        <thead>
                          <tr>
                            <th>Collection</th><th>Receipt</th><th>Date and time</th><th>Amount</th><th>Method</th>
                            <th>Reference</th><th>Status</th><th>Collected by</th><th>Refunds</th>
                          </tr>
                        </thead>
                        <tbody>
                          {paymentHistory.map((payment, index) => (
                            <Fragment key={payment.paymentId}>
                            <tr key={payment.paymentId}>
                              <td title={payment.collectionId || undefined}>
                                {payment.collectionId ? payment.collectionId.slice(0, 8) : '—'}
                              </td>
                              <td>
                                {payment.receiptNumber || '—'}
                                {canViewPayments && payment.receiptNumber && (
                                  <div className="appointment-receipt-row-actions">
                                    <button type="button" onClick={() => void showPaymentReceipt(payment.paymentId)}>
                                      View Payment Receipt
                                    </button>
                                    <button type="button" onClick={() => void downloadPaymentReceipt(payment.paymentId)}>
                                      Download Payment Receipt
                                    </button>
                                  </div>
                                )}
                                {canViewPayments && payment.collectionId
                                  && paymentHistory.findIndex((entry) => entry.collectionId === payment.collectionId) === index && (
                                  <div className="appointment-receipt-row-actions">
                                    <button
                                      type="button"
                                      onClick={() => void showPaymentCollectionReceipt(payment.collectionId)}
                                    >
                                      View Mixed Collection Receipt
                                    </button>
                                    <button
                                      type="button"
                                      onClick={() => void downloadPaymentCollectionReceipt(payment.collectionId)}
                                    >
                                      Download Mixed Collection Receipt
                                    </button>
                                  </div>
                                )}
                              </td>
                              <td>{formatBookingDateTime(payment.paidAt)}</td>
                              <td>{formatCurrency(payment.amount, selectedAppointment.currency)}</td>
                              <td>{payment.paymentMethod || '—'}</td>
                              <td>{payment.transactionReference || '—'}</td>
                              <td>{payment.status || '—'}</td>
                              <td>{payment.collectedBy || '—'}</td>
                              <td>
                                {canRequestRefunds
                                  && hasPositiveAmount(payment.remainingRefundableAmount) && (
                                  <button
                                    type="button"
                                    onClick={() => startRefundRequest(payment)}
                                  >
                                    Request refund
                                  </button>
                                )}
                              </td>
                            </tr>
                            {refundDraft?.paymentId === payment.paymentId && (
                              <tr key={`${payment.paymentId}-refund-form`}>
                                <td colSpan="9">
                                  <form
                                    className="appointment-refund-request"
                                    onSubmit={(event) => void submitRefundRequest(event, payment)}
                                  >
                                    <h4>Request refund for {payment.paymentMethod || 'payment'}</h4>
                                    <label>
                                      Refund method
                                      <select
                                        aria-label={`Refund method ${payment.paymentId}`}
                                        value={refundDraft.refundMethodId}
                                        onChange={(event) => setRefundDraft((draft) => ({
                                          ...draft, refundMethodId: event.target.value,
                                        }))}
                                        required
                                      >
                                        <option value="">Select a method</option>
                                        {refundMethods.map((method) => (
                                          <option key={method.id} value={method.id}>{method.name}</option>
                                        ))}
                                      </select>
                                    </label>
                                    <label>
                                      Amount (up to {formatCurrency(
                                        payment.remainingRefundableAmount, selectedAppointment.currency
                                      )})
                                      <input
                                        aria-label={`Refund amount ${payment.paymentId}`}
                                        type="number"
                                        min="0.0001"
                                        max={payment.remainingRefundableAmount}
                                        step="0.0001"
                                        value={refundDraft.amount}
                                        onChange={(event) => setRefundDraft((draft) => ({
                                          ...draft, amount: event.target.value,
                                        }))}
                                        required
                                      />
                                    </label>
                                    <label>
                                      Reason
                                      <input
                                        aria-label={`Refund reason ${payment.paymentId}`}
                                        maxLength={500}
                                        value={refundDraft.reason}
                                        onChange={(event) => setRefundDraft((draft) => ({
                                          ...draft, reason: event.target.value,
                                        }))}
                                      />
                                    </label>
                                    {!refundMethods.length && (
                                      <p role="alert">No active refund method is configured for this hospital.</p>
                                    )}
                                    <div className="appointment-refund-actions">
                                      <button type="button" onClick={() => {
                                        refundAttempt.current = null;
                                        setRefundDraft(null);
                                      }}>
                                        Cancel
                                      </button>
                                      <button
                                        type="submit"
                                        disabled={refundSubmitting || refundMethods.length === 0}
                                      >
                                        {refundSubmitting ? 'Submitting…' : 'Submit refund request'}
                                      </button>
                                    </div>
                                  </form>
                                </td>
                              </tr>
                            )}
                            {canViewRefunds && payment.refunds?.length > 0 && (
                              <tr key={`${payment.paymentId}-refund-history`}>
                                <td colSpan="9">
                                  <div className="appointment-refund-history">
                                    <strong>Refund history</strong>
                                    {payment.refunds.map((refund) => (
                                      <div className="appointment-refund-entry" key={refund.refundId}>
                                        <span>{refund.receiptNumber || 'No receipt yet'}</span>
                                        <span>{formatCurrency(refund.amount, selectedAppointment.currency)}</span>
                                        <span>{refund.refundMethod || '—'}</span>
                                        <span>{String(refund.status || '').replace(/_/g, ' ')}</span>
                                        <span>{refund.reason || 'No reason provided'}</span>
                                      {canApproveRefunds && refund.status === 'REQUESTED' && (
                                        <button
                                          type="button"
                                          disabled={refundActionSubmitting === refund.refundId}
                                          onClick={() => void approveRefund(refund.refundId)}
                                        >
                                          {refundActionSubmitting === refund.refundId
                                            ? 'Approving…'
                                            : 'Approve refund'}
                                        </button>
                                      )}
                                      {canProcessRefunds && refund.status === 'APPROVED' && (
                                        <button
                                          type="button"
                                          disabled={refundActionSubmitting === refund.refundId}
                                          onClick={() => startRefundExecution(refund)}
                                        >
                                          Confirm manual execution
                                        </button>
                                      )}
                                        {refund.status === 'PROCESSED' && refund.receiptNumber && (
                                          <button
                                            type="button"
                                            onClick={() => void showRefundReceipt(refund.refundId)}
                                          >
                                            View receipt
                                          </button>
                                        )}
                                      </div>
                                    ))}
                                  </div>
                                  {refundExecutionDraft?.refundId
                                    && payment.refunds.some((refund) =>
                                      refund.refundId === refundExecutionDraft.refundId) && (
                                    <form
                                      className="appointment-refund-request"
                                      onSubmit={(event) => void submitRefundExecution(event)}
                                    >
                                      <h4>Confirm offline refund execution</h4>
                                      <label>
                                        Execution method
                                        <select
                                          aria-label="Refund execution method"
                                          value={refundExecutionDraft.executionMethod}
                                          onChange={(event) => setRefundExecutionDraft((draft) => ({
                                            ...draft,
                                            executionMethod: event.target.value,
                                            executionReference: event.target.value === 'CASH'
                                              ? '' : draft.executionReference,
                                          }))}
                                          required
                                        >
                                          <option value="">Select a method</option>
                                          <option value="CASH">Cash</option>
                                          <option value="UPI">UPI</option>
                                          <option value="CARD">Card</option>
                                          <option value="BANK_TRANSFER">Bank Transfer</option>
                                        </select>
                                      </label>
                                      <label>
                                        Executed amount
                                        <input
                                          aria-label="Executed refund amount"
                                          type="number"
                                          min="0.0001"
                                          step="0.0001"
                                          value={refundExecutionDraft.executedAmount}
                                          onChange={(event) => setRefundExecutionDraft((draft) => ({
                                            ...draft,
                                            executedAmount: event.target.value,
                                          }))}
                                          required
                                        />
                                      </label>
                                      <label>
                                        Execution date and time
                                        <input
                                          aria-label="Refund execution date and time"
                                          type="datetime-local"
                                          value={refundExecutionDraft.executedAt}
                                          onChange={(event) => setRefundExecutionDraft((draft) => ({
                                            ...draft,
                                            executedAt: event.target.value,
                                          }))}
                                          required
                                        />
                                      </label>
                                      <label>
                                        External transaction/reference (optional)
                                        <input
                                          aria-label="Refund execution reference"
                                          maxLength={255}
                                          value={refundExecutionDraft.executionReference}
                                          onChange={(event) => setRefundExecutionDraft((draft) => ({
                                            ...draft,
                                            executionReference: event.target.value,
                                          }))}
                                        />
                                      </label>
                                      <label>
                                        Confirmation notes
                                        <input
                                          aria-label="Refund execution notes"
                                          maxLength={500}
                                          value={refundExecutionDraft.executionNotes}
                                          onChange={(event) => setRefundExecutionDraft((draft) => ({
                                            ...draft,
                                            executionNotes: event.target.value,
                                          }))}
                                        />
                                      </label>
                                      <div className="appointment-refund-actions">
                                        <button type="button" onClick={() => setRefundExecutionDraft(null)}>
                                          Cancel
                                        </button>
                                        <button
                                          type="submit"
                                          disabled={refundActionSubmitting === refundExecutionDraft.refundId}
                                        >
                                          {refundActionSubmitting === refundExecutionDraft.refundId
                                            ? 'Confirming…'
                                            : 'Confirm manual execution'}
                                        </button>
                                      </div>
                                    </form>
                                  )}
                                </td>
                              </tr>
                            )}
                            </Fragment>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  ) : <p className="appointment-payment-history-empty">No successful collections yet.</p>}
                </section>
                {(refundReceiptLoading || paymentReceiptLoading) && (
                  <p role="status">Loading receipt document…</p>
                )}
                {canViewPayments && paymentReceipt && paymentReceiptPdfUrl && (
                  <PaymentReceiptPreview
                    receipt={paymentReceipt}
                    pdfUrl={paymentReceiptPdfUrl}
                    onDownload={() => void downloadPaymentReceipt(paymentReceipt.patientPaymentId)}
                    onClose={() => {
                      setPaymentReceipt(null);
                      setPaymentReceiptPdfUrl('');
                    }}
                  />
                )}
                {canViewPayments && paymentCollectionReceipt && paymentCollectionReceiptPdfUrl && (
                  <PaymentCollectionReceiptPreview
                    receipt={paymentCollectionReceipt}
                    pdfUrl={paymentCollectionReceiptPdfUrl}
                    onDownload={() => void downloadPaymentCollectionReceipt(paymentCollectionReceipt.collectionId)}
                    onClose={() => {
                      setPaymentCollectionReceipt(null);
                      setPaymentCollectionReceiptPdfUrl('');
                    }}
                  />
                )}
                {canViewRefunds && refundReceipt && refundReceiptPdfUrl && (
                  <RefundReceiptPreview
                    receipt={refundReceipt}
                    pdfUrl={refundReceiptPdfUrl}
                    onDownload={() => void downloadRefundReceipt(refundReceipt.refundId)}
                    onClose={() => {
                      setRefundReceipt(null);
                      setRefundReceiptPdfUrl('');
                    }}
                  />
                )}
              </>
            )}
          </section>
        </div>
      )}
    </section>
  );
}
