import '../styles/BillingPayments.css';

import { useRef, useMemo, useState, useEffect } from 'react';
import {
  X,
  Search,
  RotateCcw,
  CreditCard,
  AlertCircle,
} from 'lucide-react';

import { fetchPatientDirectory } from '../../patients/services/patientApi';
import { hasSessionPermission } from '../../../../../services/sessionManager';
import {
  fetchRefundMethods,
  requestPatientRefund,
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
  new Intl.NumberFormat(undefined, { style: 'currency', currency: 'INR' }).format(
    Number(value) || 0
  );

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
  const [recordsFilter, setRecordsFilter] = useState('ALL');
  const [recordsSearch, setRecordsSearch] = useState('');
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
  const autoSelectBillRef = useRef(false);

  const canCollectPayments = hasSessionPermission('RECEPTIONIST', 'PATIENT_PAYMENT_CREATE');
  const canRequestRefunds =
    hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_REQUEST') &&
    hasSessionPermission('RECEPTIONIST', 'PATIENT_REFUND_VIEW') &&
    hasSessionPermission('RECEPTIONIST', 'PATIENT_PAYMENT_VIEW');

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
  }, []);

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
          autoSelectBillRef.current = false;
          const firstDue = billRows.find((b) => Number(b.outstandingAmount) > 0);
          if (firstDue) {
            setPaymentBillId(firstDue.id);
            setPaymentAmount(String(firstDue.outstandingAmount));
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
    if (!patient || !refundOpen || !canRequestRefunds) return undefined;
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
  }, [patient, refundOpen, canRequestRefunds]);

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

  const patientBillingSummaries = useMemo(() => {
    const summaries = new Map();
    billingRecords.forEach((bill) => {
      const patientId = bill.patientId || '';
      const patientMrn = bill.patientMrn || patientDetails[patientId]?.uhid || '';
      const key = patientId || patientMrn || bill.id;
      const summary = summaries.get(key) ?? {
        key,
        patientId,
        patientMrn,
        patientDisplayId: patientMrn || patientId || '—',
        patientName: patientDetails[patientId]?.name || bill.patientName || 'Name unavailable',
        totalBills: 0,
        totalAmount: 0,
        paidAmount: 0,
        dueAmount: 0,
      };
      summary.totalBills += 1;
      summary.totalAmount += Number(bill.grandTotal) || 0;
      summary.paidAmount += Number(bill.paidAmount) || 0;
      summary.dueAmount += Number(bill.outstandingAmount) || 0;
      summaries.set(key, summary);
    });
    return [...summaries.values()].map((summary) => ({
      ...summary,
      status: summary.dueAmount <= 0 ? 'PAID' : summary.paidAmount > 0 ? 'PARTIAL' : 'DUE',
    }));
  }, [billingRecords, patientDetails]);

  const filteredBillingSummaries = useMemo(() => {
    const query = recordsSearch.trim().toLowerCase();
    return patientBillingSummaries.filter((summary) => {
      if (recordsFilter === 'DUE' && summary.status === 'PAID') return false;
      if (recordsFilter === 'PAID' && summary.status !== 'PAID') return false;
      if (!query) return true;
      return (
        summary.patientName.toLowerCase().includes(query) ||
        summary.patientDisplayId.toLowerCase().includes(query)
      );
    });
  }, [patientBillingSummaries, recordsFilter, recordsSearch]);

  function selectPatient(summary, { openPayment = false } = {}) {
    if (!summary.patientId) return;
    autoSelectBillRef.current = openPayment;
    setPatient({
      id: summary.patientId,
      firstName: summary.patientName,
      uhid: summary.patientMrn,
    });
    setBills([]);
    setPaymentBillId('');
    setPaymentAmount('');
    setRefundOpen(false);
    setRefundDraft(null);
    setPaymentModalOpen(openPayment);
  }

  function clearSelectedPatient() {
    setPatient(null);
    setBills([]);
    setPaymentBillId('');
    setPaymentAmount('');
    setReferenceNumber('');
    setRefundOpen(false);
    setRefundDraft(null);
    setPaymentModalOpen(false);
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

  function startRefundRequest(payment) {
    setRefundDraft({
      patientPaymentId: payment.id,
      refundMethodId: '',
      amount: payment.remainingRefundableAmount,
      reason: '',
    });
    setError('');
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
    };
    const fingerprint = JSON.stringify(payload);
    if (refundAttempt.current?.fingerprint !== fingerprint) {
      refundAttempt.current = { fingerprint, key: createIdempotencyKey() };
    }
    setRefundSubmitting(true);
    setError('');
    let refundRequested = false;
    try {
      await requestPatientRefund(payload, refundAttempt.current.key);
      refundRequested = true;
      refundAttempt.current = null;
      setRefundDraft(null);
      setPatientRefunds(await fetchPatientRefunds(patient.id));
      onToast?.('Refund request submitted for approval.');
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
      const [billRows, allBillRows] = await Promise.all([
        fetchPatientBills(patient.id),
        fetchBillingRecords(),
      ]);
      setBills(billRows);
      setBillingRecords(allBillRows);
    } catch (failure) {
      setError(failure.message || 'Patient billing records could not be loaded.');
    } finally {
      setLoading(false);
    }
  }

  async function collectPayment(event) {
    event.preventDefault();
    const bill = outstandingBills.find((item) => item.id === paymentBillId);
    if (!bill || !paymentMethodId || Number(paymentAmount) <= 0) return;
    setSubmitting(true);
    setError('');
    try {
      const payload = {
        paymentMethodId,
        amount: Number(paymentAmount),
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

  return (
    <section className="billing-page" aria-labelledby="billing-page-title">
      <header className="billing-page-heading">
        <div>
          <div className="eyebrow">
            RECEPTION WORKSPACE <span className="live-dot" /> BILLING DESK
          </div>
          <h1 id="billing-page-title">Billing &amp; Payments</h1>
          <p>Review patient-wise billing records, collect payments, and request refunds.</p>
        </div>
        {patient && (
          <div className="billing-page-actions">
            {canRequestRefunds && (
              <button
                type="button"
                className="billing-secondary-button"
                onClick={() => {
                  setRefundOpen((prev) => !prev);
                  setRefundDraft(null);
                }}
              >
                <RotateCcw aria-hidden="true" />
                {refundOpen ? 'Close refund panel' : 'Request refund'}
              </button>
            )}
            <button
              type="button"
              className="billing-secondary-button"
              onClick={clearSelectedPatient}
            >
              <X aria-hidden="true" /> Clear selection
            </button>
          </div>
        )}
      </header>

      {error && !paymentModalOpen && (
        <div className="billing-error" role="alert">
          <AlertCircle aria-hidden="true" />
          <span>{error}</span>
        </div>
      )}

      {refundOpen && patient && (
        <article className="billing-payment-card billing-refund-card">
          <header className="billing-card-heading">
            <div>
              <span className="billing-card-kicker">REFUND REQUEST</span>
              <h2>Request refund for {selectedPatientName}</h2>
              <p>Select a completed payment with an available refundable balance.</p>
            </div>
            <button
              type="button"
              className="billing-close-button"
              aria-label="Close refund panel"
              onClick={() => {
                setRefundOpen(false);
                setRefundDraft(null);
              }}
            >
              <X aria-hidden="true" />
            </button>
          </header>

          {refundLoading ? (
            <p className="billing-state">Loading payments and refund methods…</p>
          ) : refundablePayments.length ? (
            refundDraft ? (
              <form className="billing-refund-form" onSubmit={submitRefundRequest}>
                <div className="billing-refund-form-grid">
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
                    <span>
                      Amount (INR) · max{' '}
                      {money(
                        refundDraft.patientPaymentId
                          ? refundablePayments.find(
                              (row) => row.id === refundDraft.patientPaymentId
                            )?.remainingRefundableAmount
                          : 0
                      )}
                    </span>
                    <input
                      aria-label="Refund amount"
                      type="number"
                      min="0.0001"
                      max={
                        refundablePayments.find((row) => row.id === refundDraft.patientPaymentId)
                          ?.remainingRefundableAmount
                      }
                      step="0.0001"
                      required
                      value={refundDraft.amount}
                      onChange={(event) =>
                        setRefundDraft((draft) => ({ ...draft, amount: event.target.value }))
                      }
                    />
                  </label>

                  <label className="billing-field billing-refund-reason">
                    <span>Reason</span>
                    <input
                      aria-label="Refund reason"
                      maxLength="500"
                      placeholder="Enter reason for refund approval"
                      required
                      value={refundDraft.reason}
                      onChange={(event) =>
                        setRefundDraft((draft) => ({ ...draft, reason: event.target.value }))
                      }
                    />
                  </label>
                </div>

                <div className="billing-refund-actions">
                  <button
                    type="button"
                    className="billing-secondary-button"
                    onClick={() => setRefundDraft(null)}
                  >
                    Back to payments
                  </button>
                  <button
                    type="submit"
                    className="billing-add-button"
                    disabled={
                      !refundDraft.refundMethodId || !refundDraft.reason.trim() || refundSubmitting
                    }
                  >
                    <RotateCcw aria-hidden="true" /> Submit refund request
                  </button>
                </div>
              </form>
            ) : (
              <div className="billing-charge-list">
                <p className="billing-refund-hint">
                  Select the payment for which you want to request a refund.
                </p>
                {refundablePayments.map((payment) => {
                  const bill = bills.find((row) => row.id === payment.patientBillId);
                  return (
                    <div key={payment.id} className="billing-refund-payment-row">
                      <div className="billing-refund-payment-info">
                        <strong>{bill?.billNumber || payment.patientBillId}</strong>
                        <span>
                          Paid {money(payment.amount)} · Refundable{' '}
                          <strong>{money(payment.remainingRefundableAmount)}</strong>
                        </span>
                      </div>
                      <button
                        type="button"
                        className="billing-icon-action"
                        onClick={() => startRefundRequest(payment)}
                      >
                        Select payment
                      </button>
                    </div>
                  );
                })}
              </div>
            )
          ) : (
            <p className="billing-state">
              No completed payments with a refundable balance were found.
            </p>
          )}
        </article>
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
            <header className="billing-payment-dialog-header">
              <div>
                <span className="billing-card-kicker">PAYMENT COLLECTION</span>
                <h2 id="billing-payment-dialog-title">Record payment</h2>
                <p>{selectedPatientName}</p>
              </div>
              <button
                type="button"
                className="billing-secondary-button"
                aria-label="Close payment dialog"
                onClick={() => {
                  setPaymentModalOpen(false);
                  setError('');
                }}
              >
                <X aria-hidden="true" />
              </button>
            </header>

            {error && (
              <div className="billing-error" role="alert">
                <AlertCircle aria-hidden="true" />
                <span>{error}</span>
              </div>
            )}

            {loading ? (
              <p className="billing-state" role="status">Loading outstanding bills…</p>
            ) : outstandingBills.length ? (
              <form className="billing-charge-form" onSubmit={collectPayment}>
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
                <label className="billing-field">
                  <span>Amount (INR)</span>
                  <input
                    required
                    type="number"
                    min="0.01"
                    step="0.01"
                    value={paymentAmount}
                    onChange={(event) => setPaymentAmount(event.target.value)}
                  />
                </label>
                <label className="billing-field">
                  <span>Reference (optional)</span>
                  <input
                    placeholder="Txn / UPI / Card ref"
                    value={referenceNumber}
                    onChange={(event) => setReferenceNumber(event.target.value)}
                  />
                </label>
                <button
                  type="submit"
                  className="billing-add-button"
                  disabled={
                    !canCollectPayments ||
                    !paymentBillId ||
                    !paymentMethodId ||
                    Number(paymentAmount) <= 0 ||
                    submitting
                  }
                >
                  <CreditCard aria-hidden="true" /> Record payment
                </button>
              </form>
            ) : (
              <p className="billing-state" role="status">No outstanding bills for this patient.</p>
            )}
          </section>
        </div>
      )}

      {/* Patient-wise Billing Records Directory */}
      <section
        className="billing-records-card billing-directory-section"
        aria-labelledby="all-billing-records-title"
      >
        <header className="billing-card-heading billing-records-heading">
          <div>
            <span className="billing-card-kicker">BILLING & PAYMENTS</span>
            <h2 id="all-billing-records-title">
              Patient-wise billing records <span>{patientBillingSummaries.length} patients</span>
            </h2>
          </div>

          <div className="billing-directory-controls">
            <div className="billing-filter-pills" role="group" aria-label="Filter billing records">
              {[
                { id: 'ALL', label: 'All' },
                { id: 'DUE', label: 'Due / Partial' },
                { id: 'PAID', label: 'Paid' },
              ].map((tab) => (
                <button
                  key={tab.id}
                  type="button"
                  className={`billing-filter-pill ${recordsFilter === tab.id ? 'active' : ''}`}
                  onClick={() => setRecordsFilter(tab.id)}
                >
                  {tab.label}
                </button>
              ))}
            </div>
            <div className="billing-table-search">
              <Search aria-hidden="true" />
              <input
                type="search"
                value={recordsSearch}
                onChange={(event) => setRecordsSearch(event.target.value)}
                placeholder="Filter by patient or UHID…"
                aria-label="Filter patient-wise billing records"
              />
            </div>
          </div>
        </header>

        {billingRecordsLoading ? (
          <p className="billing-state">Loading billing records…</p>
        ) : (
          <div className="billing-table-wrap">
            <table className="billing-records-table">
              <thead>
                <tr>
                  <th>PATIENT ID</th>
                  <th>PATIENT NAME</th>
                  <th>TOTAL BILLS</th>
                  <th>TOTAL AMOUNT</th>
                  <th>PAID</th>
                  <th>DUE</th>
                  <th>STATUS</th>
                  <th>ACTION</th>
                </tr>
              </thead>
              <tbody>
                {filteredBillingSummaries.map((summary) => (
                  <tr
                    key={summary.key}
                    className={
                      patient?.id === summary.patientId ? 'billing-row-selected' : undefined
                    }
                  >
                    <td>
                      <strong className="billing-bill-id">{summary.patientDisplayId}</strong>
                    </td>
                    <td>
                      <strong>{summary.patientName}</strong>
                    </td>
                    <td>{summary.totalBills}</td>
                    <td>{money(summary.totalAmount)}</td>
                    <td>{money(summary.paidAmount)}</td>
                    <td className={summary.dueAmount > 0 ? 'billing-row-due' : undefined}>
                      <strong>{money(summary.dueAmount)}</strong>
                    </td>
                    <td>
                      <span
                        className={`billing-status ${
                          summary.status === 'PAID'
                            ? 'paid'
                            : summary.status === 'PARTIAL'
                              ? 'partial'
                              : 'unpaid'
                        }`}
                      >
                        <i aria-hidden="true" />
                        {summary.status}
                      </span>
                    </td>
                    <td>
                      <div className="billing-bill-actions">
                        {canCollectPayments && (
                          <button
                            type="button"
                            className="billing-icon-action billing-icon-action-primary"
                            onClick={() => selectPatient(summary, { openPayment: true })}
                            disabled={!summary.patientId}
                            aria-label={`Pay Now for ${summary.patientName}`}
                          >
                            <CreditCard aria-hidden="true" /> Pay Now
                          </button>
                        )}
                        <button
                          type="button"
                          className="billing-icon-action"
                          onClick={() => {
                            selectPatient(summary);
                            setRefundOpen(true);
                          }}
                          disabled={!summary.patientId || !canRequestRefunds}
                          title={
                            !canRequestRefunds
                              ? 'Refund request and payment/refund view permissions are required.'
                              : undefined
                          }
                          aria-label={`Refund for ${summary.patientName}`}
                        >
                          <RotateCcw aria-hidden="true" /> Refund
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
                {!filteredBillingSummaries.length && (
                  <tr>
                    <td colSpan="8" className="billing-empty-cell">
                      No billing records found.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </section>
  );
}
