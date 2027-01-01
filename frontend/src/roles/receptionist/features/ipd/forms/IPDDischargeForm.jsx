import '../../billing/styles/BillingPayments.css';

import React, { useRef, useState, useEffect } from 'react';
import {
  X,
  LogOut,
  MapPin,
  History,
  BedDouble,
  HeartPulse,
  CreditCard,
  BadgeCheck,
  WalletCards,
  ReceiptText,
  IndianRupee,
  AlertCircle,
} from 'lucide-react';

import IPDPatientAdmissionFields from './IPDPatientAdmissionFields';
import { getSessionManager } from '../../../../../services/sessionManager';
import {
  fetchPatientBills,
  fetchPaymentMethods,
  fetchPatientPayments,
  recordPatientPayment,
  fetchPatientFinancialSummary,
} from '../../billing/services/billingApi';
import {
  fetchBed,
  createDischarge,
  fetchAdmissions,
  finalizeDischarge,
  fetchDischargeWorkflow,
  fetchActiveBedAssignment,
  fetchAdmissionBillingLedger,
} from '../services/ipdApi';

function localDischargeTime() {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(new Date());
  const value = (type) => parts.find((part) => part.type === type)?.value || '';
  return `${value('year')}-${value('month')}-${value('day')}T${value('hour')}:${value('minute')}`;
}

function localDateTimeFromInstant(value) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(date);
  const result = (type) => parts.find((part) => part.type === type)?.value || '';
  return `${result('year')}-${result('month')}-${result('day')}T${result('hour')}:${result('minute')}`;
}

function instantFromKolkataLocal(value) {
  if (!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(value)) {
    throw new Error('Discharge date and time are invalid.');
  }
  return new Date(`${value}:00+05:30`).toISOString();
}

function formatClearanceTime(value) {
  if (!value) return '';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  const dateLabel = date.toLocaleDateString('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  });
  const timeLabel = date.toLocaleTimeString('en-US', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
  });
  return `${dateLabel} · ${timeLabel}`;
}

function formatCurrency(value, currency = 'INR') {
  if (value == null || !Number.isFinite(Number(value))) return '—';
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
    maximumFractionDigits: 2,
  }).format(Number(value));
}

function getPaymentStatus(billing) {
  const outstanding =
    billing?.outstandingAmount == null ? Number.NaN : Number(billing.outstandingAmount);
  const paid = billing?.totalPaid == null ? Number.NaN : Number(billing.totalPaid);
  if (Number.isFinite(outstanding) && Number.isFinite(paid)) {
    if (outstanding <= 0) return 'Paid';
    if (paid > 0) return 'Partially paid';
    return 'Due';
  }
  return billing?.status?.replaceAll('_', ' ') || 'Not available';
}

function sumLedgerAmount(entries, predicate = () => true) {
  return (entries || []).reduce((total, entry) => {
    if (!predicate(entry)) return total;
    const amount = Number(entry?.amount);
    return Number.isFinite(amount) ? total + amount : total;
  }, 0);
}

export function IPDDischargeForm({
  sessionRole,
  initialAdmission = null,
  initialPatient = null,
  onCancel = () => {},
  onSubmit = () => {},
  onRefresh = () => {},
  onToast = () => {},
  onOpenBilling,
  onCollectPayment,
}) {
  const [admissionId, setAdmissionId] = useState(() => initialAdmission?.id ?? '');
  const [activeAdmission, setActiveAdmission] = useState(initialAdmission);
  const [assignment, setAssignment] = useState(null);
  const [bed, setBed] = useState(null);
  const [placementLoading, setPlacementLoading] = useState(false);
  const [effectiveDischargeAt, setEffectiveDischargeAt] = useState(localDischargeTime);
  const [dischargeType, setDischargeType] = useState('');
  const [dischargeReason, setDischargeReason] = useState('');
  const [handoverReceivedBy, setHandoverReceivedBy] = useState('');
  const [handoverRelationship, setHandoverRelationship] = useState('');
  const [handoverContactNumber, setHandoverContactNumber] = useState('');
  const [workflow, setWorkflow] = useState(null);
  const [billingLedger, setBillingLedger] = useState(null);
  const [patientFinancials, setPatientFinancials] = useState(null);
  const [paymentActionModal, setPaymentActionModal] = useState('');
  const [actionBills, setActionBills] = useState([]);
  const [actionPayments, setActionPayments] = useState([]);
  const [actionPaymentMethods, setActionPaymentMethods] = useState([]);
  const [actionLoading, setActionLoading] = useState(false);
  const [actionSubmitting, setActionSubmitting] = useState(false);
  const [actionError, setActionError] = useState('');
  const [actionPaymentAmount, setActionPaymentAmount] = useState('');
  const [actionPaymentMethodId, setActionPaymentMethodId] = useState('');
  const [actionPaymentReference, setActionPaymentReference] = useState('');
  const [selectedActionBillIds, setSelectedActionBillIds] = useState([]);
  const [actionSuccess, setActionSuccess] = useState('');
  const paymentAttempts = useRef(new Map());
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const medicalClearance = workflow?.medicalClearance;
  const billingClearance = workflow?.billingClearance;
  const ledgerPaymentsAmount = sumLedgerAmount(billingLedger?.payments, (payment) => {
    const status = String(payment?.status || 'VERIFIED').toUpperCase();
    return ['VERIFIED', 'SUCCESS', 'SUCCESSFUL', 'COMPLETED', 'PAID'].includes(status);
  });
  const totalChargesAmount =
    billingClearance?.totalPatientBill ??
    billingClearance?.totalIpdBill ??
    activeAdmission?.totalCharges ??
    null;
  const paymentsReceivedAmount =
    billingClearance?.totalPaid ??
    activeAdmission?.paidAmount ??
    (billingLedger?.payments ? ledgerPaymentsAmount : null);
  const outstandingAmount =
    billingClearance?.outstandingAmount ?? activeAdmission?.outstandingAmount ?? null;
  const departmentBalances = billingClearance?.departmentBalances?.length
    ? billingClearance.departmentBalances
    : patientFinancials?.departments || [];
  const serviceWiseBillingTotal = departmentBalances.reduce(
    (total, department) => total + Number(department.billedAmount || 0),
    0
  );
  const paymentStatusLabel = getPaymentStatus({
    outstandingAmount,
    totalPaid: paymentsReceivedAmount,
  });
  const medicalStatus = medicalClearance?.status;
  const auth = sessionRole ? getSessionManager(sessionRole).getAuth() : null;
  const currentStaff = auth?.user;
  const currentStaffName =
    [currentStaff?.firstName, currentStaff?.middleName, currentStaff?.lastName]
      .filter(Boolean)
      .join(' ') || 'Not available';
  const currentStaffRole =
    (auth?.selectedRole || sessionRole || '')
      .split('_')
      .map((part) => part.charAt(0) + part.slice(1).toLowerCase())
      .join(' ') || 'Not available';
  const attendingDoctorName =
    activeAdmission?.attendingDoctorName ||
    (medicalClearance?.authorizationType === 'TREATING_DOCTOR' ? medicalClearance.doctorName : '');
  const clearanceRecordedAt = formatClearanceTime(medicalClearance?.decidedAt);
  const medicalStatusLabel =
    medicalStatus === 'APPROVED'
      ? 'Cleared'
      : medicalStatus === 'REJECTED'
        ? 'Rejected'
        : medicalStatus === 'PENDING'
          ? 'Pending'
          : 'Not available';
  const clearanceDescription =
    medicalStatus === 'APPROVED'
      ? 'A treating or authorized covering doctor approved this patient for discharge.'
      : medicalStatus === 'REJECTED'
        ? medicalClearance?.reason || 'Medical clearance requires further review.'
        : medicalStatus === 'PENDING'
          ? medicalClearance?.reason ||
            'A treating or authorized covering doctor must record clearance.'
          : 'Clearance details will appear after the discharge draft is created.';

  function createIdempotencyKey() {
    return (
      globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`
    );
  }

  async function openPaymentAction(action) {
    if (action === 'collect' && onCollectPayment) {
      onCollectPayment();
      return;
    }
    if (!activeAdmission?.patientId) {
      setActionError('Select an active admission before using payment actions.');
      setPaymentActionModal(action);
      return;
    }

    setPaymentActionModal(action);
    setActionError('');
    setActionLoading(true);
    try {
      const patientId = activeAdmission.patientId;
      const [bills, payments, paymentMethods] = await Promise.all([
        fetchPatientBills(patientId),
        fetchPatientPayments(patientId),
        fetchPaymentMethods(),
      ]);
      setActionBills(bills);
      setActionPayments(payments);
      setActionPaymentMethods(paymentMethods);
      const outstandingBills = bills.filter((bill) => Number(bill.outstandingAmount) > 0);
      setSelectedActionBillIds(outstandingBills.map((bill) => bill.id));
      setActionPaymentAmount(
        String(outstandingBills.reduce((total, bill) => total + Number(bill.outstandingAmount), 0))
      );
      setActionSuccess('');
    } catch (requestError) {
      setActionError(requestError.message || 'Payment details could not be loaded.');
    } finally {
      setActionLoading(false);
    }
  }

  function closePaymentAction() {
    setPaymentActionModal('');
    setActionError('');
    setActionSuccess('');
  }

  async function refreshActionData() {
    if (!activeAdmission?.patientId) return;
    const [bills, payments, paymentMethods, workflow, financialSummary, ledger] = await Promise.all(
      [
        fetchPatientBills(activeAdmission.patientId),
        fetchPatientPayments(activeAdmission.patientId),
        fetchPaymentMethods().catch(() => []),
        fetchDischargeWorkflow(admissionId, sessionRole).catch(() => null),
        fetchPatientFinancialSummary(activeAdmission.patientId).catch(() => null),
        fetchAdmissionBillingLedger(admissionId, sessionRole).catch(() => null),
      ]
    );
    setActionBills(bills);
    setActionPayments(payments);
    setActionPaymentMethods(paymentMethods);
    if (workflow) setWorkflow(workflow);
    if (financialSummary) setPatientFinancials(financialSummary);
    if (ledger) setBillingLedger(ledger);
  }

  async function handleCollectPayment(event) {
    event.preventDefault();
    const selectedBills = actionBills.filter(
      (bill) => selectedActionBillIds.includes(bill.id) && Number(bill.outstandingAmount) > 0
    );
    const amount = Number(actionPaymentAmount);
    const selectedOutstanding = selectedBills.reduce(
      (total, bill) => total + Number(bill.outstandingAmount),
      0
    );
    if (
      !selectedBills.length ||
      !actionPaymentMethodId ||
      !Number.isFinite(amount) ||
      amount <= 0
    ) {
      setActionError('Select at least one outstanding bill, payment method, and valid amount.');
      return;
    }
    if (amount > selectedOutstanding) {
      setActionError(
        `Payment amount cannot exceed the selected outstanding total of ${formatCurrency(selectedOutstanding)}.`
      );
      return;
    }
    if (
      !window.confirm(
        `Collect ${formatCurrency(amount)} from ${selectedBills.length} selected outstanding bill${selectedBills.length === 1 ? '' : 's'}?`
      )
    ) {
      return;
    }

    setActionSubmitting(true);
    setActionError('');
    setActionSuccess('');
    let remaining = amount;
    try {
      const successfulPayments = [];
      for (const bill of selectedBills) {
        if (remaining <= 0) break;
        const billOutstanding = Number(bill.outstandingAmount);
        const billAmount = Math.min(remaining, billOutstanding);
        if (billAmount <= 0) continue;
        const payload = {
          paymentMethodId: actionPaymentMethodId,
          amount: billAmount,
          currencyCode: bill.currencyCode || bill.currency_code || 'INR',
          referenceNumber: actionPaymentReference.trim() || null,
        };
        const fingerprint = JSON.stringify([bill.id, payload]);
        let key = paymentAttempts.current.get(fingerprint);
        if (!key) {
          key = createIdempotencyKey();
          paymentAttempts.current.set(fingerprint, key);
        }
        const response = await recordPatientPayment(bill.id, payload, key);
        const status = String(response?.status || '').toUpperCase();
        if (status && !['SUCCESS', 'SUCCESSFUL', 'COMPLETED', 'PAID'].includes(status)) {
          throw new Error(
            `Payment was not successful for bill ${bill.billNumber || bill.id}: ${status}.`
          );
        }
        successfulPayments.push(response);
        remaining -= billAmount;
      }

      await refreshActionData();
      paymentAttempts.current.clear();
      const successMessage = `${successfulPayments.length} payment${successfulPayments.length === 1 ? '' : 's'} collected successfully for ${formatCurrency(amount)}.`;
      setActionSuccess(successMessage);
      setActionPaymentAmount('');
      setActionPaymentReference('');
      setSelectedActionBillIds([]);
      onToast(successMessage);
    } catch (requestError) {
      setActionError(requestError.message || 'Payment could not be recorded.');
    } finally {
      setActionSubmitting(false);
    }
  }

  function handleAdmissionSelection({ admission }) {
    setActiveAdmission(admission);
    setAdmissionId(admission?.id ?? '');
    setAssignment(null);
    setBed(null);
    setWorkflow(null);
    setBillingLedger(null);
    setPatientFinancials(null);
    setEffectiveDischargeAt(localDischargeTime());
    setDischargeType('');
    setDischargeReason('');
    setHandoverReceivedBy('');
    setHandoverRelationship('');
    setHandoverContactNumber('');
    setError('');
  }

  useEffect(() => {
    let active = true;
    if (!admissionId) {
      setAssignment(null);
      setBed(null);
      setPlacementLoading(false);
      return () => {
        active = false;
      };
    }

    setAssignment(null);
    setBed(null);
    setPlacementLoading(true);
    const loadPlacement = async () => {
      try {
        const activeAssignment = await fetchActiveBedAssignment(admissionId, sessionRole);
        if (!active) return;
        setAssignment(activeAssignment);
        if (activeAssignment?.bedId) {
          const currentBed = await fetchBed(activeAssignment.bedId, sessionRole);
          if (active) setBed(currentBed);
        }
      } catch (requestError) {
        if (active) setError(requestError.message || 'Admission placement could not be loaded.');
      } finally {
        if (active) setPlacementLoading(false);
      }
    };
    void loadPlacement();
    return () => {
      active = false;
    };
  }, [activeAdmission?.patientId, admissionId, sessionRole]);

  useEffect(() => {
    let active = true;
    if (!admissionId) {
      return () => {
        active = false;
      };
    }

    async function loadWorkflow() {
      try {
        const currentWorkflow = await fetchDischargeWorkflow(admissionId, sessionRole);
        if (active) {
          setWorkflow(currentWorkflow);
          setDischargeType(currentWorkflow.discharge?.dischargeType || '');
          setDischargeReason(currentWorkflow.discharge?.dischargeReason || '');
          setHandoverReceivedBy(currentWorkflow.discharge?.handoverReceivedBy || '');
          setHandoverRelationship(currentWorkflow.discharge?.handoverRelationship || '');
          setHandoverContactNumber(currentWorkflow.discharge?.handoverContactNumber || '');
          if (currentWorkflow.discharge?.effectiveDischargeAt) {
            setEffectiveDischargeAt(
              localDateTimeFromInstant(currentWorkflow.discharge.effectiveDischargeAt)
            );
          }
        }
      } catch (requestError) {
        if (active && !/discharge not found/i.test(requestError.message || '')) {
          setError(requestError.message || 'Discharge workflow could not be loaded.');
        }
        if (active) setWorkflow(null);
      }
      try {
        const ledger = await fetchAdmissionBillingLedger(admissionId, sessionRole);
        if (active) setBillingLedger(ledger);
      } catch (requestError) {
        if (active) setBillingLedger(null);
      }
      if (activeAdmission?.patientId) {
        try {
          const financialSummary = await fetchPatientFinancialSummary(activeAdmission.patientId);
          if (active) setPatientFinancials(financialSummary);
        } catch (requestError) {
          if (active) setPatientFinancials(null);
        }
      }
    }

    loadWorkflow();
    return () => {
      active = false;
    };
  }, [activeAdmission?.patientId, admissionId, sessionRole]);

  async function handleCreateDraft(event) {
    event.preventDefault();
    if (!admissionId || submitting) return;
    if (
      !effectiveDischargeAt ||
      !dischargeType ||
      !dischargeReason.trim() ||
      !handoverReceivedBy.trim() ||
      !handoverRelationship ||
      !handoverContactNumber.trim()
    ) {
      setError('Complete all required discharge and handover details before creating a draft.');
      return;
    }
    setError('');
    setSubmitting(true);
    try {
      const currentAdmissions = await fetchAdmissions({ status: 'ADMITTED' }, sessionRole);
      if (!currentAdmissions.some((admission) => admission.id === admissionId)) {
        throw new Error('This admission is no longer active.');
      }
      await createDischarge(
        admissionId,
        {
          dischargeType,
          dischargeReason: dischargeReason.trim(),
          handoverReceivedBy: handoverReceivedBy.trim(),
          handoverRelationship,
          handoverContactNumber: handoverContactNumber.trim(),
          effectiveDischargeAt: instantFromKolkataLocal(effectiveDischargeAt),
        },
        ...(sessionRole ? [sessionRole] : [])
      );
      const [nextWorkflow, ledger] = await Promise.all([
        fetchDischargeWorkflow(admissionId, ...(sessionRole ? [sessionRole] : [])),
        fetchAdmissionBillingLedger(admissionId, sessionRole),
      ]);
      setWorkflow(nextWorkflow);
      setBillingLedger(ledger);
      onToast('Discharge draft created.');
    } catch (requestError) {
      setError(requestError.message || 'Discharge draft could not be created.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleFinalize() {
    if (submitting || !workflow?.finalizationEligible || !workflow?.discharge?.id) return;
    setSubmitting(true);
    setError('');
    try {
      const finalized = await finalizeDischarge(
        workflow.discharge.id,
        ...(sessionRole ? [sessionRole] : [])
      );
      onRefresh();
      const refreshedWorkflow = await fetchDischargeWorkflow(
        admissionId,
        ...(sessionRole ? [sessionRole] : [])
      ).catch(() => null);
      if (refreshedWorkflow) setWorkflow(refreshedWorkflow);
      onToast('Discharge completed successfully.');
    } catch (requestError) {
      setError(requestError.message || 'Discharge could not be finalized.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="ipd-admission-drawer-backdrop">
      <div
        className="ipd-admission-drawer ipd-discharge-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="ipd-discharge-title"
        onClick={(event) => event.stopPropagation()}
      >
        <div className="ipd-modal-header">
          <div className="ipd-modal-title-group">
            <span className="ipd-modal-icon">
              <BedDouble size={18} />
            </span>
            <div>
              <h3 id="ipd-discharge-title" className="ipd-modal-title">
                Discharge patient
              </h3>
            </div>
          </div>
          <button type="button" className="ipd-modal-close" aria-label="Close" onClick={onCancel}>
            <X size={16} />
          </button>
        </div>

        <form className="ipd-modal-body ipd-discharge-modal-body" onSubmit={handleCreateDraft}>
          <IPDPatientAdmissionFields
            sessionRole={sessionRole}
            initialAdmission={initialAdmission}
            initialPatient={initialPatient}
            onSelectionChange={handleAdmissionSelection}
          />
          <div className="ipd-discharge-clearance-grid">
            <section
              className="ipd-discharge-location"
              aria-labelledby="ipd-discharge-location-title"
            >
              <h4 id="ipd-discharge-location-title">
                <MapPin size={15} /> Discharge patient from
              </h4>
              {placementLoading ? (
                <p role="status">Loading current ward, room and bed…</p>
              ) : (
                <dl className="ipd-discharge-location-grid">
                  <div>
                    <span>Ward - {bed?.wardName || bed?.wardId}</span>
                  </div>
                  <div>
                    <span>Room - {bed?.roomNumber || bed?.roomId}</span>
                  </div>
                  <div>
                    <span>Bed - {bed?.bedNumber || bed?.id} </span>
                  </div>
                </dl>
              )}
            </section>

            <section
              className="ipd-medical-clearance"
              aria-labelledby="ipd-medical-clearance-title"
            >
              <div className="ipd-medical-clearance-header">
                <div className="ipd-medical-clearance-heading">
                  <span className="ipd-medical-clearance-icon">
                    <HeartPulse size={18} />
                  </span>
                  <div>
                    <div className="ipd-medical-clearance-title-row">
                      <h4 id="ipd-medical-clearance-title">
                        <span>
                          {medicalStatus === 'APPROVED'
                            ? 'Medical clearance recorded'
                            : medicalStatus === 'REJECTED'
                              ? 'Medical clearance requires review'
                              : medicalStatus === 'PENDING'
                                ? 'Medical clearance pending'
                                : 'Medical clearance not loaded'}
                        </span>
                      </h4>
                    </div>
                  </div>
                </div>
                <span
                  className={`ipd-medical-clearance-status ${medicalStatus === 'APPROVED' ? 'is-cleared' : medicalStatus === 'REJECTED' ? 'is-rejected' : 'is-pending'}`}
                >
                  <span />
                  {medicalStatusLabel}
                </span>
              </div>
              <div
                className={`ipd-medical-clearance-record ${medicalStatus === 'APPROVED' ? 'is-cleared' : ''}`}
              >
                <div className="ipd-medical-clearance-content">
                  <p>{clearanceDescription}</p>
                  <div className="ipd-medical-clearance-meta">
                    <span>
                      <strong>ATTENDING DOCTOR</strong>
                      <strong>{attendingDoctorName || '—'}</strong>
                    </span>
                    <span>
                      <strong>CLEARANCE BY</strong>
                      <strong>{medicalClearance?.doctorName || '—'}</strong>
                    </span>
                    <span>
                      <strong>RECORDED</strong>
                      <strong>{clearanceRecordedAt || '—'}</strong>
                    </span>
                  </div>
                </div>
              </div>
            </section>
          </div>

          <section
            className="ipd-financial-verification"
            aria-labelledby="ipd-financial-verification-title"
          >
            <header className="ipd-financial-verification-header">
              <div className="ipd-medical-clearance-heading">
                <span className="ipd-financial-verification-icon">
                  <WalletCards size={18} />
                </span>
                <div>
                  <div className="ipd-medical-clearance-title-row">
                    <h4 id="ipd-financial-verification-title">Patient Financial Verification</h4>
                  </div>
                  <p>Read-only complete financial summary across all hospital services.</p>
                </div>
              </div>
              <span
                className={`ipd-financial-status ${paymentStatusLabel === 'Paid' ? 'is-paid' : paymentStatusLabel === 'Partially paid' ? 'is-partial' : ''}`}
              >
                <span />
                {paymentStatusLabel}
              </span>
            </header>
            <div className="ipd-financial-verification-body">
              <div className="ipd-financial-summary">
                <div className="ipd-financial-outstanding">
                  <span>
                    <IndianRupee size={12} /> OUTSTANDING DUE
                  </span>
                  <small>Amount you need to settle</small>
                  <strong>{formatCurrency(outstandingAmount)}</strong>
                </div>

                <h5 className="ipd-payment-summary-title">Department-wise Billing</h5>
                <table className="ipd-service-billing-table" aria-label="Department-wise billing">
                  <thead>
                    <tr>
                      <th>Department</th>
                      <th>Billed</th>
                      <th>Paid</th>
                      <th>Due</th>
                      <th>Refund</th>
                    </tr>
                  </thead>

                  <tbody>
                    {departmentBalances.length ? (
                      departmentBalances.map((department, index) => (
                        <tr
                          key={`${department.department}-${index}`}
                          style={{ borderBottom: '1px solid #f1f5f9' }}
                        >
                          <td
                            style={{
                              padding: '6px 10px',
                              fontSize: '12px',
                              color: '#1e293b',
                              textAlign: 'left',
                              lineHeight: 1.3,
                            }}
                          >
                            {department.department.replaceAll('_', ' ')}
                          </td>
                          <td>{formatCurrency(department.billedAmount)}</td>
                          <td>{formatCurrency(department.paidAmount)}</td>
                          <td>{formatCurrency(department.outstandingAmount)}</td>
                          <td>{formatCurrency(department.refundAmount)}</td>
                        </tr>
                      ))
                    ) : (
                      <tr>
                        <td
                          className="ipd-service-billing-empty"
                          colSpan={5}
                          style={{
                            padding: '10px',
                            fontSize: '12px',
                            color: '#64748b',
                            textAlign: 'center',
                          }}
                        >
                          {billingClearance
                            ? 'No department invoice balances are available.'
                            : 'Authoritative department totals are not available.'}
                        </td>
                      </tr>
                    )}
                  </tbody>
                </table>
                <div
                  className="ipd-service-billing-total"
                  role="group"
                  aria-label="Service-wise billing total"
                >
                  <span>Total</span>
                  <strong>{formatCurrency(serviceWiseBillingTotal)}</strong>
                </div>
              </div>
              <aside className="ipd-financial-actions-card" aria-label="Patient payment actions">
                <h5 className="ipd-payment-summary-title">Financial summary</h5>
                <dl className="ipd-financial-breakdown">
                  <div className="is-important">
                    <dt>
                      <ReceiptText size={12} /> Total Bill Amount
                    </dt>
                    <dd>
                      {formatCurrency(billingClearance?.totalPatientBill ?? totalChargesAmount)}
                    </dd>
                  </div>
                  <div className="is-important">
                    <dt>
                      <BadgeCheck size={12} /> Total Paid
                    </dt>
                    <dd>{formatCurrency(paymentsReceivedAmount)}</dd>
                  </div>
                  <div className="is-important">
                    <dt>
                      <IndianRupee size={12} /> Outstanding Due
                    </dt>
                    <dd>{formatCurrency(outstandingAmount)}</dd>
                  </div>
                  <div>
                    <dt>Refunds</dt>
                    <dd>{formatCurrency(billingClearance?.totalRefund)}</dd>
                  </div>
                  <div>
                    <dt>Advance received</dt>
                    <dd>{formatCurrency(billingClearance?.advanceReceived)}</dd>
                  </div>
                  <div>
                    <dt>Unapplied advance</dt>
                    <dd>{formatCurrency(billingClearance?.unappliedAdvance)}</dd>
                  </div>
                  {billingClearance?.outstandingInvoices?.length > 0 && (
                    <div className="is-important">
                      <dt>Invoices blocking discharge</dt>
                      <dd>
                        {billingClearance.outstandingInvoices
                          .map(
                            (invoice) =>
                              `${invoice.billNumber} (${invoice.department}): ${formatCurrency(invoice.outstandingAmount)}`
                          )
                          .join('; ')}
                      </dd>
                    </div>
                  )}
                </dl>
                <h5>Payment actions</h5>
                <div
                  style={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(2, minmax(0, 1fr))',
                    gap: '4px',
                  }}
                >
                  <button
                    type="button"
                    onClick={() => openPaymentAction('payment-history')}
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      gap: '4px',
                      minWidth: 0,
                      padding: '8px 5px',
                      fontSize: '10px',
                      lineHeight: 1.2,
                      whiteSpace: 'nowrap',
                    }}
                  >
                    <History size={12} strokeWidth={2.2} /> Payment history
                  </button>
                  <button
                    type="button"
                    onClick={() => openPaymentAction('collect')}
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      gap: '4px',
                      minWidth: 0,
                      padding: '8px 5px',
                      fontSize: '10px',
                      lineHeight: 1.2,
                      whiteSpace: 'nowrap',
                    }}
                  >
                    <CreditCard size={12} strokeWidth={2.2} /> Collect payment
                  </button>
                </div>
              </aside>
            </div>
          </section>

          <section
            className="ipd-discharge-form"
            role="region"
            aria-labelledby="ipd-discharge-details-title"
          >
            <h4 id="ipd-discharge-details-title">Discharge details</h4>
            <div className="ipd-discharge-field">
              <label htmlFor="discharge-date">
                Discharge date <span aria-hidden="true">*</span>
              </label>
              <input
                id="discharge-date"
                type="date"
                required
                value={effectiveDischargeAt.slice(0, 10)}
                onChange={(event) =>
                  setEffectiveDischargeAt(
                    (current) => `${event.target.value}T${current.slice(11, 16)}`
                  )
                }
              />
            </div>
            <div className="ipd-discharge-field">
              <label htmlFor="discharge-time">
                Discharge time <span aria-hidden="true">*</span>
              </label>
              <input
                id="discharge-time"
                type="time"
                required
                value={effectiveDischargeAt.slice(11, 16)}
                onChange={(event) =>
                  setEffectiveDischargeAt(
                    (current) => `${current.slice(0, 10)}T${event.target.value}`
                  )
                }
              />
            </div>
            <div className="ipd-discharge-field">
              <label htmlFor="discharge-type">
                Discharge type <span aria-hidden="true">*</span>
              </label>
              <select
                id="discharge-type"
                required
                value={dischargeType}
                onChange={(event) => setDischargeType(event.target.value)}
              >
                <option value="">Select discharge type</option>
                <option value="NORMAL">Normal Discharge</option>
                <option value="DOR">Discharge on Request (DOR)</option>
                <option value="DAMA_LAMA">Against Medical Advice (DAMA/LAMA)</option>
                <option value="REFERRED_TO_ANOTHER_HOSPITAL">Referred to Another Hospital</option>
                <option value="ABSCONDED">Absconded</option>
                <option value="DEATH">Death</option>
              </select>
            </div>
            <div className="ipd-discharge-field ipd-discharge-reason">
              <label htmlFor="discharge-reason">
                Discharge reason <span aria-hidden="true">*</span>
              </label>
              <textarea
                id="discharge-reason"
                required
                maxLength={4000}
                value={dischargeReason}
                onChange={(event) => setDischargeReason(event.target.value)}
              />
            </div>
          </section>

          <section className="ipd-handover-information" aria-labelledby="ipd-handover-title">
            <header className="ipd-handover-header">
              <h4 id="ipd-handover-title">Handover information</h4>
              <span className={currentStaff?.id ? 'is-verified' : ''}>
                {currentStaff?.id ? 'STAFF IDENTITY VERIFIED' : 'IDENTITY UNAVAILABLE'}
              </span>
            </header>
            <div className="ipd-handover-staff">
              <span>Handed over by</span>
              <strong>
                {currentStaffName} · {currentStaffRole}
              </strong>
            </div>
            <div className="ipd-handover-fields">
              <div className="ipd-discharge-field">
                <label htmlFor="handover-received-by">
                  Received by <span aria-hidden="true">*</span>
                </label>
                <input
                  id="handover-received-by"
                  required
                  maxLength={200}
                  value={handoverReceivedBy}
                  onChange={(event) => setHandoverReceivedBy(event.target.value)}
                />
              </div>
              <div className="ipd-discharge-field">
                <label htmlFor="handover-relationship">
                  Relationship <span aria-hidden="true">*</span>
                </label>
                <select
                  id="handover-relationship"
                  required
                  value={handoverRelationship}
                  onChange={(event) => setHandoverRelationship(event.target.value)}
                >
                  <option value="">Select relationship</option>
                  <option value="SELF">Self</option>
                  <option value="SPOUSE">Spouse</option>
                  <option value="PARENT">Parent</option>
                  <option value="CHILD">Child</option>
                  <option value="SIBLING">Sibling</option>
                  <option value="RELATIVE">Relative</option>
                  <option value="FRIEND">Friend</option>
                  <option value="OTHER">Other</option>
                </select>
              </div>
              <div className="ipd-discharge-field">
                <label htmlFor="handover-contact-number">
                  Contact number <span aria-hidden="true">*</span>
                </label>
                <input
                  id="handover-contact-number"
                  type="tel"
                  required
                  maxLength={30}
                  value={handoverContactNumber}
                  onChange={(event) => setHandoverContactNumber(event.target.value)}
                />
              </div>
            </div>
          </section>

          {error && <div role="alert">{error}</div>}
          {workflow?.blockers?.length > 0 && (
            <div className="ipd-discharge-blockers" role="alert">
              <strong>Discharge blocked</strong>
              <ul>
                {workflow.blockers.map((blocker) => (
                  <li key={blocker}>
                    {blocker === 'IPD_MEDICAL_CLEARANCE_REQUIRED'
                      ? 'Medical clearance is required.'
                      : blocker === 'IPD_BILLING_SETTLEMENT_REQUIRED'
                        ? 'Billing must be reconciled and fully settled.'
                        : blocker === 'ACTIVE_OCCUPIED_BED_REQUIRED'
                          ? 'An active occupied bed assignment is required.'
                          : blocker.replaceAll('_', ' ').toLowerCase()}
                  </li>
                ))}
              </ul>
            </div>
          )}
          <div className="ipd-modal-footer">
            <button type="button" className="ipd-btn-secondary" onClick={onCancel}>
              Cancel
            </button>
            <button type="submit" className="ipd-btn-primary" disabled={!admissionId || submitting}>
              <LogOut size={15} /> Create discharge draft
            </button>
            {workflow?.finalizationEligible && workflow.discharge?.id && (
              <button
                type="button"
                className="ipd-btn-primary"
                onClick={handleFinalize}
                disabled={submitting}
              >
                Complete Discharge
              </button>
            )}
          </div>
        </form>
        {paymentActionModal && (
          <div className="billing-payment-dialog-backdrop">
            <section
              className="billing-payment-dialog"
              role="dialog"
              aria-modal="true"
              aria-labelledby="ipd-payment-action-title"
            >
              <header className="billing-modal-header">
                <div className="billing-modal-title-group">
                  <span className="billing-card-kicker">PATIENT PAYMENT ACTION</span>
                  <h2 id="ipd-payment-action-title">
                    {paymentActionModal === 'payment-history'
                      ? 'Payment history'
                      : 'Collect payment'}
                  </h2>
                  <p>
                    {initialPatient?.firstName
                      ? `${initialPatient.firstName} · ${initialPatient.uhid || ''}`
                      : 'Patient payment records'}
                  </p>
                </div>
                <button
                  type="button"
                  className="billing-modal-icon-btn"
                  aria-label="Close payment action"
                  onClick={closePaymentAction}
                >
                  <X aria-hidden="true" />
                </button>
              </header>

              <div className="billing-modal-body">
                {actionLoading && (
                  <p className="billing-state" role="status">
                    Loading patient payment details…
                  </p>
                )}
                {actionError && (
                  <div className="billing-error" role="alert">
                    <AlertCircle aria-hidden="true" />
                    <span>{actionError}</span>
                  </div>
                )}
                {actionSuccess && (
                  <div className="billing-success" role="status">
                    <BadgeCheck aria-hidden="true" />
                    <span>{actionSuccess}</span>
                  </div>
                )}
                {(paymentActionModal === 'payment-history' || paymentActionModal === 'collect') && (
                  <section className="billing-ipd-payment-details" aria-label="Outstanding bills">
                    <h3>Outstanding bills</h3>
                    {actionBills
                      .filter((bill) => Number(bill.outstandingAmount) > 0)
                      .map((bill) => (
                        <dl key={bill.id}>
                          <div>
                            <dt>{bill.billNumber || bill.id}</dt>
                            <dd>{formatCurrency(bill.outstandingAmount)}</dd>
                          </div>
                        </dl>
                      ))}
                    {!actionLoading &&
                      actionBills.filter((bill) => Number(bill.outstandingAmount) > 0).length ===
                        0 && <p>No outstanding bill amount.</p>}
                    {actionBills.some((bill) => Number(bill.outstandingAmount) > 0) && (
                      <dl>
                        <div>
                          <dt>
                            <strong>Final amount due</strong>
                          </dt>
                          <dd>
                            <strong>
                              {formatCurrency(
                                actionBills.reduce(
                                  (total, bill) =>
                                    total +
                                    (Number(bill.outstandingAmount) > 0
                                      ? Number(bill.outstandingAmount)
                                      : 0),
                                  0
                                )
                              )}
                            </strong>
                          </dd>
                        </div>
                      </dl>
                    )}
                  </section>
                )}

                {paymentActionModal === 'payment-history' && (
                  <section aria-label="Patient payment history">
                    {departmentBalances.length ? (
                      <table
                        style={{ width: '100%', borderCollapse: 'collapse' }}
                        aria-label="Department payment history"
                      >
                        <thead>
                          <tr>
                            <th
                              style={{
                                textAlign: 'left',
                                padding: '10px 8px',
                                borderBottom: '1px solid #e2e8f0',
                              }}
                            >
                              Department
                            </th>
                            <th
                              style={{
                                textAlign: 'right',
                                padding: '10px 8px',
                                borderBottom: '1px solid #e2e8f0',
                              }}
                            >
                              Billed
                            </th>
                            <th
                              style={{
                                textAlign: 'right',
                                padding: '10px 8px',
                                borderBottom: '1px solid #e2e8f0',
                              }}
                            >
                              Paid
                            </th>
                            <th
                              style={{
                                textAlign: 'right',
                                padding: '10px 8px',
                                borderBottom: '1px solid #e2e8f0',
                              }}
                            >
                              Due
                            </th>
                            <th
                              style={{
                                textAlign: 'right',
                                padding: '10px 8px',
                                borderBottom: '1px solid #e2e8f0',
                              }}
                            >
                              Refund
                            </th>
                            <th
                              style={{
                                textAlign: 'left',
                                padding: '10px 8px',
                                borderBottom: '1px solid #e2e8f0',
                              }}
                            >
                              Payment method
                            </th>
                          </tr>
                        </thead>
                        <tbody>
                          {departmentBalances.map((department, index) => {
                            const paymentMethod =
                              department.paymentMethod ||
                              department.paymentMethodName ||
                              [
                                ...new Set(
                                  actionPayments
                                    .map(
                                      (payment) =>
                                        payment.paymentMethodName ||
                                        payment.paymentMethod?.name ||
                                        actionPaymentMethods.find(
                                          (method) => method.id === payment.paymentMethodId
                                        )?.name
                                    )
                                    .filter(Boolean)
                                ),
                              ].join(', ') ||
                              'Not available';
                            return (
                              <tr key={`${department.department}-${index}`}>
                                <td
                                  style={{ padding: '10px 8px', borderBottom: '1px solid #eef2f7' }}
                                >
                                  {String(department.department || 'Uncategorized').replaceAll(
                                    '_',
                                    ' '
                                  )}
                                </td>
                                <td
                                  style={{
                                    textAlign: 'right',
                                    padding: '10px 8px',
                                    borderBottom: '1px solid #eef2f7',
                                  }}
                                >
                                  {formatCurrency(department.billedAmount)}
                                </td>
                                <td
                                  style={{
                                    textAlign: 'right',
                                    padding: '10px 8px',
                                    borderBottom: '1px solid #eef2f7',
                                  }}
                                >
                                  {formatCurrency(department.paidAmount)}
                                </td>
                                <td
                                  style={{
                                    textAlign: 'right',
                                    padding: '10px 8px',
                                    borderBottom: '1px solid #eef2f7',
                                  }}
                                >
                                  {formatCurrency(department.outstandingAmount)}
                                </td>
                                <td
                                  style={{
                                    textAlign: 'right',
                                    padding: '10px 8px',
                                    borderBottom: '1px solid #eef2f7',
                                  }}
                                >
                                  {formatCurrency(department.refundAmount)}
                                </td>
                                <td
                                  style={{ padding: '10px 8px', borderBottom: '1px solid #eef2f7' }}
                                >
                                  {paymentMethod}
                                </td>
                              </tr>
                            );
                          })}
                        </tbody>
                      </table>
                    ) : (
                      <p>No department payment history.</p>
                    )}
                  </section>
                )}

                {paymentActionModal === 'collect' && (
                  <form className="billing-charge-form" onSubmit={handleCollectPayment}>
                    <fieldset
                      className="billing-field billing-field-full"
                      style={{ border: 0, padding: 0, margin: 0 }}
                    >
                      <legend>Outstanding bills</legend>
                      {actionBills
                        .filter((bill) => Number(bill.outstandingAmount) > 0)
                        .map((bill) => (
                          <label
                            key={bill.id}
                            style={{
                              display: 'flex',
                              alignItems: 'center',
                              gap: '8px',
                              marginBottom: '6px',
                            }}
                          >
                            <input
                              type="checkbox"
                              checked={selectedActionBillIds.includes(bill.id)}
                              onChange={(event) =>
                                setSelectedActionBillIds((selected) => {
                                  const next = event.target.checked
                                    ? [...selected, bill.id]
                                    : selected.filter((id) => id !== bill.id);
                                  const nextTotal = actionBills
                                    .filter((item) => next.includes(item.id))
                                    .reduce(
                                      (total, item) => total + Number(item.outstandingAmount || 0),
                                      0
                                    );
                                  setActionPaymentAmount(nextTotal ? String(nextTotal) : '');
                                  return next;
                                })
                              }
                            />
                            <span>
                              {bill.billNumber || bill.id} · due{' '}
                              {formatCurrency(bill.outstandingAmount)}
                            </span>
                          </label>
                        ))}
                    </fieldset>
                    <label className="billing-field billing-field-full">
                      <span>Amount to collect</span>
                      <input
                        required
                        type="number"
                        min="0.01"
                        step="0.01"
                        value={actionPaymentAmount}
                        onChange={(event) => setActionPaymentAmount(event.target.value)}
                      />
                    </label>
                    <label className="billing-field billing-field-full">
                      <span>Payment method</span>
                      <select
                        required
                        value={actionPaymentMethodId}
                        onChange={(event) => setActionPaymentMethodId(event.target.value)}
                      >
                        <option value="">Select payment method</option>
                        {actionPaymentMethods.map((method) => (
                          <option key={method.id} value={method.id}>
                            {method.name}
                          </option>
                        ))}
                      </select>
                    </label>
                    <label className="billing-field billing-field-full">
                      <span>Transaction reference (optional)</span>
                      <input
                        value={actionPaymentReference}
                        onChange={(event) => setActionPaymentReference(event.target.value)}
                      />
                    </label>
                    <div className="billing-modal-footer billing-field-full">
                      <button
                        type="button"
                        className="billing-secondary-button"
                        onClick={closePaymentAction}
                      >
                        Cancel
                      </button>
                      <button
                        type="submit"
                        className="billing-add-button"
                        disabled={
                          actionLoading ||
                          actionSubmitting ||
                          selectedActionBillIds.length === 0 ||
                          !actionPaymentMethodId
                        }
                      >
                        Collect payment
                      </button>
                    </div>
                  </form>
                )}
              </div>
            </section>
          </div>
        )}
      </div>
    </div>
  );
}

export default IPDDischargeForm;
