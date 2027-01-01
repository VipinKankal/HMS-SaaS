import '../styles/BillingPayments.css';

import Popover from '@mui/material/Popover';
import Pagination from '@mui/material/Pagination';
import { useRef, useMemo, useState, useEffect } from 'react';
import {
  X,
  Plus,
  Check,
  Search,
  Clock3,
  Download,
  ScanLine,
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
import BookRadiologyServiceModal from '../components/BookRadiologyServiceModal';
import BookLaboratoryServiceModal from '../components/BookLaboratoryServiceModal';
import {
  fetchRefundMethods,
  fetchPatientReceiptPdf,
  executeDirectPatientRefund,
  fetchPatientReceiptForPayment,
} from '../../appointments/services/appointmentApi';
import {
  fetchAllAdmissions,
  fetchBedTransferHistory,
  fetchAdmissionBedStayRates,
  fetchAdmissionBillingLedger,
  fetchAdmissionBillingPreview,
} from '../../ipd/services/ipdApi';
import {
  fetchPatientBills,
  fetchBillingRecords,
  fetchPatientCharges,
  fetchPatientRefunds,
  fetchPaymentMethods,
  fetchPatientPayments,
  recordPatientPayment,
  postAdmissionAccruedCharges,
  fetchPatientReceiptByPayment,
} from '../services/billingApi';

const money = (value) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
    minimumFractionDigits: 0,
  }).format(Number(value) || 0);

function formatTransferRoomRate(bed) {
  if (bed?.rateStatus === 'financial-review-required') {
    return 'Unavailable (financial review required)';
  }
  if (bed?.rateStatus === 'unavailable') return 'Unavailable';
  if (bed?.ratePerDay == null) return 'Not billed yet';
  const rate = Number(bed.ratePerDay);
  return Number.isFinite(rate) ? `${money(rate)}/day` : 'Unavailable';
}

const INVOICES_PER_PAGE = 10;
const BILLING_GROUPS = [
  { label: 'Lab services', icon: FlaskConical },
  { label: 'Radiology services', icon: ScanLine },
];

function normalizeRefundExecutionMethod(method) {
  const value = `${method?.code ?? ''} ${method?.name ?? ''}`.trim().toUpperCase();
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

function refundIdempotencyKey(paymentId, payload) {
  const serialized = JSON.stringify(payload);
  // shortcut: the local fingerprint can collide; the server rejects mismatched payloads for a reused key.
  let first = 0;
  let second = 0;
  for (let index = 0; index < serialized.length; index += 1) {
    const character = serialized.charCodeAt(index);
    first = (first * 31 + character) % 2147483647;
    second = (second * 37 + character) % 2147483629;
  }
  const fingerprint = `${first.toString(36)}-${second.toString(36)}`;
  const keyName = `hms.billing.refund-attempt.v1:${paymentId}:${fingerprint}`;
  const existing = window.sessionStorage.getItem(keyName);
  if (existing) return { key: existing, keyName };
  const key = createIdempotencyKey();
  window.sessionStorage.setItem(keyName, key);
  return { key, keyName };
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

function sumLedgerAmounts(entries) {
  return entries.reduce((total, entry) => {
    const amount = parseMoneyUnits(entry.amount);
    if (amount === null) throw new Error('The IPD billing ledger contains an invalid amount.');
    return total + amount;
  }, 0n);
}

function moneyFromUnits(units) {
  return money(Number(units) / 10_000);
}

function savePdf({ blob, fileName }) {
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = fileName;
  anchor.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function summarizeIpdLedger(ledgers, billId) {
  const appliedEntries = new Map();
  const payments = new Map();
  const unappliedDeposits = [];

  ledgers.forEach((ledger, index) => {
    if (
      !Array.isArray(ledger.items) ||
      !Array.isArray(ledger.payments) ||
      ledger.unappliedDeposit == null
    ) {
      throw new Error('The IPD billing ledger response is incomplete.');
    }
    unappliedDeposits.push({ amount: ledger.unappliedDeposit });
    ledger.items.forEach((entry) => {
      if (
        entry.entry_type === 'DEPOSIT_APPLIED' &&
        String(entry.patient_bill_id) === String(billId)
      ) {
        const key = String(entry.id || `${index}:${entry.reference}:${entry.amount}`);
        appliedEntries.set(key, entry);
      }
    });
    ledger.payments.forEach((payment) => {
      if (String(payment.patient_bill_id) === String(billId)) {
        payments.set(String(payment.id), payment);
      }
    });
  });

  const appliedPaymentIds = new Set(
    [...appliedEntries.values()].map((entry) => String(entry.reference)).filter(Boolean)
  );
  const previousPayments = [...payments.values()].filter(
    (payment) =>
      ['SUCCESS', 'COMPLETED'].includes(String(payment.status || '').toUpperCase()) &&
      payment.paid_at &&
      !appliedPaymentIds.has(String(payment.id))
  );
  const unappliedDeposit = sumLedgerAmounts(unappliedDeposits);

  return {
    advanceAllocated: moneyFromUnits(sumLedgerAmounts([...appliedEntries.values()])),
    previousPayments: moneyFromUnits(sumLedgerAmounts(previousPayments)),
    unappliedDeposit: moneyFromUnits(unappliedDeposit),
    hasUnappliedDeposit: unappliedDeposit > 0n,
  };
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

function formatOccupancyDays(preview) {
  const cycles = preview?.accommodation?.cycles;
  if (!Array.isArray(cycles) || cycles.length === 0) return 'duration unavailable';

  const start = Date.parse(cycles[0]?.start);
  const end = Date.parse(cycles[cycles.length - 1]?.end);
  if (!Number.isFinite(start) || !Number.isFinite(end) || end <= start) {
    return 'duration unavailable';
  }

  const days = Math.round(((end - start) / 86_400_000) * 100) / 100;
  return `${days} ${days === 1 ? 'day' : 'days'}`;
}

function invoiceTimestamp(bill) {
  const timestamp = Date.parse(bill.issuedAt || bill.createdAt || '');
  return Number.isFinite(timestamp) ? timestamp : 0;
}

function isIpdRelatedInvoice(invoice) {
  const department = String(invoice?.department || '').toUpperCase();
  return department === 'IPD' || department === 'IPD_ADMISSION' || department === 'MIXED';
}

function invoiceDepartmentLabel(department) {
  switch (String(department || '').toUpperCase()) {
    case 'IPD':
      return 'IPD · Admission + Accommodation';
    case 'LABORATORY':
      return 'Laboratory';
    case 'RADIOLOGY':
      return 'Radiology';
    case 'OPD':
    case 'OPD_CONSULTATION':
      return 'OPD Consultation';
    case 'MIXED':
      return 'Mixed · review required';
    default:
      return 'Unclassified · review required';
  }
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
  const [serviceBookingType, setServiceBookingType] = useState('');
  const [patient, setPatient] = useState(null);
  const [patientDetails, setPatientDetails] = useState({});
  const [bills, setBills] = useState([]);
  const [patientPayments, setPatientPayments] = useState([]);
  const [receiptDownloadingPaymentId, setReceiptDownloadingPaymentId] = useState('');
  const [patientRefunds, setPatientRefunds] = useState([]);
  const [refundMethods, setRefundMethods] = useState([]);
  const [refundOpen, setRefundOpen] = useState(false);
  const [refundLoading, setRefundLoading] = useState(false);
  const [refundSubmitting, setRefundSubmitting] = useState(false);
  const [refundDraft, setRefundDraft] = useState(null);
  const [billingRecords, setBillingRecords] = useState([]);
  const [runningIpdBillsByInvoice, setRunningIpdBillsByInvoice] = useState({});
  const [transferHistoryByInvoiceId, setTransferHistoryByInvoiceId] = useState({});
  const [transferRatePopup, setTransferRatePopup] = useState(null);
  const [runningBillPopup, setRunningBillPopup] = useState(null);
  const [runningIpdBillsError, setRunningIpdBillsError] = useState('');
  const [paymentIpdDetails, setPaymentIpdDetails] = useState(null);
  const [paymentIpdDetailsLoading, setPaymentIpdDetailsLoading] = useState(false);
  const [paymentIpdDetailsError, setPaymentIpdDetailsError] = useState('');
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
  const [patientSearchQuery, setPatientSearchQuery] = useState('');
  const [patientSearchResults, setPatientSearchResults] = useState([]);
  const [patientSearchLoading, setPatientSearchLoading] = useState(false);

  const paymentAttempt = useRef(null);
  const paymentIpdRefreshRef = useRef(new Set());
  const autoSelectBillRef = useRef(null);
  const refundAutoPaymentRef = useRef(null);

  const canCollectPayments = hasSessionPermission('RECEPTIONIST', 'PATIENT_PAYMENT_CREATE');
  const canViewPayments = hasSessionPermission('RECEPTIONIST', 'PATIENT_PAYMENT_VIEW');
  const canViewRefunds = hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_VIEW');
  const canPostIpdCharges = hasSessionPermission('RECEPTIONIST', 'PATIENT_BILL_CREATE');
  const canViewIpdAdmissions =
    hasSessionPermission('RECEPTIONIST', 'RECEP_ADMISSION_VIEW') ||
    hasSessionPermission('RECEPTIONIST', 'IPD_ADMISSION_VIEW');
  const canExecuteRefunds =
    hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_EXECUTE') &&
    hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_VIEW');

  useEffect(() => {
    const query = patientSearchQuery.trim();
    if (
      !paymentModalOpen ||
      query.length < 2 ||
      (patient && query === getPatientName(patient))
    ) {
      setPatientSearchResults([]);
      setPatientSearchLoading(false);
      return undefined;
    }

    let active = true;
    const controller = new AbortController();
    const timeoutId = window.setTimeout(() => {
      setPatientSearchLoading(true);
      fetchPatientDirectory({ query, page: 0, size: 10, signal: controller.signal })
        .then((result) => {
          if (active) setPatientSearchResults(result?.content ?? []);
        })
        .catch((failure) => {
          if (active && failure.name !== 'AbortError') {
            setError(failure.message || 'Patient search could not be completed.');
          }
        })
        .finally(() => {
          if (active) setPatientSearchLoading(false);
        });
    }, 250);

    return () => {
      active = false;
      window.clearTimeout(timeoutId);
      controller.abort();
    };
  }, [patient, patientSearchQuery, paymentModalOpen]);

  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    const requestOptions = { signal: controller.signal };
    fetchPaymentMethods(requestOptions)
      .then((methodRows) => {
        if (!active) return;
        setPaymentMethods(methodRows);
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Payment methods could not be loaded.');
      });

    if (canViewPayments) {
      fetchPatientPayments(undefined, requestOptions)
        .then((rows) => {
          if (active) setDashboardPayments(rows);
        })
        .catch((failure) => {
          if (active) setError(failure.message || 'Recent payments could not be loaded.');
        });
    }

    if (canViewRefunds) {
      fetchPatientRefunds(undefined, requestOptions)
        .then((rows) => {
          if (active) setDashboardRefunds(rows);
        })
        .catch((failure) => {
          if (active) setError(failure.message || 'Refund requests could not be loaded.');
        });
    }

    fetchBillingRecords(requestOptions)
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
            const result = await fetchPatientDirectory({
              page,
              size: 100,
              signal: controller.signal,
            });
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
      controller.abort();
    };
  }, [canViewPayments, canViewRefunds]);

  useEffect(() => {
    let active = true;
    const invoicePatientIds = new Set(
      billingRecords
        .filter(
          (bill) =>
            String(bill.status || '').toUpperCase() === 'ISSUED' &&
            bill.patientId &&
            isIpdRelatedInvoice(bill) &&
            bill.items?.some((item) => item.patientChargeId)
        )
        .map((bill) => bill.patientId)
    );
    if (billingRecordsLoading || !canViewIpdAdmissions || !invoicePatientIds.size) {
      setRunningIpdBillsByInvoice({});
      setTransferHistoryByInvoiceId({});
      setRunningIpdBillsError('');
      return () => {
        active = false;
      };
    }

    const controller = new AbortController();
    let refreshing = false;
    const refreshRunningIpdBills = async () => {
      if (refreshing || controller.signal.aborted) return;
      refreshing = true;
      try {
        const [admissionPage, dischargedAdmissionPage] = await Promise.all([
          fetchAllAdmissions('RECEPTIONIST', 'ADMITTED', { signal: controller.signal }),
          fetchAllAdmissions('RECEPTIONIST', 'DISCHARGED', { signal: controller.signal }),
        ]);
        const admissions = admissionPage.content.filter(
          (admission) =>
            String(admission.status || '').toUpperCase() === 'ADMITTED' &&
            invoicePatientIds.has(admission.patientId)
        );
        const dischargedAdmissions = dischargedAdmissionPage.content.filter(
          (admission) =>
            String(admission.status || '').toUpperCase() === 'DISCHARGED' &&
            invoicePatientIds.has(admission.patientId)
        );
        const invoiceAdmissions = [...admissions, ...dischargedAdmissions];
        const activeAdmissionIds = new Set(admissions.map((admission) => admission.id));
        const invoiceAdmissionIds = new Set(invoiceAdmissions.map((admission) => admission.id));
        const patientIds = [...new Set(invoiceAdmissions.map((admission) => admission.patientId))];
        const [chargePages, transferHistoryEntries] = await Promise.all([
          Promise.all(patientIds.map((patientId) =>
            fetchPatientCharges(patientId, { signal: controller.signal })
          )),
          Promise.all(
            invoiceAdmissions.map(async (admission) => [
              admission.id,
              await fetchBedTransferHistory(admission.id, 'RECEPTIONIST', {
                signal: controller.signal,
              }),
            ])
          ),
        ]);
        const admissionByChargeId = new Map();
        chargePages.flat().forEach((charge) => {
          if (invoiceAdmissionIds.has(charge.admissionId)) {
            admissionByChargeId.set(charge.id, charge.admissionId);
          }
        });
        const transferredAdmissionIds = new Set(
          transferHistoryEntries
            .filter(([, history]) => history.length > 0)
            .map(([admissionId]) => admissionId)
        );
        const bedStayRateEntries = await Promise.all(
          [...transferredAdmissionIds].map(async (admissionId) => {
            try {
              return [
                admissionId,
                {
                  rates: await fetchAdmissionBedStayRates(admissionId, 'RECEPTIONIST', {
                    signal: controller.signal,
                  }),
                },
              ];
            } catch (failure) {
              return [
                admissionId,
                {
                  rates: {},
                  issue: failure?.code === 'IPD_BILLING_REVIEW_REQUIRED'
                    ? 'financial-review-required'
                    : 'unavailable',
                },
              ];
            }
          })
        );
        const bedStayRatesByAdmissionId = new Map(bedStayRateEntries);
        const transferHistoryByAdmissionId = new Map(
          transferHistoryEntries.map(([admissionId, history]) => [
            admissionId,
            history.map((transfer) => {
              const bedStayRateResult = bedStayRatesByAdmissionId.get(admissionId) || {};
              const bedStayRates = bedStayRateResult.rates || {};
              return {
                ...transfer,
                oldBed: {
                  ...transfer.oldBed,
                  ratePerDay: bedStayRates[transfer.oldBed?.assignmentId] ?? null,
                  rateStatus: bedStayRateResult.issue,
                },
                newBed: {
                  ...transfer.newBed,
                  ratePerDay: bedStayRates[transfer.newBed?.assignmentId] ?? null,
                  rateStatus: bedStayRateResult.issue,
                },
                bedStayRateIssue: bedStayRateResult.issue,
              };
            }),
          ])
        );
        const nextTransferHistoryByInvoiceId = {};
        billingRecords.forEach((bill) => {
          if (!isIpdRelatedInvoice(bill)) return;
          const billAdmissionIds = new Set(
            (bill.items || [])
              .map((item) => admissionByChargeId.get(item.patientChargeId))
              .filter((admissionId) => transferredAdmissionIds.has(admissionId))
          );
          const history = [...billAdmissionIds].flatMap(
            (admissionId) => transferHistoryByAdmissionId.get(admissionId) || []
          );
          if (history.length) nextTransferHistoryByInvoiceId[bill.id] = history;
        });
        if (active) setTransferHistoryByInvoiceId(nextTransferHistoryByInvoiceId);

        const latestInvoiceByAdmission = new Map();
        billingRecords.forEach((bill) => {
          if (String(bill.status || '').toUpperCase() !== 'ISSUED' || !isIpdRelatedInvoice(bill))
            return;
          const billAdmissionIds = new Set(
            (bill.items || [])
              .map((item) => admissionByChargeId.get(item.patientChargeId))
              .filter((admissionId) => activeAdmissionIds.has(admissionId))
          );
          billAdmissionIds.forEach((admissionId) => {
            const existing = latestInvoiceByAdmission.get(admissionId);
            if (!existing || invoiceTimestamp(bill) >= existing.timestamp) {
              latestInvoiceByAdmission.set(admissionId, {
                invoiceId: bill.id,
                timestamp: invoiceTimestamp(bill),
              });
            }
          });
        });

        if (!canPostIpdCharges) {
          throw new Error('IPD bill creation permission is required to refresh accrued charges.');
        }

        const previews = await Promise.all(
          [...latestInvoiceByAdmission.keys()].map(async (admissionId) => {
            if (controller.signal.aborted) return null;
            const accrual = await postAdmissionAccruedCharges(admissionId);
            const [preview, ledger] = await Promise.all([
              fetchAdmissionBillingPreview(admissionId, 'RECEPTIONIST', {
                signal: controller.signal,
              }),
              fetchAdmissionBillingLedger(admissionId, 'RECEPTIONIST', {
                signal: controller.signal,
              }),
            ]);
            if (controller.signal.aborted) return null;
            if (!accrual?.billId || !accrual.bill) {
              throw new Error('The IPD accrual response did not include the refreshed invoice.');
            }
            return {
              admissionId,
              invoiceId: accrual.billId,
              accrual,
              preview,
              ledger,
            };
          })
        );
        const nextRunningBills = {};
        const updatedBillsById = new Map();
        previews.filter(Boolean).forEach(({ admissionId, invoiceId, accrual, preview, ledger }) => {
          if (preview.finalCalculation) return;
          if (!nextRunningBills[invoiceId]) nextRunningBills[invoiceId] = [];
          nextRunningBills[invoiceId].push({
            admissionId,
            preview,
            accrual,
            paymentSummary: summarizeIpdLedger([ledger], invoiceId),
          });
          updatedBillsById.set(invoiceId, accrual.bill);
        });
        if (active) {
          const mergeRefreshedBills = (current) => {
            let changed = false;
            const next = current.map((bill) => {
              const refreshed = updatedBillsById.get(bill.id);
              const sameAmount = (field) =>
                bill[field] === refreshed?.[field] ||
                (bill[field] != null &&
                  refreshed?.[field] != null &&
                  Number(bill[field]) === Number(refreshed[field]));
              if (
                !refreshed ||
                (sameAmount('grandTotal') &&
                  sameAmount('paidAmount') &&
                  sameAmount('outstandingAmount'))
              ) {
                return bill;
              }
              changed = true;
              return { ...bill, ...refreshed };
            });
            return changed ? next : current;
          };
          setBills(mergeRefreshedBills);
          setBillingRecords(mergeRefreshedBills);
          setRunningIpdBillsByInvoice(nextRunningBills);
          setRunningIpdBillsError('');
        }
      } catch (failure) {
        if (active) {
          setRunningIpdBillsError(failure.message || 'IPD invoice details could not be refreshed.');
        }
      } finally {
        refreshing = false;
      }
    };

    refreshRunningIpdBills();
    const intervalId = setInterval(refreshRunningIpdBills, 60_000);
    return () => {
      active = false;
      clearInterval(intervalId);
      controller.abort();
    };
  }, [billingRecords, billingRecordsLoading, canPostIpdCharges, canViewIpdAdmissions]);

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
          const selectedBill =
            autoSelectBillRef.current === 'first-due'
              ? firstDue
              : requestedBill?.outstandingAmount > 0
                ? requestedBill
                : firstDue;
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
    () =>
      bills.filter(
        (bill) =>
          String(bill.status || '').toUpperCase() === 'ISSUED' && Number(bill.outstandingAmount) > 0
      ),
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
      billingRecords
        .filter((bill) => String(bill.status || '').toUpperCase() !== 'DRAFT')
        .map((bill) => {
          const paymentStatus =
            Number(bill.outstandingAmount) <= 0
              ? 'PAID'
              : Number(bill.paidAmount) > 0
                ? 'PARTIAL'
                : 'DUE';
          const displayPaymentStatus =
            String(bill.status || '').trim().toUpperCase() === 'CANCELLED'
              ? 'CANCELLED'
              : paymentStatus;

          return {
            ...bill,
            runningIpdBills: runningIpdBillsByInvoice[bill.id] || [],
            patientDisplayId:
              bill.patientMrn || patientDetails[bill.patientId]?.uhid || bill.patientId || '—',
            patientName:
              patientDetails[bill.patientId]?.name || bill.patientName || 'Name unavailable',
            department: invoiceDepartmentLabel(bill.department),
            date: bill.issuedAt || bill.createdAt,
            paymentStatus,
            displayPaymentStatus,
          };
        }),
    [billingRecords, patientDetails, runningIpdBillsByInvoice]
  );

  const filteredBillingSummaries = useMemo(() => {
    const query = recordsSearch.trim().toLowerCase();
    return invoiceRows.filter((invoice) => {
      const issued = String(invoice.status || '').toUpperCase() === 'ISSUED';
      if (recordsFilter === 'DUE' && (!issued || invoice.paymentStatus !== 'DUE')) return false;
      if (recordsFilter === 'PARTIAL' && (!issued || invoice.paymentStatus !== 'PARTIAL'))
        return false;
      if (recordsFilter === 'PAID' && (!issued || invoice.paymentStatus !== 'PAID')) return false;
      if (!query) return true;
      return (
        invoice.patientName.toLowerCase().includes(query) ||
        invoice.patientDisplayId.toLowerCase().includes(query) ||
        String(invoice.billNumber || '')
          .toLowerCase()
          .includes(query)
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

  const issuedBillingRecords = billingRecords.filter(
    (bill) => String(bill.status || '').toUpperCase() === 'ISSUED'
  );
  const totalCollected = issuedBillingRecords.reduce(
    (sum, bill) => sum + (Number(bill.paidAmount) || 0),
    0
  );
  const totalOutstanding = issuedBillingRecords.reduce(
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
    if (openPayment) paymentIpdRefreshRef.current.clear();
    autoSelectBillRef.current = openPayment ? invoice.id : null;
    refundAutoPaymentRef.current = openPayment ? null : invoice.id;
    setPatient({
      id: invoice.patientId,
      firstName: invoice.patientName,
      uhid: invoice.patientDisplayId,
    });
    if (openPayment) setPatientSearchQuery(invoice.patientName);
    setBills([]);
    setPaymentBillId('');
    setPaymentAmount('');
    setRefundOpen(false);
    setRefundDraft(null);
    setPaymentModalOpen(openPayment);
  }

  function openPatientSearchForPayment() {
    paymentIpdRefreshRef.current.clear();
    autoSelectBillRef.current = 'first-due';
    setPatient(null);
    setBills([]);
    setPaymentBillId('');
    setPaymentAmount('');
    setPaymentMethodId('');
    setReferenceNumber('');
    setPatientSearchQuery('');
    setPatientSearchResults([]);
    setError('');
    setPaymentModalOpen(true);
  }

  function choosePatientForPayment(selectedPatient) {
    paymentIpdRefreshRef.current.clear();
    autoSelectBillRef.current = 'first-due';
    setPatient(selectedPatient);
    setPatientSearchQuery(getPatientName(selectedPatient));
    setPatientSearchResults([]);
    setBills([]);
    setPaymentBillId('');
    setPaymentAmount('');
    setError('');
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
    const refundAttempt = refundIdempotencyKey(payment.id, payload);
    setRefundSubmitting(true);
    setError('');
    let refundRequested = false;
    try {
      const executedRefund = await executeDirectPatientRefund(payload, refundAttempt.key);
      refundRequested = true;
      window.sessionStorage.removeItem(refundAttempt.keyName);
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

  async function refreshAfterServiceBooking({ patient: bookedPatient } = {}) {
    const refreshSelectedPatient = Boolean(patient?.id && patient.id === bookedPatient?.id);
    try {
      const [rows, paymentRows, patientBillRows] = await Promise.all([
        fetchBillingRecords(),
        canViewPayments ? fetchPatientPayments() : Promise.resolve(dashboardPayments),
        refreshSelectedPatient ? fetchPatientBills(bookedPatient.id) : Promise.resolve(null),
      ]);
      setBillingRecords(rows);
      setDashboardPayments(paymentRows);
      if (refreshSelectedPatient) {
        setBills(patientBillRows);
        setPatientPayments(paymentRows.filter((payment) => payment.patientId === bookedPatient.id));
      }
      setBillingRecordsLoading(false);
    } catch (failure) {
      setError(
        failure.message || 'Service orders were created, but invoices could not be refreshed.'
      );
    } finally {
      setBillingRecordsLoading(false);
    }
  }

  async function collectPayment(event) {
    event.preventDefault();
    const bill = outstandingBills.find((item) => item.id === paymentBillId);
    const amount = Number(paymentAmount);
    if (
      activePaymentIsIpd &&
      (paymentIpdDetailsLoading || !paymentIpdDetails || paymentIpdDetailsError)
    ) {
      setError(
        paymentIpdDetailsError ||
          'Wait for the current IPD balance to refresh before collecting payment.'
      );
      return;
    }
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
      const payment = await recordPatientPayment(bill.id, payload, paymentAttempt.current.key);
      paymentAttempt.current = null;
      let successMessage = 'Payment recorded.';
      if (payment?.id) {
        try {
          const receipt = await fetchPatientReceiptByPayment(payment.id);
          successMessage = receipt?.receiptNumber
            ? `Payment recorded. Receipt: ${receipt.receiptNumber}`
            : 'Payment recorded, but the receipt reference is not available yet.';
        } catch (receiptFailure) {
          successMessage = `Payment recorded, but the receipt reference could not be loaded: ${receiptFailure.message || 'Please check payment history.'}`;
        }
      } else {
        successMessage = 'Payment recorded, but the receipt reference could not be loaded.';
      }
      setPaymentAmount('');
      setReferenceNumber('');
      setPaymentBillId('');
      await refreshBilling();
      setPaymentModalOpen(false);
      onToast?.(successMessage);
    } catch (failure) {
      setError(failure.message || 'Could not record payment.');
    } finally {
      setSubmitting(false);
    }
  }

  async function downloadPaymentReceipt(payment) {
    setReceiptDownloadingPaymentId(payment.id);
    setError('');
    try {
      const receipt = await fetchPatientReceiptForPayment(payment.id);
      if (!receipt?.id) throw new Error('The payment receipt was not found.');
      savePdf(await fetchPatientReceiptPdf(receipt.id, { download: true }));
    } catch (failure) {
      setError(failure.message || 'Payment receipt could not be downloaded.');
    } finally {
      setReceiptDownloadingPaymentId('');
    }
  }

  const selectedPatientName = patient ? getPatientName(patient) : '';
  const activePaymentBill = outstandingBills.find((bill) => bill.id === paymentBillId);
  const activePaymentIsIpd = activePaymentBill?.department === 'IPD';
  useEffect(() => {
    if (!paymentModalOpen || !patient || !activePaymentBill || !activePaymentIsIpd) {
      setPaymentIpdDetails(null);
      setPaymentIpdDetailsLoading(false);
      setPaymentIpdDetailsError('');
      return undefined;
    }

    let active = true;
    setPaymentIpdDetails(null);
    setPaymentIpdDetailsLoading(true);
    setPaymentIpdDetailsError('');

    const loadIpdPaymentDetails = async () => {
      try {
        const chargeIds = new Set(
          (activePaymentBill.items || [])
            .map((item) => item.patientChargeId)
            .filter(Boolean)
            .map(String)
        );
        if (!chargeIds.size) {
          throw new Error('The IPD invoice has no linked patient charges.');
        }

        const charges = await fetchPatientCharges(activePaymentBill.patientId || patient.id);
        const admissionIds = [
          ...new Set(
            charges
              .filter((charge) => chargeIds.has(String(charge.id)) && charge.admissionId)
              .map((charge) => String(charge.admissionId))
          ),
        ];
        if (!admissionIds.length) {
          throw new Error('The IPD invoice could not be linked to an admission.');
        }

        const billId = String(activePaymentBill.id);
        const refreshKey = billId;
        if (!paymentIpdRefreshRef.current.has(refreshKey)) {
          if (!canPostIpdCharges) {
            throw new Error('IPD bill creation permission is required to refresh accrued charges.');
          }
          const accruals = await Promise.all(
            admissionIds.map((admissionId) => postAdmissionAccruedCharges(admissionId))
          );
          if (!accruals.some((accrual) => String(accrual.billId) === billId)) {
            throw new Error('The refreshed IPD balance belongs to a different invoice.');
          }
          const [billRows, invoiceRows] = await Promise.all([
            fetchPatientBills(activePaymentBill.patientId || patient.id),
            fetchBillingRecords(),
          ]);
          if (active) {
            paymentIpdRefreshRef.current.add(refreshKey);
            setBills(billRows);
            setBillingRecords(invoiceRows);
            const refreshedBill = billRows.find((bill) => String(bill.id) === billId);
            if (refreshedBill) setPaymentAmount(String(refreshedBill.outstandingAmount));
          }
        }

        const admissionDetails = await Promise.all(
          admissionIds.map(async (admissionId) => {
            const [ledger, preview] = await Promise.all([
              fetchAdmissionBillingLedger(admissionId, 'RECEPTIONIST'),
              fetchAdmissionBillingPreview(admissionId, 'RECEPTIONIST'),
            ]);
            return { ledger, preview };
          })
        );

        const paymentSummary = summarizeIpdLedger(
          admissionDetails.map(({ ledger }) => ledger),
          billId
        );
        const postedAmounts = admissionDetails.map(({ preview }) => preview.postedIpdCharges);
        const postedIpdCharges = postedAmounts.every(
          (amount) => amount != null && Number.isFinite(Number(amount))
        )
          ? postedAmounts.reduce((total, amount) => total + Number(amount), 0)
          : null;
        if (active) {
          setPaymentIpdDetails({
            postedIpdCharges,
            ...paymentSummary,
          });
        }
      } catch (failure) {
        if (active) {
          setPaymentIpdDetailsError(failure.message || 'IPD payment details could not be loaded.');
        }
      } finally {
        if (active) setPaymentIpdDetailsLoading(false);
      }
    };

    loadIpdPaymentDetails();
    return () => {
      active = false;
    };
  }, [activePaymentBill, activePaymentIsIpd, canPostIpdCharges, paymentModalOpen, patient]);

  const dueInvoicesCount = invoiceRows.filter(
    (invoice) =>
      String(invoice.status || '').toUpperCase() === 'ISSUED' &&
      Number(invoice.outstandingAmount) > 0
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
              <button
                type="button"
                className="billing-group-pill"
                key={label}
                disabled={!['Lab services', 'Radiology services'].includes(label)}
                onClick={() =>
                  setServiceBookingType(label === 'Lab services' ? 'LAB' : 'RADIOLOGY')
                }
              >
                <Icon aria-hidden="true" />
                {label}
              </button>
            ))}
          </div>
          <button
            type="button"
            className="billing-group-pill billing-collect-payment"
            disabled={!canCollectPayments || !dueInvoicesCount}
            onClick={openPatientSearchForPayment}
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

      {paymentModalOpen && (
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
              <div className="billing-field billing-field-full billing-patient-search">
                <label htmlFor="payment-patient-search">Search patient</label>
                <input
                  id="payment-patient-search"
                  type="search"
                  value={patientSearchQuery}
                  onChange={(event) => {
                    setPatientSearchQuery(event.target.value);
                    setPatientSearchResults([]);
                    setError('');
                  }}
                  placeholder="Patient name, UHID, or mobile"
                  autoComplete="off"
                />
                {patientSearchLoading && (
                  <p className="billing-state" role="status">Searching patients…</p>
                )}
                {!patientSearchLoading && patientSearchResults.length > 0 && (
                  <div className="billing-patient-search-results" role="listbox" aria-label="Patients">
                    {patientSearchResults.map((result) => (
                      <button
                        type="button"
                        role="option"
                        aria-selected="false"
                        key={result.id}
                        onClick={() => choosePatientForPayment(result)}
                      >
                        <strong>{getPatientName(result)}</strong>
                        <span>{result.uhid || result.mobileNumber || result.id}</span>
                      </button>
                    ))}
                  </div>
                )}
                {!patientSearchLoading &&
                  patientSearchQuery.trim().length >= 2 &&
                  !patientSearchResults.length &&
                  (!patient || patientSearchQuery.trim() !== selectedPatientName) && (
                    <p className="billing-state" role="status">No matching patients found.</p>
                  )}
              </div>

              {patient && patientSearchQuery.trim() === selectedPatientName && (
                <div className="billing-selected-invoice">
                  <span className="billing-selected-invoice-icon">
                    <CreditCard aria-hidden="true" />
                  </span>
                  <div>
                    <strong>{selectedPatientName}</strong>
                    <span>{activePaymentBill
                      ? `${activePaymentBill.billNumber || activePaymentBill.id}${
                          activePaymentBill.items?.[0]?.serviceNameSnapshot
                            ? ` · ${activePaymentBill.items[0].serviceNameSnapshot}`
                            : ''
                        }`
                      : 'Patient selected'}</span>
                  </div>
                  {activePaymentBill && (
                    <div className="billing-selected-invoice-balance">
                      <span>{activePaymentIsIpd ? 'Current balance due' : 'Balance due'}</span>
                      <strong>{money(activePaymentBill.outstandingAmount)}</strong>
                    </div>
                  )}
                </div>
              )}

              {paymentIpdDetailsLoading && (
                <p className="billing-state" role="status">
                  Loading IPD billing details…
                </p>
              )}
              {paymentIpdDetailsError && (
                <div className="billing-error" role="alert">
                  <AlertCircle aria-hidden="true" />
                  <span>{paymentIpdDetailsError}</span>
                </div>
              )}
              {paymentIpdDetails && (
                <section className="billing-ipd-payment-details" aria-label="IPD payment breakdown">
                  <h3>IPD billing breakdown</h3>
                  <dl>
                    <div>
                      <dt>IPD running bill (posted)</dt>
                      <dd>
                        {paymentIpdDetails.postedIpdCharges == null
                          ? '—'
                          : money(paymentIpdDetails.postedIpdCharges)}
                      </dd>
                    </div>
                    <div>
                      <dt>Advance allocated to this bill</dt>
                      <dd>{paymentIpdDetails.advanceAllocated}</dd>
                    </div>
                    <div>
                      <dt>Previous payments</dt>
                      <dd>{paymentIpdDetails.previousPayments}</dd>
                    </div>
                    {paymentIpdDetails.hasUnappliedDeposit && (
                      <div>
                        <dt>Unapplied advance (not deducted)</dt>
                        <dd>{paymentIpdDetails.unappliedDeposit}</dd>
                      </div>
                    )}
                  </dl>
                </section>
              )}

              {error && (
                <div className="billing-error" role="alert">
                  <AlertCircle aria-hidden="true" />
                  <span>{error}</span>
                </div>
              )}

              {patient && patientSearchQuery.trim() !== selectedPatientName ? (
                <p className="billing-state" role="status">
                  Select a patient to load their outstanding bills.
                </p>
              ) : !patient ? (
                <p className="billing-state" role="status">
                  Search by patient name, UHID, or mobile to continue.
                </p>
              ) : loading ? (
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
                        (activePaymentIsIpd &&
                          (paymentIpdDetailsLoading ||
                            !paymentIpdDetails ||
                            Boolean(paymentIpdDetailsError))) ||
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

        {runningIpdBillsError && (
          <p className="billing-error" role="alert">
            <AlertCircle aria-hidden="true" />
            <span>IPD invoice details could not be refreshed: {runningIpdBillsError}</span>
          </p>
        )}

        <div className="billing-directory-toolbar">
          <div className="billing-filter-pills" role="group" aria-label="Filter invoices">
            {[
              { id: 'ALL', label: 'All bills' },
              {
                id: 'DUE',
                label: 'Due',
                count: invoiceRows.filter(
                  (invoice) =>
                    String(invoice.status || '').toUpperCase() === 'ISSUED' &&
                    invoice.paymentStatus === 'DUE'
                ).length,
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
                      <span className="billing-transfer-amount">
                        <strong>{money(invoice.grandTotal)}</strong>
                        {transferHistoryByInvoiceId[invoice.id]?.length > 0 && (
                          <button
                            type="button"
                            className="billing-transfer-amount-icon"
                            aria-label="Show old and new room rates"
                            aria-haspopup="dialog"
                            aria-expanded={transferRatePopup?.invoiceId === invoice.id}
                            onClick={(event) => {
                              if (transferRatePopup?.invoiceId === invoice.id) {
                                setTransferRatePopup(null);
                              } else {
                                setRunningBillPopup(null);
                                setTransferRatePopup({
                                  invoiceId: invoice.id,
                                  anchorEl: event.currentTarget,
                                  transfers: transferHistoryByInvoiceId[invoice.id],
                                });
                              }
                            }}
                          >
                            <ArrowLeftRight />
                          </button>
                        )}
                        {transferRatePopup?.invoiceId === invoice.id && (
                          <Popover
                            open
                            anchorEl={transferRatePopup.anchorEl}
                            onClose={() => setTransferRatePopup(null)}
                            anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
                            transformOrigin={{ vertical: 'top', horizontal: 'left' }}
                          >
                            <div
                              className="billing-transfer-rate-popup"
                              role="dialog"
                              aria-label="Old and new room rates"
                            >
                              {transferRatePopup.transfers.some(
                                (transfer) => transfer.bedStayRateIssue === 'financial-review-required'
                              ) && (
                                <p className="billing-transfer-rate-warning" role="alert">
                                  Financial review required: posted bed allocations do not match billed charges.
                                  Rates are withheld until the charges are reviewed.
                                </p>
                              )}
                              {transferRatePopup.transfers.some(
                                (transfer) => transfer.bedStayRateIssue === 'unavailable'
                              ) && (
                                <p className="billing-transfer-rate-warning" role="status">
                                  Bed-stay rates could not be loaded; transfer history is still available.
                                </p>
                              )}
                              {transferRatePopup.transfers.map((transfer, index) => (
                                <div
                                  className="billing-transfer-rate-item"
                                  key={`${transfer.transferredAt}-${index}`}
                                >
                                  <span>
                                    Old room rate: {formatTransferRoomRate(transfer.oldBed)}
                                  </span>
                                  <ArrowLeftRight aria-hidden="true" />
                                  <span>
                                    New room rate: {formatTransferRoomRate(transfer.newBed)}
                                  </span>
                                </div>
                              ))}
                            </div>
                          </Popover>
                        )}
                        {invoice.runningIpdBills.map(
                          ({ admissionId, preview, accrual, paymentSummary }) => (
                            <span className="billing-running-ipd-action" key={admissionId}>
                              <button
                                type="button"
                                className="billing-transfer-amount-icon"
                                aria-label="Show running IPD billing details"
                                aria-haspopup="dialog"
                                aria-expanded={
                                  runningBillPopup?.invoiceId === invoice.id &&
                                  runningBillPopup?.admissionId === admissionId
                                }
                                onClick={(event) => {
                                  if (
                                    runningBillPopup?.invoiceId === invoice.id &&
                                    runningBillPopup?.admissionId === admissionId
                                  ) {
                                    setRunningBillPopup(null);
                                  } else {
                                    setTransferRatePopup(null);
                                    setRunningBillPopup({
                                      invoiceId: invoice.id,
                                      admissionId,
                                      anchorEl: event.currentTarget,
                                      preview,
                                      accrual,
                                      paymentSummary,
                                    });
                                  }
                                }}
                              >
                                <ReceiptText aria-hidden="true" />
                              </button>
                              {runningBillPopup?.invoiceId === invoice.id &&
                                runningBillPopup?.admissionId === admissionId && (
                                  <Popover
                                    open
                                    anchorEl={runningBillPopup.anchorEl}
                                    onClose={() => setRunningBillPopup(null)}
                                    anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
                                    transformOrigin={{ vertical: 'top', horizontal: 'left' }}
                                  >
                                    <div
                                      className="billing-running-ipd-popup"
                                      role="dialog"
                                      aria-label="Running IPD billing details"
                                    >
                                      <div className="billing-running-ipd-heading">
                                        <Clock3 aria-hidden="true" />
                                        Running · {formatOccupancyDays(runningBillPopup.preview)}
                                      </div>
                                      <div className="billing-running-ipd-row">
                                        <span>IPD running bill (posted)</span>
                                        <strong>
                                          {runningBillPopup.preview.postedIpdCharges == null
                                            ? '—'
                                            : money(runningBillPopup.preview.postedIpdCharges)}
                                        </strong>
                                      </div>
                                      <div className="billing-running-ipd-row">
                                        <span>Current accrued occupancy charges</span>
                                        <strong>
                                          {runningBillPopup.accrual
                                            .currentAccruedOccupancyCharges == null
                                            ? '—'
                                            : money(
                                                runningBillPopup.accrual
                                                  .currentAccruedOccupancyCharges
                                              )}
                                        </strong>
                                      </div>
                                      <div className="billing-running-ipd-row">
                                        <span>Advance allocated</span>
                                        <strong>
                                          {runningBillPopup.paymentSummary.advanceAllocated}
                                        </strong>
                                      </div>
                                      <div className="billing-running-ipd-row">
                                        <span>Previous payments</span>
                                        <strong>
                                          {runningBillPopup.paymentSummary.previousPayments}
                                        </strong>
                                      </div>
                                    </div>
                                  </Popover>
                                )}
                            </span>
                          )
                        )}
                      </span>
                    </td>
                    <td
                      className={
                        Number(invoice.outstandingAmount) > 0
                          ? 'billing-row-due'
                          : 'billing-row-zero'
                      }
                    >
                      {money(invoice.outstandingAmount)}
                    </td>
                    <td>
                      <span
                        className={`billing-status ${
                          invoice.displayPaymentStatus === 'CANCELLED'
                            ? 'cancelled'
                            : invoice.paymentStatus === 'PAID'
                            ? 'paid'
                            : invoice.paymentStatus === 'PARTIAL'
                              ? 'partial'
                              : 'unpaid'
                        }`}
                      >
                        <i aria-hidden="true" />
                        {invoice.displayPaymentStatus === 'CANCELLED'
                          ? 'Cancelled'
                          : invoice.paymentStatus === 'DUE'
                            ? 'Due'
                            : invoice.paymentStatus === 'PARTIAL'
                              ? 'Partial'
                              : 'Paid'}
                      </span>
                    </td>
                    <td>
                      <div className="billing-bill-actions">
                        {String(invoice.status || '').toUpperCase() === 'ISSUED' &&
                          invoice.paymentStatus !== 'PAID' && (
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
                          {invoice.paymentStatus === 'PAID' ? (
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
                          {['SUCCESS', 'COMPLETED'].includes(
                            String(payment.status || '').toUpperCase()
                          ) &&
                            payment.paidAt && (
                              <button
                                type="button"
                                className="billing-icon-action"
                                aria-label={`Download receipt for ${patientName}`}
                                title="Download payment receipt"
                                disabled={receiptDownloadingPaymentId === payment.id}
                                onClick={() => void downloadPaymentReceipt(payment)}
                              >
                                <Download aria-hidden="true" />
                              </button>
                            )}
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
      <BookLaboratoryServiceModal
        open={serviceBookingType === 'LAB'}
        onClose={() => setServiceBookingType('')}
        onBooked={refreshAfterServiceBooking}
        onToast={onToast}
      />
      <BookRadiologyServiceModal
        open={serviceBookingType === 'RADIOLOGY'}
        onClose={() => setServiceBookingType('')}
        onBooked={refreshAfterServiceBooking}
        onToast={onToast}
      />
    </section>
  );
}
