import '../styles/BillingPayments.css';

import Pagination from '@mui/material/Pagination';
import { useRef, useMemo, useState, useEffect } from 'react';
import {
  X,
  Plus,
  Check,
  Search,
  Clock3,
  LogOut,
  Download,
  ScanLine,
  BedDouble,
  RotateCcw,
  ArrowLeft,
  CreditCard,
  AlertCircle,
  WalletCards,
  ReceiptText,
  ArrowUpRight,
  FlaskConical,
  ArrowDownLeft,
  ArrowLeftRight,
  MoreHorizontal,
  SlidersHorizontal,
} from 'lucide-react';

import { fetchPatientDirectory } from '../../patients/services/patientApi';
import { hasSessionPermission } from '../../../../../services/sessionManager';
import {
  fetchRefundMethods,
  executeDirectPatientRefund,
} from '../../appointments/services/appointmentApi';
import {
  fetchPatientBills,
  fetchBillingRecords,
  fetchPatientRefunds,
  fetchPaymentMethods,
  fetchPatientPayments,
  recordPatientPayment,
} from '../services/billingApi';

const money = (value) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
    minimumFractionDigits: 0,
  }).format(Number(value) || 0);

const INVOICES_PER_PAGE = 10;
const BILLING_GROUPS = [
  { label: 'New admission', icon: BedDouble },
  { label: 'Discharge', icon: LogOut },
  { label: 'Transfer', icon: ArrowLeftRight },
  { label: 'Lab services', icon: FlaskConical },
  { label: 'Radiology services', icon: ScanLine },
];

function normalizeRefundExecutionMethod(method) {
  const value = `${method?.code ?? ''} ${method?.name ?? ''}`
    .trim()
    .toUpperCase();
  if (value.includes('UPI')) return 'UPI';
  if (value.includes('CARD')) return 'CARD';
  if (value.includes('CASH')) return 'CASH';
  return 'BANK_TRANSFER';
}

function createIdempotencyKey() {
  return (
    globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`
  );
}

function parseMoneyUnits(value) {
  const match = /^(\d+)(?:\.(\d{1,4}))?$/.exec(String(value ?? '').trim());
  if (!match) return null;
  return BigInt(match[1]) * 10000n + BigInt((match[2] || '').padEnd(4, '0') || '0');
}

function formatMoneyUnits(units) {
  const whole = units / 10000n;
  const fraction = String(units % 10000n)
    .padStart(4, '0')
    .replace(/0+$/, '');
  return fraction ? `${whole}.${fraction}` : String(whole);
}

function getPatientName(patient) {
  return (
    [patient?.firstName, patient?.middleName, patient?.lastName].filter(Boolean).join(' ') ||
    'Patient'
  );
}

function formatRelativeDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  const now = new Date();
  const todayStr = now.toDateString();
  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);
  const timeStr = date.toLocaleTimeString('en-US', {
    hour: 'numeric',
    minute: '2-digit',
    hour12: true,
  });
  if (date.toDateString() === todayStr) return `Today, ${timeStr}`;
  if (date.toDateString() === yesterday.toDateString()) return 'Yesterday';
  return date.toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });
}

function MiniSparkline({ heights = [38, 62, 48, 84, 58, 92, 74, 100] }) {
  return (
    <span className="billing-metric-spark" aria-hidden="true">
      {heights.map((height, index) => (
        <i key={index} style={{ height: `${height}%` }} />
      ))}
    </span>
  );
}

export function BillingPayments({ onToast }) {
  const [patient, setPatient] = useState(null);
  const [patientDetails, setPatientDetails] = useState({});
  const [bills, setBills] = useState([]);
  const [patientPayments, setPatientPayments] = useState([]);
  const [patientRefunds, setPatientRefunds] = useState([]);
  const [refundMethods, setRefundMethods] = useState([]);
  const [refundOpen, setRefundOpen] = useState(false);
  const [refundLoading, setRefundLoading] = useState(false);
  const [refundSubmitting, setRefundSubmitting] = useState(false);
  const [refundDraft, setRefundDraft] = useState(null);
  const [billingRecords, setBillingRecords] = useState([]);
  const [dashboardPayments, setDashboardPayments] = useState([]);
  const [dashboardRefunds, setDashboardRefunds] = useState([]);
  const [recordsFilter, setRecordsFilter] = useState('ALL');
  const [recordsSearch, setRecordsSearch] = useState('');
  const [invoicePage, setInvoicePage] = useState(1);
  const [paymentMethods, setPaymentMethods] = useState([]);
  const [paymentBillId, setPaymentBillId] = useState('');
  const [paymentMethodId, setPaymentMethodId] = useState('');
  const [paymentAmount, setPaymentAmount] = useState('');
  const [referenceNumber, setReferenceNumber] = useState('');
  const [loading, setLoading] = useState(false);
  const [billingRecordsLoading, setBillingRecordsLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [paymentModalOpen, setPaymentModalOpen] = useState(false);

  const paymentAttempt = useRef(null);
  const refundAttempt = useRef(null);
  const autoSelectBillRef = useRef(null);
  const refundAutoPaymentRef = useRef(null);

  const canCollectPayments = hasSessionPermission('RECEPTIONIST', 'PATIENT_PAYMENT_CREATE');
  const canViewPayments = hasSessionPermission('RECEPTIONIST', 'PATIENT_PAYMENT_VIEW');
  const canViewRefunds = hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_VIEW');
  const canExecuteRefunds =
    hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_EXECUTE') &&
    hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_VIEW');

  useEffect(() => {
    let active = true;
    fetchPaymentMethods()
      .then((methodRows) => {
        if (!active) return;
        setPaymentMethods(methodRows);
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Payment methods could not be loaded.');
      });

    if (canViewPayments) {
      fetchPatientPayments()
        .then((rows) => {
          if (active) setDashboardPayments(rows);
        })
        .catch((failure) => {
          if (active) setError(failure.message || 'Recent payments could not be loaded.');
        });
    }

    if (canViewRefunds) {
      fetchPatientRefunds()
        .then((rows) => {
          if (active) setDashboardRefunds(rows);
        })
        .catch((failure) => {
          if (active) setError(failure.message || 'Refund requests could not be loaded.');
        });
    }

    fetchBillingRecords()
      .then(async (billRows) => {
        if (!active) return;
        setBillingRecords(billRows);
        const patientIds = new Set(billRows.map((bill) => bill.patientId).filter(Boolean));
        if (!patientIds.size) return;
        try {
          let page = 0;
          let totalPages = 1;
          const details = {};
          while (page < totalPages && Object.keys(details).length < patientIds.size) {
            const result = await fetchPatientDirectory({ page, size: 100 });
            (result?.content ?? []).forEach((row) => {
              if (patientIds.has(row.id)) {
                details[row.id] = { name: getPatientName(row), uhid: row.uhid || '' };
              }
            });
            totalPages = Number.isInteger(result?.totalPages) ? result.totalPages : page + 1;
            page += 1;
          }
          if (active) setPatientDetails(details);
        } catch (failure) {
          if (active) setError(failure.message || 'Patient names could not be loaded.');
        }
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Billing records could not be loaded.');
      })
      .finally(() => {
        if (active) setBillingRecordsLoading(false);
      });

    return () => {
      active = false;
    };
  }, [canViewPayments, canViewRefunds]);

  useEffect(() => {
    if (!patient) {
      setBills([]);
      return undefined;
    }
    let active = true;
    setLoading(true);
    setError('');
    fetchPatientBills(patient.id)
      .then((billRows) => {
        if (!active) return;
        setBills(billRows);
        if (autoSelectBillRef.current) {
          const requestedBill = billRows.find((bill) => bill.id === autoSelectBillRef.current);
          const firstDue = billRows.find((bill) => Number(bill.outstandingAmount) > 0);
          const selectedBill = requestedBill?.outstandingAmount > 0 ? requestedBill : firstDue;
          autoSelectBillRef.current = null;
          if (selectedBill) {
            setPaymentBillId(selectedBill.id);
            setPaymentAmount(String(selectedBill.outstandingAmount));
          }
        }
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Patient billing records could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [patient]);

  useEffect(() => {
    if (!patient || !refundOpen || !canExecuteRefunds) return undefined;
    let active = true;
    setRefundLoading(true);
    setPatientPayments([]);
    setPatientRefunds([]);
    setRefundMethods([]);
    setRefundDraft(null);
    setError('');
    Promise.all([
      fetchPatientPayments(patient.id),
      fetchPatientRefunds(patient.id),
      fetchRefundMethods(),
    ])
      .then(([payments, refunds, methods]) => {
        if (!active) return;
        setPatientPayments(payments);
        setPatientRefunds(refunds);
        setRefundMethods(methods);
        const preferredBillId = refundAutoPaymentRef.current;
        const committedRefunds = new Map();
        refunds.forEach((refund) => {
          if (!['APPROVED', 'PROCESSED'].includes(refund.status)) return;
          const units = parseMoneyUnits(refund.amount);
          if (units !== null) {
            committedRefunds.set(
              refund.patientPaymentId,
              (committedRefunds.get(refund.patientPaymentId) || 0n) + units
            );
          }
        });
        const eligible =
          payments.find((payment) => {
            if (!['SUCCESS', 'COMPLETED'].includes(payment.status)) return false;
            if (preferredBillId && payment.patientBillId !== preferredBillId) return false;
            const amount = parseMoneyUnits(payment.amount);
            if (amount === null) return false;
            return amount - (committedRefunds.get(payment.id) || 0n) > 0n;
          }) ||
          payments.find(
            (payment) =>
              ['SUCCESS', 'COMPLETED'].includes(payment.status) &&
              parseMoneyUnits(payment.amount) !== null &&
              parseMoneyUnits(payment.amount) - (committedRefunds.get(payment.id) || 0n) > 0n
          );
        if (eligible) {
          const remainingUnits =
            parseMoneyUnits(eligible.amount) - (committedRefunds.get(eligible.id) || 0n);
          setRefundDraft({
            patientPaymentId: eligible.id,
            refundMethodId: '',
            amount: formatMoneyUnits(remainingUnits),
            reason: '',
            executionMethod: '',
            executionReference: '',
            executionNotes: '',
          });
        }
        refundAutoPaymentRef.current = null;
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Refund details could not be loaded.');
      })
      .finally(() => {
        if (active) setRefundLoading(false);
      });
    return () => {
      active = false;
    };
  }, [patient, refundOpen, canExecuteRefunds]);

  const outstandingBills = useMemo(
    () => bills.filter((bill) => Number(bill.outstandingAmount) > 0),
    [bills]
  );

  const refundablePayments = useMemo(() => {
    const committedRefunds = new Map();
    const invalidRefundPayments = new Set();
    patientRefunds.forEach((refund) => {
      if (!['APPROVED', 'PROCESSED'].includes(refund.status)) return;
      const amountUnits = parseMoneyUnits(refund.amount);
      if (amountUnits === null) {
        invalidRefundPayments.add(refund.patientPaymentId);
        return;
      }
      committedRefunds.set(
        refund.patientPaymentId,
        (committedRefunds.get(refund.patientPaymentId) || 0n) + amountUnits
      );
    });
    return patientPayments.flatMap((payment) => {
      if (
        !['SUCCESS', 'COMPLETED'].includes(payment.status) ||
        invalidRefundPayments.has(payment.id)
      )
        return [];
      const amountUnits = parseMoneyUnits(payment.amount);
      if (amountUnits === null) return [];
      const remainingUnits = amountUnits - (committedRefunds.get(payment.id) || 0n);
      return remainingUnits > 0n
        ? [{ ...payment, remainingRefundableAmount: formatMoneyUnits(remainingUnits) }]
        : [];
    });
  }, [patientPayments, patientRefunds]);

  const invoiceRows = useMemo(
    () =>
      billingRecords.map((bill) => ({
        ...bill,
        patientDisplayId:
          bill.patientMrn || patientDetails[bill.patientId]?.uhid || bill.patientId || '—',
        patientName:
          patientDetails[bill.patientId]?.name || bill.patientName || 'Name unavailable',
        department: bill.items?.[0]?.serviceNameSnapshot || '—',
        date: bill.issuedAt || bill.createdAt,
        status:
          Number(bill.outstandingAmount) <= 0
            ? 'PAID'
            : Number(bill.paidAmount) > 0
              ? 'PARTIAL'
              : 'DUE',
      })),
    [billingRecords, patientDetails]
  );

  const filteredBillingSummaries = useMemo(() => {
    const query = recordsSearch.trim().toLowerCase();
    return invoiceRows.filter((invoice) => {
      if (recordsFilter === 'DUE' && invoice.status !== 'DUE') return false;
      if (recordsFilter === 'PARTIAL' && invoice.status !== 'PARTIAL') return false;
      if (recordsFilter === 'PAID' && invoice.status !== 'PAID') return false;
      if (!query) return true;
      return (
        invoice.patientName.toLowerCase().includes(query) ||
        invoice.patientDisplayId.toLowerCase().includes(query) ||
        String(invoice.billNumber || '').toLowerCase().includes(query)
      );
    });
  }, [invoiceRows, recordsFilter, recordsSearch]);

  useEffect(() => {
    setInvoicePage(1);
  }, [recordsFilter, recordsSearch]);

  const invoicePageCount = Math.max(
    1,
    Math.ceil(filteredBillingSummaries.length / INVOICES_PER_PAGE)
  );
  const currentInvoicePage = Math.min(invoicePage, invoicePageCount);
  const visibleInvoices = filteredBillingSummaries.slice(
    (currentInvoicePage - 1) * INVOICES_PER_PAGE,
    currentInvoicePage * INVOICES_PER_PAGE
  );

  const totalCollected = billingRecords.reduce(
    (sum, bill) => sum + (Number(bill.paidAmount) || 0),
    0
  );
  const totalOutstanding = billingRecords.reduce(
    (sum, bill) => sum + (Number(bill.outstandingAmount) || 0),
    0
  );
  const todayKey = new Date().toLocaleDateString('en-CA');
  const paymentsToday = dashboardPayments.filter((payment) => {
    const date = payment.paidAt || payment.createdAt;
    return (
      ['SUCCESS', 'COMPLETED'].includes(payment.status) &&
      date &&
      new Date(date).toLocaleDateString('en-CA') === todayKey
    );
  }).length;
  const processedRefunds = dashboardRefunds.filter((refund) => refund.status === 'PROCESSED');
  const billById = new Map(billingRecords.map((bill) => [bill.id, bill]));
  const paymentById = new Map(dashboardPayments.map((payment) => [payment.id, payment]));
  const recentPayments = [...dashboardPayments]
    .sort(
      (left, right) =>
        new Date(right.paidAt || right.createdAt || 0) -
        new Date(left.paidAt || left.createdAt || 0)
    )
    .slice(0, 4);
  const recentRefunds = [...dashboardRefunds]
    .sort((left, right) => new Date(right.createdAt || 0) - new Date(left.createdAt || 0))
    .slice(0, 4);

  function selectPatient(invoice, { openPayment = false } = {}) {
    if (!invoice.patientId) return;
    autoSelectBillRef.current = openPayment ? invoice.id : null;
    refundAutoPaymentRef.current = openPayment ? null : invoice.id;
    setPatient({
      id: invoice.patientId,
      firstName: invoice.patientName,
      uhid: invoice.patientDisplayId,
    });
    setBills([]);
    setPaymentBillId('');
    setPaymentAmount('');
    setRefundOpen(false);
    setRefundDraft(null);
    setPaymentModalOpen(openPayment);
  }

  function handleSelectPaymentBill(billId) {
    setPaymentBillId(billId);
    const chosen = outstandingBills.find((b) => b.id === billId);
    if (chosen) {
      setPaymentAmount(String(chosen.outstandingAmount));
    } else {
      setPaymentAmount('');
    }
  }

  async function submitRefundRequest(event) {
    event.preventDefault();
    const payment = refundablePayments.find((row) => row.id === refundDraft?.patientPaymentId);
    if (!payment || !refundDraft) {
      setError('Select an eligible payment before requesting a refund.');
      return;
    }
    const amountUnits = parseMoneyUnits(refundDraft.amount);
    const remainingUnits = parseMoneyUnits(payment.remainingRefundableAmount);
    if (amountUnits === null || amountUnits <= 0n) {
      setError('Enter a refund amount greater than zero with no more than four decimal places.');
      return;
    }
    if (remainingUnits === null || amountUnits > remainingUnits) {
      setError('Refund amount exceeds the payment’s remaining refundable amount.');
      return;
    }
    const method = refundMethods.find((row) => row.id === refundDraft.refundMethodId);
    if (!method) {
      setError('Select an active refund method.');
      return;
    }
    const payload = {
      patientPaymentId: payment.id,
      refundMethodId: method.id,
      amount: refundDraft.amount.trim(),
      reason: refundDraft.reason.trim() || null,
      executionMethod: normalizeRefundExecutionMethod(method),
      executionReference: refundDraft.executionReference.trim() || null,
      executionNotes: refundDraft.executionNotes.trim() || null,
    };
    const fingerprint = JSON.stringify(payload);
    if (refundAttempt.current?.fingerprint !== fingerprint) {
      refundAttempt.current = { fingerprint, key: createIdempotencyKey() };
    }
    setRefundSubmitting(true);
    setError('');
    let refundRequested = false;
    try {
      const executedRefund = await executeDirectPatientRefund(payload, refundAttempt.current.key);
      refundRequested = true;
      refundAttempt.current = null;
      setRefundDraft(null);
      setRefundOpen(false);
      const [patientRefundRows, allRefundRows] = await Promise.all([
        fetchPatientRefunds(patient.id),
        fetchPatientRefunds(),
      ]);
      setPatientRefunds(patientRefundRows);
      setDashboardRefunds(allRefundRows);
      onToast?.(
        `Refund executed${executedRefund.processedByName ? ` by ${executedRefund.processedByName}` : ''}.`
      );
    } catch (failure) {
      setError(
        refundRequested
          ? `Refund request was submitted, but refund history could not be refreshed: ${failure.message || 'Please refresh the page.'}`
          : failure.message || 'Could not submit refund request.'
      );
    } finally {
      setRefundSubmitting(false);
    }
  }

  async function refreshBilling() {
    if (!patient) return;
    setLoading(true);
    setError('');
    try {
      const [billRows, allBillRows, paymentRows, refundRows] = await Promise.all([
        fetchPatientBills(patient.id),
        fetchBillingRecords(),
        canViewPayments ? fetchPatientPayments() : Promise.resolve(dashboardPayments),
        canViewRefunds ? fetchPatientRefunds() : Promise.resolve(dashboardRefunds),
      ]);
      setBills(billRows);
      setBillingRecords(allBillRows);
      setDashboardPayments(paymentRows);
      setDashboardRefunds(refundRows);
    } catch (failure) {
      setError(failure.message || 'Patient billing records could not be loaded.');
    } finally {
      setLoading(false);
    }
  }

  async function collectPayment(event) {
    event.preventDefault();
    const bill = outstandingBills.find((item) => item.id === paymentBillId);
    const amount = Number(paymentAmount);
    if (!bill || !paymentMethodId || !Number.isFinite(amount) || amount <= 0) {
      setError('Select an outstanding bill, payment method, and valid amount.');
      return;
    }
    if (amount > Number(bill.outstandingAmount)) {
      setError(
        `Payment amount cannot exceed the outstanding balance of ${money(bill.outstandingAmount)}.`
      );
      return;
    }
    setSubmitting(true);
    setError('');
    try {
      const payload = {
        paymentMethodId,
        amount,
        currencyCode: 'INR',
        referenceNumber: referenceNumber.trim() || null,
      };
      const fingerprint = JSON.stringify([bill.id, payload]);
      if (paymentAttempt.current?.fingerprint !== fingerprint) {
        paymentAttempt.current = { fingerprint, key: createIdempotencyKey() };
      }
      await recordPatientPayment(bill.id, payload, paymentAttempt.current.key);
      paymentAttempt.current = null;
      setPaymentAmount('');
      setReferenceNumber('');
      setPaymentBillId('');
      await refreshBilling();
      setPaymentModalOpen(false);
      onToast?.('Payment recorded.');
    } catch (failure) {
      setError(failure.message || 'Could not record payment.');
    } finally {
      setSubmitting(false);
    }
  }

  const selectedPatientName = patient ? getPatientName(patient) : '';
  const activePaymentBill = outstandingBills.find((bill) => bill.id === paymentBillId);
  const dueInvoicesCount = invoiceRows.filter(
    (invoice) => Number(invoice.outstandingAmount) > 0
  ).length;

  function exportInvoices() {
    const rows = [
      ['Invoice', 'Patient', 'Department', 'Date', 'Amount', 'Balance due', 'Status'],
      ...filteredBillingSummaries.map((invoice) => [
        invoice.billNumber || invoice.id,
        invoice.patientName,
        invoice.department,
        invoice.date ? new Date(invoice.date).toLocaleDateString() : '',
        invoice.grandTotal,
        invoice.outstandingAmount,
        invoice.status,
      ]),
    ];
    const csv = rows
      .map((row) => row.map((value) => `"${String(value ?? '').replaceAll('"', '""')}"`).join(','))
      .join('\r\n');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = 'patient-invoices.csv';
    link.click();
    URL.revokeObjectURL(url);
  }

  return (
    <section className="billing-page" aria-labelledby="billing-page-title">
      <header className="billing-page-heading">
        <div>
          <div className="billing-eyebrow">
            <i aria-hidden="true" />
            FINANCE OPERATIONS
          </div>
          <h1 id="billing-page-title">Billing & payments</h1>
          <p>Manage patient invoices, collect payments, and handle refund requests.</p>
        </div>
        <div className="billing-page-actions">
          <div className="billing-groups-list" role="group" aria-label="Billing service groups">
            {BILLING_GROUPS.map(({ label, icon: Icon }) => (
              <span className="billing-group-pill" key={label}>
                <Icon aria-hidden="true" />
                {label}
              </span>
            ))}
          </div>
          <button
            type="button"
            className="billing-group-pill billing-collect-payment"
            disabled={!canCollectPayments || !dueInvoicesCount}
            onClick={() => {
              const firstDue = invoiceRows.find(
                (invoice) => Number(invoice.outstandingAmount) > 0
              );
              if (firstDue) selectPatient(firstDue, { openPayment: true });
            }}
          >
            <Plus aria-hidden="true" />
            Collect payment
          </button>
        </div>
      </header>

      {error && !paymentModalOpen && !refundOpen && (
        <div className="billing-error" role="alert">
          <AlertCircle aria-hidden="true" />
          <span>{error}</span>
        </div>
      )}

      <section className="billing-metrics" aria-label="Billing overview">
        <article className="billing-metric-card">
          <div className="billing-metric-label">
            Total collected
            <span className="billing-metric-icon teal">
              <WalletCards aria-hidden="true" />
            </span>
          </div>
          <strong>{billingRecordsLoading ? '—' : money(totalCollected)}</strong>
          <div className="billing-metric-foot">
            <small className="billing-metric-trend">
              ↗ Across {billingRecords.length} invoices
            </small>
            <MiniSparkline heights={[34, 48, 42, 68, 54, 78, 72, 95]} />
          </div>
        </article>

        <article className="billing-metric-card">
          <div className="billing-metric-label">
            Outstanding balance
            <span className="billing-metric-icon amber">
              <Clock3 aria-hidden="true" />
            </span>
          </div>
          <strong>{billingRecordsLoading ? '—' : money(totalOutstanding)}</strong>
          <div className="billing-metric-foot">
            <small>{dueInvoicesCount} invoices awaiting payment</small>
            <MiniSparkline heights={[46, 72, 54, 88, 62, 94, 78, 86]} />
          </div>
        </article>

        <article className="billing-metric-card">
          <div className="billing-metric-label">
            Payments today
            <span className="billing-metric-icon blue">
              <CreditCard aria-hidden="true" />
            </span>
          </div>
          <strong>
            {canViewPayments ? paymentsToday : '—'} <small>transactions</small>
          </strong>
          <div className="billing-metric-foot">
            <small className="billing-metric-trend">↗ Successful payments today</small>
            <MiniSparkline heights={[42, 58, 46, 78, 60, 86, 68, 92]} />
          </div>
        </article>

        <article className="billing-metric-card">
          <div className="billing-metric-label">
            Refunds completed
            <span className="billing-metric-icon rose">
              <ReceiptText aria-hidden="true" />
            </span>
          </div>
          <strong>
            {canViewRefunds ? processedRefunds.length : '—'} <small>refunds</small>
          </strong>
          <div className="billing-metric-foot">
            <small>
              {canViewRefunds
                ? `${processedRefunds.length} successfully processed`
                : 'View permission required'}
            </small>
          </div>
        </article>
      </section>

      {refundOpen && patient && (
        <div
          className="billing-payment-dialog-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) {
              setRefundOpen(false);
              setRefundDraft(null);
              refundAutoPaymentRef.current = null;
            }
          }}
        >
          <article
            className="billing-payment-dialog billing-refund-card"
            role="dialog"
            aria-modal="true"
            aria-labelledby="billing-refund-title"
          >
            <header className="billing-modal-header">
              <button
                type="button"
                className="billing-modal-icon-btn"
                aria-label="Back"
                onClick={() => {
                  setRefundOpen(false);
                  setRefundDraft(null);
                  refundAutoPaymentRef.current = null;
                }}
              >
                <ArrowLeft aria-hidden="true" />
              </button>
              <div className="billing-modal-title-group">
                <span className="billing-card-kicker">REFUND REQUEST</span>
                <h2 id="billing-refund-title">Request a refund</h2>
                <p>Select the payment and enter the refund details.</p>
              </div>
              <button
                type="button"
                className="billing-modal-icon-btn"
                aria-label="Close refund panel"
                onClick={() => {
                  setRefundOpen(false);
                  setRefundDraft(null);
                  refundAutoPaymentRef.current = null;
                }}
              >
                <X aria-hidden="true" />
              </button>
            </header>

            <div className="billing-modal-body">
              {error && (
                <div className="billing-error" role="alert">
                  <AlertCircle aria-hidden="true" />
                  <span>{error}</span>
                </div>
              )}

              {refundLoading ? (
                <p className="billing-state">Loading payments and refund methods…</p>
              ) : refundablePayments.length ? (
                refundDraft ? (
                  <form className="billing-refund-form" onSubmit={submitRefundRequest}>
                    {(() => {
                      const selectedPayment = refundablePayments.find(
                        (row) => row.id === refundDraft.patientPaymentId
                      );
                      const selectedBill = selectedPayment
                        ? bills.find((row) => row.id === selectedPayment.patientBillId)
                        : null;
                      const methodLabel =
                        paymentMethods.find((m) => m.id === selectedPayment?.paymentMethodId)
                          ?.name || 'Payment';
                      return (
                        <div className="billing-refund-selected-payment">
                          <span className="billing-refund-selected-icon">
                            <RotateCcw aria-hidden="true" />
                          </span>
                          <div>
                            <strong>{selectedPatientName}</strong>
                            <span>
                              {selectedBill?.billNumber || selectedPayment?.patientBillId || '—'} ·{' '}
                              {methodLabel}
                            </span>
                          </div>
                          <div className="billing-refund-selected-balance">
                            <span>Payment amount</span>
                            <strong>{money(selectedPayment?.amount)}</strong>
                          </div>
                        </div>
                      );
                    })()}

                    <div className="billing-refund-form-grid">
                      <div className="billing-field">
                        <div className="billing-field-label-row">
                          <label htmlFor="refund-amount-input">Refund amount</label>
                          <span className="billing-currency-tag">INR</span>
                        </div>
                        <div className="billing-amount-input-wrap">
                          <span className="billing-currency-prefix">₹</span>
                          <input
                            id="refund-amount-input"
                            aria-label="Refund amount"
                            type="number"
                            min="0.0001"
                            max={
                              refundablePayments.find(
                                (row) => row.id === refundDraft.patientPaymentId
                              )?.remainingRefundableAmount
                            }
                            step="0.0001"
                            required
                            value={refundDraft.amount}
                            onChange={(event) =>
                              setRefundDraft((draft) => ({ ...draft, amount: event.target.value }))
                            }
                          />
                          <button
                            type="button"
                            className="billing-max-pill"
                            onClick={() => {
                              const maxVal = refundablePayments.find(
                                (row) => row.id === refundDraft.patientPaymentId
                              )?.remainingRefundableAmount;
                              if (maxVal) {
                                setRefundDraft((draft) => ({ ...draft, amount: String(maxVal) }));
                              }
                            }}
                          >
                            MAX
                          </button>
                        </div>
                        <small className="billing-field-hint">
                          Maximum refundable:{' '}
                          {money(
                            refundDraft.patientPaymentId
                              ? refundablePayments.find(
                                  (row) => row.id === refundDraft.patientPaymentId
                                )?.remainingRefundableAmount
                              : 0
                          )}
                        </small>
                      </div>

                      <label className="billing-field">
                        <span>Refund method</span>
                        <select
                          required
                          value={refundDraft.refundMethodId}
                          onChange={(event) =>
                            setRefundDraft((draft) => ({
                              ...draft,
                              refundMethodId: event.target.value,
                            }))
                          }
                        >
                          <option value="">Select a refund method</option>
                          {refundMethods.map((method) => (
                            <option key={method.id} value={method.id}>
                              {method.name}
                            </option>
                          ))}
                        </select>
                      </label>

                      <label className="billing-field">
                        <span>Reason for refund</span>
                        <textarea
                          aria-label="Refund reason"
                          maxLength="500"
                          placeholder="Explain why this refund is being requested"
                          required
                          value={refundDraft.reason}
                          onChange={(event) =>
                            setRefundDraft((draft) => ({ ...draft, reason: event.target.value }))
                          }
                        />
                      </label>
                    </div>

                    <div className="billing-modal-notice">
                      <AlertCircle aria-hidden="true" />
                      <span>
                        Submitting processes the refund against the selected payment record.
                      </span>
                    </div>

                    <div className="billing-refund-actions">
                      <button
                        type="button"
                        className="billing-secondary-button"
                        onClick={() => {
                          setRefundOpen(false);
                          setRefundDraft(null);
                          refundAutoPaymentRef.current = null;
                        }}
                      >
                        Cancel
                      </button>
                      <button
                        type="submit"
                        className="billing-add-button"
                        disabled={
                          !refundDraft.refundMethodId ||
                          !refundDraft.reason.trim() ||
                          refundSubmitting
                        }
                      >
                        <RotateCcw aria-hidden="true" /> Submit refund
                      </button>
                    </div>
                  </form>
                ) : (
                  <p className="billing-state">
                    Select a completed payment before submitting the refund.
                  </p>
                )
              ) : (
                <p className="billing-state">
                  No completed payments with a refundable balance were found.
                </p>
              )}
            </div>
          </article>
        </div>
      )}

      {paymentModalOpen && patient && (
        <div
          className="billing-payment-dialog-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) {
              setPaymentModalOpen(false);
              setError('');
            }
          }}
        >
          <section
            className="billing-payment-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="billing-payment-dialog-title"
          >
            <header className="billing-modal-header">
              <button
                type="button"
                className="billing-modal-icon-btn"
                aria-label="Back"
                onClick={() => {
                  setPaymentModalOpen(false);
                  setError('');
                }}
              >
                <ArrowLeft aria-hidden="true" />
              </button>
              <div className="billing-modal-title-group">
                <span className="billing-card-kicker">PAYMENT COLLECTION</span>
                <h2 id="billing-payment-dialog-title">Record payment</h2>
                <p>Apply a payment to an outstanding patient invoice.</p>
              </div>
              <button
                type="button"
                className="billing-modal-icon-btn"
                aria-label="Close payment dialog"
                onClick={() => {
                  setPaymentModalOpen(false);
                  setError('');
                }}
              >
                <X aria-hidden="true" />
              </button>
            </header>

            <div className="billing-modal-body">
              {activePaymentBill && (
                <div className="billing-selected-invoice">
                  <span className="billing-selected-invoice-icon">
                    <CreditCard aria-hidden="true" />
                  </span>
                  <div>
                    <strong>{selectedPatientName}</strong>
                    <span>
                      {activePaymentBill.billNumber || activePaymentBill.id}
                      {activePaymentBill.items?.[0]?.serviceNameSnapshot
                        ? ` · ${activePaymentBill.items[0].serviceNameSnapshot}`
                        : ''}
                    </span>
                  </div>
                  <div className="billing-selected-invoice-balance">
                    <span>Balance due</span>
                    <strong>{money(activePaymentBill.outstandingAmount)}</strong>
                  </div>
                </div>
              )}

              {error && (
                <div className="billing-error" role="alert">
                  <AlertCircle aria-hidden="true" />
                  <span>{error}</span>
                </div>
              )}

              {loading ? (
                <p className="billing-state" role="status">
                  Loading outstanding bills…
                </p>
              ) : outstandingBills.length ? (
                <form className="billing-charge-form" onSubmit={collectPayment}>
                  {outstandingBills.length > 1 && (
                    <label className="billing-field billing-field-full">
                      <span>Outstanding bill</span>
                      <select
                        required
                        value={paymentBillId}
                        onChange={(event) => handleSelectPaymentBill(event.target.value)}
                      >
                        <option value="">Select a bill</option>
                        {outstandingBills.map((bill) => (
                          <option key={bill.id} value={bill.id}>
                            {bill.billNumber || bill.id} · due {money(bill.outstandingAmount)}
                          </option>
                        ))}
                      </select>
                    </label>
                  )}

                  {outstandingBills.length === 1 && (
                    <label className="billing-sr-only">
                      <span>Outstanding bill</span>
                      <select
                        required
                        value={paymentBillId}
                        onChange={(event) => handleSelectPaymentBill(event.target.value)}
                      >
                        <option value="">Select a bill</option>
                        {outstandingBills.map((bill) => (
                          <option key={bill.id} value={bill.id}>
                            {bill.billNumber || bill.id} · due {money(bill.outstandingAmount)}
                          </option>
                        ))}
                      </select>
                    </label>
                  )}

                  <div className="billing-field billing-field-full">
                    <div className="billing-field-label-row">
                      <label htmlFor="payment-amount-input">Amount to collect</label>
                      <span className="billing-currency-tag">INR</span>
                    </div>
                    <div className="billing-amount-input-wrap">
                      <span className="billing-currency-prefix">₹</span>
                      <input
                        id="payment-amount-input"
                        required
                        type="number"
                        min="0.01"
                        max={activePaymentBill?.outstandingAmount}
                        step="0.01"
                        value={paymentAmount}
                        onChange={(event) => setPaymentAmount(event.target.value)}
                      />
                      <button
                        type="button"
                        className="billing-max-pill"
                        onClick={() => {
                          if (activePaymentBill?.outstandingAmount) {
                            setPaymentAmount(String(activePaymentBill.outstandingAmount));
                          }
                        }}
                      >
                        MAX
                      </button>
                    </div>
                    <small className="billing-field-hint">
                      Cannot exceed the outstanding balance of{' '}
                      {money(activePaymentBill?.outstandingAmount)}.
                    </small>
                  </div>

                  <label className="billing-field billing-field-full">
                    <span>Payment method</span>
                    <select
                      required
                      value={paymentMethodId}
                      onChange={(event) => setPaymentMethodId(event.target.value)}
                    >
                      <option value="">Select a payment method</option>
                      {paymentMethods.map((method) => (
                        <option key={method.id} value={method.id}>
                          {method.name}
                        </option>
                      ))}
                    </select>
                  </label>

                  <div className="billing-field billing-field-full">
                    <div className="billing-field-label-row">
                      <label htmlFor="payment-reference-input">Transaction reference</label>
                      <span className="billing-optional-tag">OPTIONAL</span>
                    </div>
                    <input
                      id="payment-reference-input"
                      placeholder="Enter UPI, card, or bank reference"
                      value={referenceNumber}
                      onChange={(event) => setReferenceNumber(event.target.value)}
                    />
                  </div>

                  <div className="billing-modal-footer billing-field-full">
                    <button
                      type="button"
                      className="billing-secondary-button"
                      onClick={() => {
                        setPaymentModalOpen(false);
                        setError('');
                      }}
                    >
                      Cancel
                    </button>
                    <button
                      type="submit"
                      className="billing-add-button"
                      disabled={
                        !canCollectPayments ||
                        !paymentBillId ||
                        !paymentMethodId ||
                        Number(paymentAmount) <= 0 ||
                        Number(paymentAmount) > Number(activePaymentBill?.outstandingAmount) ||
                        submitting
                      }
                    >
                      <Check aria-hidden="true" /> Record {money(paymentAmount)}
                    </button>
                  </div>
                </form>
              ) : (
                <p className="billing-state" role="status">
                  No outstanding bills for this patient.
                </p>
              )}
            </div>
          </section>
        </div>
      )}

      <section
        className="billing-records-card billing-directory-section"
        aria-labelledby="all-billing-records-title"
      >
        <header className="billing-card-heading billing-records-heading billing-directory-header">
          <div>
            <h2 id="all-billing-records-title">Patient invoices</h2>
            <p>Review balances and take action on outstanding invoices.</p>
          </div>
          <div className="billing-directory-heading-actions">
            <button
              type="button"
              className="billing-secondary-button billing-export-button"
              onClick={exportInvoices}
            >
              <Download aria-hidden="true" /> Export
            </button>
            <span className="billing-view-all-link">View all invoices ↗</span>
          </div>
        </header>

        <div className="billing-directory-toolbar">
          <div className="billing-filter-pills" role="group" aria-label="Filter invoices">
            {[
              { id: 'ALL', label: 'All bills' },
              {
                id: 'DUE',
                label: 'Due',
                count: invoiceRows.filter((invoice) => invoice.status === 'DUE').length,
              },
              { id: 'PARTIAL', label: 'Partial' },
              { id: 'PAID', label: 'Paid' },
            ].map((tab) => (
              <button
                key={tab.id}
                type="button"
                className={`billing-filter-pill ${recordsFilter === tab.id ? 'active' : ''}`}
                onClick={() => setRecordsFilter(tab.id)}
              >
                {tab.label}
                {tab.count > 0 && <span className="billing-pill-count">{tab.count}</span>}
              </button>
            ))}
          </div>

          <div className="billing-directory-controls">
            <div className="billing-table-search">
              <Search aria-hidden="true" />
              <input
                type="search"
                value={recordsSearch}
                onChange={(event) => setRecordsSearch(event.target.value)}
                placeholder="Search patient or invoice"
                aria-label="Search patient or invoice"
              />
              <kbd className="billing-search-kbd">⌘ K</kbd>
            </div>
            <button
              type="button"
              className="billing-secondary-button"
              aria-pressed={recordsFilter === 'DUE'}
              onClick={() => setRecordsFilter((filter) => (filter === 'DUE' ? 'ALL' : 'DUE'))}
            >
              <SlidersHorizontal aria-hidden="true" /> Filter
            </button>
          </div>
        </div>

        {billingRecordsLoading ? (
          <p className="billing-state">Loading billing records…</p>
        ) : (
          <div className="billing-table-wrap">
            <table className="billing-records-table">
              <thead>
                <tr>
                  <th>INVOICE</th>
                  <th>PATIENT</th>
                  <th>DEPARTMENT</th>
                  <th>DATE</th>
                  <th>AMOUNT</th>
                  <th>BALANCE DUE</th>
                  <th>STATUS</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {visibleInvoices.map((invoice) => (
                  <tr
                    key={invoice.id}
                    className={
                      patient?.id === invoice.patientId ? 'billing-row-selected' : undefined
                    }
                  >
                    <td>
                      <strong className="billing-bill-id">
                        {invoice.billNumber || invoice.id}
                      </strong>
                    </td>
                    <td>
                      <span className="billing-patient-cell">
                        <span className="billing-patient-avatar">
                          {invoice.patientName
                            .split(/\s+/)
                            .map((part) => part[0])
                            .slice(0, 2)
                            .join('')
                            .toUpperCase()}
                        </span>
                        <span className="billing-patient-name">{invoice.patientName}</span>
                      </span>
                    </td>
                    <td>{invoice.department}</td>
                    <td>{formatRelativeDateTime(invoice.date)}</td>
                    <td>
                      <strong className="billing-amount-cell">{money(invoice.grandTotal)}</strong>
                    </td>
                    <td
                      className={
                        Number(invoice.outstandingAmount) > 0 ? 'billing-row-due' : 'billing-row-zero'
                      }
                    >
                      {money(invoice.outstandingAmount)}
                    </td>
                    <td>
                      <span
                        className={`billing-status ${
                          invoice.status === 'PAID'
                            ? 'paid'
                            : invoice.status === 'PARTIAL'
                              ? 'partial'
                              : 'unpaid'
                        }`}
                      >
                        <i aria-hidden="true" />
                        {invoice.status === 'DUE'
                          ? 'Due'
                          : invoice.status === 'PARTIAL'
                            ? 'Partial'
                            : 'Paid'}
                      </span>
                    </td>
                    <td>
                      <div className="billing-bill-actions">
                        {invoice.status !== 'PAID' && (
                          <button
                            type="button"
                            className="billing-icon-action"
                            onClick={() => selectPatient(invoice, { openPayment: true })}
                            disabled={!invoice.patientId || !canCollectPayments}
                            aria-label={`Pay Now for ${invoice.patientName}`}
                            title="Collect payment"
                          >
                            <ArrowDownLeft aria-hidden="true" />
                          </button>
                        )}
                        <button
                          type="button"
                          className="billing-icon-action"
                          onClick={() => {
                            selectPatient(invoice);
                            setRefundOpen(true);
                          }}
                          disabled={
                            !invoice.patientId ||
                            !canExecuteRefunds ||
                            Number(invoice.paidAmount) <= 0
                          }
                          title={
                            !canExecuteRefunds
                              ? 'Refund execution and refund view permissions are required.'
                              : 'Request refund'
                          }
                          aria-label={`Refund for ${invoice.patientName}`}
                        >
                          {invoice.status === 'PAID' ? (
                            <MoreHorizontal aria-hidden="true" />
                          ) : (
                            <RotateCcw aria-hidden="true" />
                          )}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
                {!filteredBillingSummaries.length && (
                  <tr>
                    <td colSpan="8" className="billing-empty-cell">
                      No invoices match your search.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        )}
        {!billingRecordsLoading && (
          <footer className="billing-table-footer">
            <span>
              Showing{' '}
              {filteredBillingSummaries.length > 0
                ? (currentInvoicePage - 1) * INVOICES_PER_PAGE + 1
                : 0}
              –{Math.min(currentInvoicePage * INVOICES_PER_PAGE, filteredBillingSummaries.length)}{' '}
              of {filteredBillingSummaries.length} invoices
            </span>
            {filteredBillingSummaries.length > INVOICES_PER_PAGE && (
              <Pagination
                count={invoicePageCount}
                page={currentInvoicePage}
                shape="rounded"
                onChange={(_, page) => setInvoicePage(page)}
                aria-label="Patient invoice pages"
              />
            )}
          </footer>
        )}
      </section>

      <section className="billing-activity-grid" aria-label="Recent billing activity">
        <article className="billing-records-card billing-activity-card">
          <header className="billing-card-heading billing-records-heading">
            <div>
              <h2>Recent payments</h2>
              <p>Latest patient transactions</p>
            </div>
            <MoreHorizontal className="billing-card-more" aria-hidden="true" />
          </header>
          {canViewPayments ? (
            recentPayments.length ? (
              <>
                <div className="billing-activity-list">
                  {recentPayments.map((payment) => {
                    const bill = billById.get(payment.patientBillId);
                    const patientName =
                      patientDetails[payment.patientId]?.name || bill?.patientName || 'Patient';
                    const methodLabel =
                      paymentMethods.find((method) => method.id === payment.paymentMethodId)
                        ?.name || 'Payment';
                    return (
                      <div className="billing-activity-row" key={payment.id}>
                        <span className="billing-activity-icon paid">
                          <ArrowDownLeft aria-hidden="true" />
                        </span>
                        <div className="billing-activity-details">
                          <strong>{patientName}</strong>
                          <span>
                            {methodLabel} · {payment.referenceNumber || payment.id}
                          </span>
                        </div>
                        <div className="billing-activity-right">
                          <strong className="billing-activity-amount positive">
                            +{money(payment.amount)}
                          </strong>
                          <span>{formatRelativeDateTime(payment.paidAt || payment.createdAt)}</span>
                        </div>
                      </div>
                    );
                  })}
                </div>
                <footer className="billing-activity-footer">
                  <span className="billing-activity-link">View payment activity ↗</span>
                </footer>
              </>
            ) : (
              <p className="billing-state">No recent payments.</p>
            )
          ) : (
            <p className="billing-state">Payment view permission required.</p>
          )}
        </article>

        <article className="billing-records-card billing-activity-card">
          <header className="billing-card-heading billing-records-heading">
            <div>
              <h2>Refund history</h2>
              <p>Completed refund transactions</p>
            </div>
            <span className="billing-activity-count">
              {canViewRefunds ? processedRefunds.length : '—'}
            </span>
          </header>
          {canViewRefunds ? (
            recentRefunds.length ? (
              <div className="billing-activity-list">
                {recentRefunds.map((refund) => {
                  const payment = paymentById.get(refund.patientPaymentId);
                  const bill = payment ? billById.get(payment.patientBillId) : null;
                  const patientName = payment
                    ? patientDetails[payment.patientId]?.name || bill?.patientName || 'Patient'
                    : 'Payment refund';
                  return (
                    <div className="billing-activity-row" key={refund.id}>
                      <span className="billing-activity-icon refund">
                        <ArrowUpRight aria-hidden="true" />
                      </span>
                      <div className="billing-activity-details">
                        <strong>{patientName}</strong>
                        <span>
                          {bill?.billNumber || refund.status} ·{' '}
                          {refund.processedByName || 'Receptionist'} · {refund.status}
                        </span>
                      </div>
                      <div className="billing-activity-right">
                        <strong className="billing-activity-amount">{money(refund.amount)}</strong>
                        <span>{formatRelativeDateTime(refund.createdAt)}</span>
                      </div>
                    </div>
                  );
                })}
              </div>
            ) : (
              <div className="billing-empty-refunds">
                <span className="billing-empty-refund-icon">
                  <ReceiptText aria-hidden="true" />
                </span>
                <strong>No refund requests</strong>
                <p>Refund requests will appear here for review.</p>
              </div>
            )
          ) : (
            <p className="billing-state">Refund view permission required.</p>
          )}
        </article>
      </section>
    </section>
  );
}