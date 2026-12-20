import React, { useRef, useState, useEffect } from 'react';
import { X, MapPin, BedDouble, ChevronDown, CheckCircle2, ArrowLeftRight } from 'lucide-react';

import IPDPatientAdmissionFields from './IPDPatientAdmissionFields';
import {
  fetchPaymentMethods,
  recordPatientPayment,
  fetchPatientReceiptByPayment,
} from '../../billing/services/billingApi';
import {
  fetchBed,
  transferBed,
  fetchAvailableBeds,
  fetchBedTransferHistory,
  fetchActiveBedAssignment,
  fetchEffectiveBedPricing,
  fetchAdmissionBillingReconciliation,
} from '../services/ipdApi';

function isPriceReady(pricing) {
  return pricing?.status === 'PRICE_READY' && Boolean(pricing.price);
}

function bedLabel(bed) {
  if (!bed) return 'Current placement unavailable';
  return `${bed.wardName || bed.wardId || 'Ward'} · Room ${bed.roomNumber || '—'} · Bed ${bed.bedNumber || bed.id}`;
}

function formatTransferTime(value) {
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? 'Transfer time unavailable'
    : new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

function historyBedLabel(bed) {
  if (!bed) return 'Placement unavailable';
  return `${bed.wardName || bed.id} · Room ${bed.roomNumber || '—'} · Bed ${bed.bedNumber || bed.id}`;
}

function billOutstanding(bill) {
  const amount = Number(bill.outstanding_amount ?? bill.outstandingAmount ?? 0);
  return Number.isFinite(amount) && amount > 0 ? amount : 0;
}

function isEligibleOutstandingBill(bill) {
  return String(bill.status || '').toUpperCase() === 'ISSUED' && billOutstanding(bill) > 0;
}

function isSupportedPaymentMethod(method) {
  const code = String(method.code || method.name || '')
    .trim()
    .toUpperCase()
    .replace(/[\s-]+/g, '_');
  return ['CASH', 'UPI', 'CARD', 'BANK_TRANSFER'].includes(code);
}

export function IPDTransferForm({
  admission = null,
  patient = null,
  sessionRole,
  onCancel = () => {},
  onSubmit = () => {},
}) {
  const [selectedAdmission, setSelectedAdmission] = useState(() =>
    admission?.id ? admission : null
  );
  const [loading, setLoading] = useState(true);
  const [loadingError, setLoadingError] = useState('');
  const [optionsAttempt, setOptionsAttempt] = useState(0);
  const [assignment, setAssignment] = useState(null);
  const [currentBed, setCurrentBed] = useState(null);
  const [currentBedPricing, setCurrentBedPricing] = useState(null);
  const [currentBedPricingLoading, setCurrentBedPricingLoading] = useState(false);
  const [currentBedPricingError, setCurrentBedPricingError] = useState('');
  const [currentBedPricingAttempt, setCurrentBedPricingAttempt] = useState(0);
  const [availableBeds, setAvailableBeds] = useState([]);
  const [destinationWardId, setDestinationWardId] = useState('');
  const [destinationRoomId, setDestinationRoomId] = useState('');
  const [destinationBedId, setDestinationBedId] = useState('');
  const [pricing, setPricing] = useState(null);
  const [pricingError, setPricingError] = useState('');
  const [pricingAttempt, setPricingAttempt] = useState(0);
  const [pricingLoading, setPricingLoading] = useState(false);
  const [reason, setReason] = useState('');
  const [paymentChoice, setPaymentChoice] = useState('');
  const [paymentAmount, setPaymentAmount] = useState('');
  const [paymentMethodId, setPaymentMethodId] = useState('');
  const [paymentMethods, setPaymentMethods] = useState([]);
  const [paymentMethodsLoading, setPaymentMethodsLoading] = useState(false);
  const [paymentMethodsError, setPaymentMethodsError] = useState('');
  const [billingReconciliation, setBillingReconciliation] = useState(null);
  const [billingReconciliationLoading, setBillingReconciliationLoading] = useState(false);
  const [billingReconciliationError, setBillingReconciliationError] = useState('');
  const [paymentDetailsAttempt, setPaymentDetailsAttempt] = useState(0);
  const [review, setReview] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [transferSuccess, setTransferSuccess] = useState('');
  const [paymentOutcome, setPaymentOutcome] = useState(null);
  const [history, setHistory] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(false);
  const [historyError, setHistoryError] = useState('');
  const [historyAttempt, setHistoryAttempt] = useState(0);
  const [closed, setClosed] = useState(false);
  const paymentIdempotencyKeys = useRef(new Map());
  const activeAdmission = admission?.id ? admission : selectedAdmission;

  function handleAdmissionSelection({ admission: nextAdmission }) {
    setSelectedAdmission(nextAdmission);
    setDestinationWardId('');
    setDestinationRoomId('');
    setDestinationBedId('');
    setReason('');
    setPaymentChoice('');
    setPaymentAmount('');
    setPaymentMethodId('');
    setBillingReconciliation(null);
    setPaymentOutcome(null);
    setReview(false);
    setError('');
    setTransferSuccess('');
  }

  function handleCancel(event) {
    event?.preventDefault();
    event?.stopPropagation();
    setClosed(true);
    onCancel();
  }

  useEffect(() => {
    let active = true;
    if (!activeAdmission?.id) {
      setLoading(false);
      setLoadingError('');
      setAssignment(null);
      setCurrentBed(null);
      setAvailableBeds([]);
      setDestinationBedId('');
      return () => {
        active = false;
      };
    }
    setLoading(true);
    setLoadingError('');
    Promise.all([
      fetchActiveBedAssignment(activeAdmission.id, sessionRole),
      fetchAvailableBeds(sessionRole),
    ])
      .then(async ([currentAssignment, beds]) => {
        if (
          !currentAssignment?.id ||
          !currentAssignment?.bedId ||
          String(currentAssignment.status).toUpperCase() !== 'ACTIVE'
        ) {
          throw new Error('This admission has no active bed assignment to transfer.');
        }
        const current = await fetchBed(currentAssignment.bedId, sessionRole);
        if (!active) return;
        setAssignment(currentAssignment);
        setCurrentBed(current);
        setAvailableBeds(
          beds.filter(
            (bed) =>
              bed.id !== currentAssignment.bedId && String(bed.status).toUpperCase() === 'AVAILABLE'
          )
        );
      })
      .catch((requestError) => {
        if (active)
          setLoadingError(requestError.message || 'Transfer options could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [activeAdmission?.id, sessionRole, optionsAttempt]);

  useEffect(() => {
    let active = true;
    if (!activeAdmission?.id) {
      setHistory([]);
      setHistoryError('');
      setHistoryLoading(false);
      return () => {
        active = false;
      };
    }
    setHistoryLoading(true);
    setHistoryError('');
    fetchBedTransferHistory(activeAdmission.id, sessionRole)
      .then((result) => {
        if (active) setHistory(result);
      })
      .catch((requestError) => {
        if (active)
          setHistoryError(requestError.message || 'Transfer history could not be loaded.');
      })
      .finally(() => {
        if (active) setHistoryLoading(false);
      });
    return () => {
      active = false;
    };
  }, [activeAdmission?.id, sessionRole, historyAttempt]);

  useEffect(() => {
    let active = true;
    setCurrentBedPricing(null);
    setCurrentBedPricingError('');
    const hasSnapshot =
      assignment?.ipdDailyTariff !== null && assignment?.ipdDailyTariff !== undefined;
    if (!assignment?.bedId || hasSnapshot) {
      setCurrentBedPricingLoading(false);
      return () => {
        active = false;
      };
    }
    setCurrentBedPricingLoading(true);
    fetchEffectiveBedPricing(assignment.bedId, sessionRole)
      .then((result) => {
        if (active) setCurrentBedPricing(result);
      })
      .catch((requestError) => {
        if (active)
          setCurrentBedPricingError(
            requestError.message || 'Current bed price could not be loaded.'
          );
      })
      .finally(() => {
        if (active) setCurrentBedPricingLoading(false);
      });
    return () => {
      active = false;
    };
  }, [assignment?.bedId, assignment?.ipdDailyTariff, sessionRole, currentBedPricingAttempt]);

  useEffect(() => {
    let active = true;
    setPricing(null);
    setPricingError('');
    setPricingLoading(Boolean(destinationBedId));
    if (!destinationBedId)
      return () => {
        active = false;
      };
    fetchEffectiveBedPricing(destinationBedId, sessionRole)
      .then((result) => {
        if (active) setPricing(result);
      })
      .catch((requestError) => {
        if (active)
          setPricingError(requestError.message || 'Destination bed pricing could not be loaded.');
      })
      .finally(() => {
        if (active) setPricingLoading(false);
      });
    return () => {
      active = false;
    };
  }, [destinationBedId, sessionRole, pricingAttempt]);

  useEffect(() => {
    let active = true;
    if (paymentChoice !== 'PAY_NOW' || !activeAdmission?.id) {
      setBillingReconciliation(null);
      setBillingReconciliationError('');
      setPaymentMethodsError('');
      setBillingReconciliationLoading(false);
      setPaymentMethodsLoading(false);
      return () => {
        active = false;
      };
    }
    setBillingReconciliation(null);
    setBillingReconciliationError('');
    setPaymentMethodsError('');
    setBillingReconciliationLoading(true);
    setPaymentMethodsLoading(true);
    fetchAdmissionBillingReconciliation(activeAdmission.id, sessionRole)
      .then((result) => {
        if (active) {
          setBillingReconciliation(result);
          const due = (result?.bills || [])
            .filter(isEligibleOutstandingBill)
            .reduce((total, bill) => total + billOutstanding(bill), 0);
          setPaymentAmount((current) => current || due.toFixed(2));
        }
      })
      .catch((requestError) => {
        if (active)
          setBillingReconciliationError(
            requestError.message || 'IPD balance could not be loaded.'
          );
      })
      .finally(() => {
        if (active) setBillingReconciliationLoading(false);
      });
    fetchPaymentMethods()
      .then((methods) => {
        if (active) setPaymentMethods(methods.filter(isSupportedPaymentMethod));
      })
      .catch((requestError) => {
        if (active) {
          setPaymentMethods([]);
          setPaymentMethodsError(
            requestError.message || 'Payment methods could not be loaded.'
          );
        }
      })
      .finally(() => {
        if (active) setPaymentMethodsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [activeAdmission?.id, paymentChoice, paymentDetailsAttempt, sessionRole]);

  if (closed) return null;

  const destinationWardOptions = [
    ...new Map(
      availableBeds
        .filter((bed) => bed.wardId)
        .map((bed) => [bed.wardId, { id: bed.wardId, label: bed.wardName || bed.wardId }])
    ).values(),
  ].sort((left, right) =>
    left.label.localeCompare(right.label, undefined, { numeric: true, sensitivity: 'base' })
  );
  const destinationRoomOptions = [
    ...new Map(
      availableBeds
        .filter((bed) => bed.wardId === destinationWardId && bed.roomId)
        .map((bed) => [bed.roomId, { id: bed.roomId, label: bed.roomNumber || bed.roomId }])
    ).values(),
  ].sort((left, right) =>
    left.label.localeCompare(right.label, undefined, { numeric: true, sensitivity: 'base' })
  );
  const destinationBedOptions = availableBeds
    .filter(
      (bed) =>
        bed.wardId === destinationWardId &&
        bed.roomId === destinationRoomId &&
        String(bed.status).toUpperCase() === 'AVAILABLE'
    )
    .sort((left, right) =>
      String(left.bedNumber || left.id).localeCompare(
        String(right.bedNumber || right.id),
        undefined,
        { numeric: true, sensitivity: 'base' }
      )
    );
  const destinationBed = destinationBedOptions.find((bed) => bed.id === destinationBedId);
  const outstandingBills = (billingReconciliation?.bills || []).filter((bill) => isEligibleOutstandingBill(bill));
  const outstandingIpdBalance = outstandingBills.reduce(
    (total, bill) => total + billOutstanding(bill),
    0
  );
  const paymentCurrencyCode = billingReconciliation?.currencyCode
    || outstandingBills[0]?.currency_code
    || outstandingBills[0]?.currencyCode
    || '';
  const canReview = Boolean(
    assignment && destinationBed && reason.trim() && paymentChoice && isPriceReady(pricing)
  );

  function paymentIdempotencyKey(bill, amount) {
    const fingerprint = `${bill.id}:${paymentMethodId}:${amount}`;
    if (!paymentIdempotencyKeys.current.has(fingerprint)) {
      const key =
        globalThis.crypto?.randomUUID?.() ??
        `${Date.now()}-${Math.random().toString(36).slice(2)}`;
      paymentIdempotencyKeys.current.set(fingerprint, key);
    }
    return paymentIdempotencyKeys.current.get(fingerprint);
  }

  async function handleConfirm() {
    if (submitting || !canReview) return;
    setError('');
    setPaymentOutcome(null);
    setSubmitting(true);
    try {
      const [currentAssignment, refreshedBeds, refreshedPricing] = await Promise.all([
        fetchActiveBedAssignment(activeAdmission.id, sessionRole),
        fetchAvailableBeds(sessionRole),
        fetchEffectiveBedPricing(destinationBedId, sessionRole),
      ]);
      if (
        currentAssignment?.id !== assignment.id ||
        currentAssignment?.bedId !== assignment.bedId
      ) {
        setAssignment(null);
        setCurrentBed(null);
        throw new Error(
          'The active bed assignment changed. Reload the admission before transferring.'
        );
      }
      if (
        !refreshedBeds.some(
          (bed) => bed.id === destinationBedId && String(bed.status).toUpperCase() === 'AVAILABLE'
        )
      ) {
        setAvailableBeds(
          refreshedBeds.filter(
            (bed) => bed.id !== assignment.bedId && String(bed.status).toUpperCase() === 'AVAILABLE'
          )
        );
        setDestinationBedId('');
        setReview(false);
        throw new Error('The selected bed is no longer available. Choose another available bed.');
      }
      if (!isPriceReady(refreshedPricing)) {
        setReview(false);
        throw new Error('Published pricing is not available for the selected bed.');
      }
      const result = await transferBed(
        activeAdmission.id,
        {
          bedId: destinationBedId,
          reason: reason.trim(),
          paymentChoice,
        },
        sessionRole
      );
      setTransferSuccess('Bed transfer completed.');
      if (paymentChoice === 'PAY_LATER') {
        setPaymentOutcome({
          status: 'PAY_LATER',
          message: 'No payment was collected; the existing balance remains payable.',
        });
      } else {
        try {
          const reconciliation = await fetchAdmissionBillingReconciliation(
            activeAdmission.id,
            sessionRole
          );
          const bills = (reconciliation?.bills || []).filter(isEligibleOutstandingBill);
          const paymentCurrency = reconciliation?.currencyCode
            || bills[0]?.currency_code
            || bills[0]?.currencyCode;
          const requestedAmount = Number(paymentAmount);
          const existingDue = bills.reduce((total, bill) => total + billOutstanding(bill), 0);
          if (!bills.length) {
            setPaymentOutcome({
              status: 'NO_DUE',
              message: 'No outstanding issued IPD bill was due; future accommodation is not included.',
            });
          } else if (!paymentMethodId) {
            throw new Error('Select a payment method to collect the outstanding IPD balance.');
          } else if (!paymentCurrency) {
            throw new Error('The posted IPD bill currency could not be verified.');
          } else if (
            !Number.isFinite(requestedAmount) ||
            requestedAmount <= 0 ||
            requestedAmount > existingDue
          ) {
            throw new Error('Enter a positive amount no greater than the posted IPD balance.');
          } else {
            let remainingPayment = requestedAmount;
            let collectedAmount = 0;
            let paymentStatus = 'SUCCESS';
            let paymentMessage = '';
            const receiptNumbers = [];
            for (const bill of bills) {
              if (remainingPayment <= 0) break;
              const amount = Math.min(billOutstanding(bill), remainingPayment);
              let payment;
              try {
                payment = await recordPatientPayment(
                  bill.id,
                  {
                    paymentMethodId,
                    amount,
                    currencyCode: bill.currency_code || bill.currencyCode || paymentCurrency,
                    referenceNumber: null,
                  },
                  paymentIdempotencyKey(bill, amount)
                );
              } catch (requestError) {
                paymentStatus = collectedAmount > 0 ? 'PARTIAL' : 'UNVERIFIED';
                paymentMessage = `Payment result could not be confirmed: ${
                  requestError.message || 'Please verify the bill balance before retrying.'
                }`;
                break;
              }
              const status = String(payment?.status || '').toUpperCase();
              if (status !== 'SUCCESS' && status !== 'COMPLETED') {
                paymentStatus = collectedAmount > 0
                  ? 'PARTIAL'
                  : ['PENDING', 'CANCELLED', 'FAILED'].includes(status)
                    ? status
                    : 'UNVERIFIED';
                paymentMessage = status
                  ? `Payment status is ${status}; this portion has no successful receipt.`
                  : 'Payment status could not be verified; this portion has no successful receipt.';
                break;
              }
              remainingPayment -= amount;
              collectedAmount += amount;
              if (payment.id) {
                try {
                  const receipt = await fetchPatientReceiptByPayment(payment.id);
                  if (receipt?.receiptNumber) receiptNumbers.push(receipt.receiptNumber);
                } catch {
                  receiptNumbers.push('Receipt unavailable');
                }
              }
            }
            const latest = await fetchAdmissionBillingReconciliation(
              activeAdmission.id,
              sessionRole
            ).catch(() => null);
            const latestDue = latest
              ? (latest.bills || [])
                  .filter(isEligibleOutstandingBill)
                  .reduce((total, bill) => total + billOutstanding(bill), 0)
              : null;
            const balanceMessage = latestDue === null
              ? 'Updated balance unavailable.'
              : `Remaining posted balance ${latestDue.toFixed(2)} ${paymentCurrency}.`;
            setPaymentOutcome({
              status: paymentStatus,
              message: paymentStatus === 'SUCCESS'
                ? `Payment successful. Collected ${collectedAmount.toFixed(2)} ${paymentCurrency}. ${balanceMessage}`
              : `${paymentMessage} Collected ${collectedAmount.toFixed(2)} ${paymentCurrency}. ${balanceMessage}`,
              receiptNumbers,
            });
          }
        } catch (paymentError) {
          setPaymentOutcome({
            status: 'NOT_ATTEMPTED',
            message: `Payment was not attempted: ${
              paymentError.message || 'Please collect it from Billing & Payments.'
            } The transfer is complete; verify the bill balance before collecting.`,
          });
        }
      }
      setPaymentChoice('');
      setPaymentAmount('');
      setPaymentMethodId('');
      setDestinationWardId('');
      setDestinationRoomId('');
      setDestinationBedId('');
      setReason('');
      setReview(false);
      setAssignment(null);
      setCurrentBed(null);
      setOptionsAttempt((attempt) => attempt + 1);
      setHistoryAttempt((attempt) => attempt + 1);
      onSubmit(result);
    } catch (requestError) {
      setError(requestError.message || 'Bed transfer could not be completed.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="ipd-admission-drawer-backdrop" onClick={handleCancel}>
      <div
        className="ipd-admission-drawer ipd-discharge-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="ipd-transfer-title"
        onClick={(event) => event.stopPropagation()}
      >
        <div className="ipd-modal-header">
          <div className="ipd-modal-title-group">
            <span className="ipd-modal-icon">
              <BedDouble size={18} />
            </span>
            <div>
              <h3 id="ipd-transfer-title" className="ipd-modal-title">
                Transfer bed
              </h3>
              {activeAdmission && (
                <p className="ipd-modal-subtitle">
                  {patient?.firstName || activeAdmission.patientName || 'Patient'} ·{' '}
                  {activeAdmission.admissionNumber || activeAdmission.id}
                </p>
              )}
            </div>
          </div>
          <button
            type="button"
            className="ipd-modal-close"
            aria-label="Close"
            onClick={handleCancel}
          >
            <X size={16} />
          </button>
        </div>

        <form
          className="ipd-modal-body ipd-discharge-modal-body"
          onSubmit={(event) => {
            event.preventDefault();
            if (!review && canReview) setReview(true);
            else if (review) handleConfirm();
          }}
        >
          <IPDPatientAdmissionFields
            sessionRole={sessionRole}
            initialAdmission={admission?.id ? admission : null}
            initialPatient={patient}
            onSelectionChange={handleAdmissionSelection}
          />
          {loading && <div role="status">Loading active bed assignment…</div>}
          {loadingError && (
            <div role="alert">
              {loadingError}{' '}
              <button
                type="button"
                className="ipd-btn-secondary"
                disabled={loading}
                onClick={() => setOptionsAttempt((attempt) => attempt + 1)}
              >
                {loading ? 'Retrying…' : 'Retry transfer options'}
              </button>
            </div>
          )}
          {error && <div role="alert">{error}</div>}
          {transferSuccess && <div role="status">{transferSuccess}</div>}
          {paymentOutcome && (
            <div
              className="ipd-transfer-payment-outcome"
              role={['FAILED', 'CANCELLED', 'UNVERIFIED', 'NOT_ATTEMPTED'].includes(paymentOutcome.status)
                ? 'alert'
                : 'status'}
            >
              Payment: {paymentOutcome.status}. {paymentOutcome.message}
              {paymentOutcome.receiptNumbers?.map((receiptNumber, index) => (
                <span key={`${receiptNumber}-${index}`}> Receipt: {receiptNumber}.</span>
              ))}
            </div>
          )}
          {!loading && assignment && currentBed && (
            <div className="ipd-transfer-placement-grid">
              <section className="ipd-placement-box" aria-label="Current bed">
                <span className="ipd-placement-label">Current bed</span>
                <div className="ipd-placement-value ipd-current-placement">
                  <MapPin size={15} aria-hidden="true" />
                  <span>{bedLabel(currentBed)}</span>
                  <CheckCircle2 size={15} aria-label="Verified current placement" />
                </div>
                <span className="ipd-placement-price">
                  <strong>Price:</strong>{' '}
                  {assignment.ipdDailyTariff !== null && assignment.ipdDailyTariff !== undefined ? (
                    `${assignment.ipdDailyTariff} ${assignment.ipdCurrencyCode || 'INR'} / day`
                  ) : currentBedPricingLoading ? (
                    'Loading current rate…'
                  ) : isPriceReady(currentBedPricing) ? (
                    `${currentBedPricing.price.amount} ${currentBedPricing.price.currency || currentBedPricing.price.currencyCode} / day (current rate; assignment snapshot unavailable)`
                  ) : currentBedPricingError ? (
                    <>
                      {currentBedPricingError}{' '}
                      <button
                        type="button"
                        className="ipd-btn-secondary"
                        disabled={currentBedPricingLoading}
                        onClick={() => setCurrentBedPricingAttempt((attempt) => attempt + 1)}
                      >
                        Retry price
                      </button>
                    </>
                  ) : (
                    'Price unavailable; assignment snapshot unavailable'
                  )}
                </span>
              </section>
              <div className="ipd-transfer-placement-arrow" aria-hidden="true">
                <ArrowLeftRight size={18} />
              </div>
              <section className="ipd-placement-box" aria-label="Transfer bed">
                <span className="ipd-placement-label">Transfer bed</span>
                <div className={`ipd-placement-value${destinationBed ? '' : ' is-placeholder'}`}>
                  {destinationBed
                    ? bedLabel(destinationBed)
                    : 'Choose an available bed to see its placement'}
                </div>
                {pricingLoading && destinationBed && (
                  <span role="status">Loading bed pricing…</span>
                )}
                {pricing && isPriceReady(pricing) && (
                  <span className="ipd-placement-price">
                    {pricing.price.amount} {pricing.price.currency || pricing.price.currencyCode} /
                    day
                  </span>
                )}
                {pricing && !isPriceReady(pricing) && (
                  <span role="alert">Published pricing is not available for this bed.</span>
                )}
                {pricingError && (
                  <span role="alert">
                    {pricingError}{' '}
                    <button
                      type="button"
                      className="ipd-btn-secondary"
                      disabled={pricingLoading}
                      onClick={() => setPricingAttempt((attempt) => attempt + 1)}
                    >
                      {pricingLoading ? 'Retrying…' : 'Retry bed pricing'}
                    </button>
                  </span>
                )}
              </section>
            </div>
          )}

          {!loading && assignment && currentBed && (
            <div className="ipd-bed-allocation-grid">
              <div className="ipd-form-group">
                <label htmlFor="ipd-transfer-ward">Ward</label>
                <div className="ipd-select-wrap full">
                  <select
                    id="ipd-transfer-ward"
                    value={destinationWardId}
                    disabled={review}
                    onChange={(event) => {
                      setError('');
                      setTransferSuccess('');
                      setDestinationWardId(event.target.value);
                      setDestinationRoomId('');
                      setDestinationBedId('');
                    }}
                  >
                    <option value="">Select ward</option>
                    {destinationWardOptions.map((ward) => (
                      <option key={ward.id} value={ward.id}>
                        {ward.label}
                      </option>
                    ))}
                  </select>
                  <ChevronDown size={15} className="ipd-select-chevron" />
                </div>
              </div>
              <div className="ipd-form-group">
                <label htmlFor="ipd-transfer-room">Room</label>
                <div className="ipd-select-wrap full">
                  <select
                    id="ipd-transfer-room"
                    value={destinationRoomId}
                    disabled={!destinationWardId || review}
                    onChange={(event) => {
                      setError('');
                      setTransferSuccess('');
                      setDestinationRoomId(event.target.value);
                      setDestinationBedId('');
                    }}
                  >
                    <option value="">Select room</option>
                    {destinationRoomOptions.map((room) => (
                      <option key={room.id} value={room.id}>
                        Room {room.label}
                      </option>
                    ))}
                  </select>
                  <ChevronDown size={15} className="ipd-select-chevron" />
                </div>
              </div>
              <div className="ipd-form-group">
                <label htmlFor="ipd-transfer-bed">Bed</label>
                <div className="ipd-select-wrap full">
                  <select
                    id="ipd-transfer-bed"
                    value={destinationBedId}
                    disabled={!destinationRoomId || review}
                    onChange={(event) => {
                      setError('');
                      setTransferSuccess('');
                      setDestinationBedId(event.target.value);
                    }}
                  >
                    <option value="">Select bed</option>
                    {destinationBedOptions.map((bed) => (
                      <option key={bed.id} value={bed.id}>
                        Bed {bed.bedNumber || bed.id}
                      </option>
                    ))}
                  </select>
                  <ChevronDown size={15} className="ipd-select-chevron" />
                </div>
              </div>
            </div>
          )}

          {!loading && assignment && currentBed && (
            <section className="ipd-transfer-payment">
              <h4>Transfer Payment Choice</h4>
              <div
                className="ipd-form-inline-options"
                role="radiogroup"
                aria-label="Transfer Payment"
                aria-required="true"
              >
                <label>
                  <input
                    type="radio"
                    name="ipd-transfer-payment-choice"
                    value="PAY_LATER"
                    checked={paymentChoice === 'PAY_LATER'}
                    disabled={review}
                    onChange={() => {
                      setPaymentChoice('PAY_LATER');
                      setPaymentAmount('');
                      setPaymentMethodId('');
                      setPaymentOutcome(null);
                    }}
                  />
                  Pay Later
                </label>
                <label>
                  <input
                    type="radio"
                    name="ipd-transfer-payment-choice"
                    value="PAY_NOW"
                    checked={paymentChoice === 'PAY_NOW'}
                    disabled={review}
                    onChange={() => {
                      setPaymentChoice('PAY_NOW');
                      setPaymentOutcome(null);
                    }}
                  />
                  Pay Now
                </label>
              </div>
              {!paymentChoice && (
                <p className="ipd-form-hint">Choose Pay Now or Pay Later to review the transfer.</p>
              )}
              {paymentChoice === 'PAY_NOW' && (
                <>
                  {billingReconciliationLoading && <p role="status">Loading outstanding IPD balance…</p>}
                  {billingReconciliationError && (
                    <p role="alert">
                      {billingReconciliationError} Transfer can continue; payment will be skipped
                      if the balance cannot be verified.
                    </p>
                  )}
                  {!billingReconciliationLoading && !billingReconciliationError && (
                    <p>
                      Outstanding IPD balance: {outstandingIpdBalance.toFixed(2)}{' '}
                      {paymentCurrencyCode || 'Currency unavailable'}
                    </p>
                  )}
                  {paymentMethodsLoading && <p role="status">Loading payment methods…</p>}
                  {paymentMethodsError && <p role="alert">{paymentMethodsError}</p>}
                  {outstandingIpdBalance > 0 && !paymentCurrencyCode && (
                    <p role="alert">
                      The posted IPD bill currency could not be verified. Transfer can continue, but
                      Pay Now collection will be skipped.
                    </p>
                  )}
                  {(billingReconciliationError || paymentMethodsError) && (
                    <button
                      type="button"
                      className="ipd-btn-secondary"
                      disabled={billingReconciliationLoading || paymentMethodsLoading}
                      onClick={() => setPaymentDetailsAttempt((attempt) => attempt + 1)}
                    >
                      Retry payment details
                    </button>
                  )}
                  {outstandingIpdBalance > 0 && paymentCurrencyCode && (
                    <div className="ipd-form-grid-2">
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-transfer-payment-amount">Amount to collect</label>
                        <input
                          id="ipd-transfer-payment-amount"
                          type="number"
                          min="0.01"
                          max={outstandingIpdBalance}
                          step="0.01"
                          value={paymentAmount}
                          disabled={review || billingReconciliationLoading}
                          onChange={(event) => setPaymentAmount(event.target.value)}
                        />
                        {(!Number.isFinite(Number(paymentAmount)) ||
                          Number(paymentAmount) <= 0 ||
                          Number(paymentAmount) > outstandingIpdBalance) && (
                          <span className="ipd-form-hint" role="alert">
                            Enter an amount greater than zero and no more than the posted balance.
                            Transfer may still proceed if payment cannot be collected.
                          </span>
                        )}
                      </div>
                      <div className="ipd-form-group">
                        <label htmlFor="ipd-transfer-payment-method">Payment method</label>
                        <select
                          id="ipd-transfer-payment-method"
                          value={paymentMethodId}
                          disabled={review || paymentMethodsLoading}
                          onChange={(event) => setPaymentMethodId(event.target.value)}
                        >
                          <option value="">Select payment method</option>
                          {paymentMethods.map((method) => (
                            <option key={method.id} value={method.id}>
                              {method.name || method.code}
                            </option>
                          ))}
                        </select>
                      </div>
                    </div>
                  )}
                  <p>
                    Only posted, unpaid IPD bills are included. Future accommodation charges and
                    the destination bed rate are not included. Payment failure will not cancel the
                    transfer.
                  </p>
                </>
              )}
            </section>
          )}

          {!review && (
            <>
              {activeAdmission && !loading && !assignment && !loadingError && (
                <div role="status">
                  Select an active admission to load the current bed placement.
                </div>
              )}
              <div className="ipd-form-group">
                <label htmlFor="ipd-transfer-reason">Transfer reason</label>
                <textarea
                  id="ipd-transfer-reason"
                  rows={3}
                  value={reason}
                  disabled={loading || !assignment}
                  onChange={(event) => {
                    setTransferSuccess('');
                    setReason(event.target.value);
                  }}
                  required
                />
              </div>
            </>
          )}

          {!loading && review && (
            <section aria-label="Transfer review">
              <h4>Review transfer</h4>
              <p>From: {bedLabel(currentBed)}</p>
              <p>To: {destinationBed ? bedLabel(destinationBed) : '—'}</p>
              <p>Reason: {reason}</p>
              <p>
                Transfer payment: {paymentChoice === 'PAY_NOW'
                  ? `Pay Now · ${Number(paymentAmount || 0).toFixed(2)} ${paymentCurrencyCode || ''} of ${outstandingIpdBalance.toFixed(2)} ${paymentCurrencyCode || ''}`
                  : 'Pay Later'}
              </p>
              <p>
                The original IPD admission remains active, and its continuous admission clock does
                not restart.
              </p>
              <p>
                Previous bed occupancy ends at the transfer timestamp; new bed occupancy starts at
                that same timestamp.
              </p>
              <p>
                Accommodation charges use each bed&apos;s rate snapshot and actual occupancy interval.
                The total may change.
              </p>
            </section>
          )}

          <section className="ipd-transfer-history" aria-labelledby="ipd-transfer-history-title">
            <h4 id="ipd-transfer-history-title">Transfer history</h4>
            {historyLoading && <div role="status">Loading transfer history…</div>}
            {historyError && (
              <div role="alert">
                {historyError}{' '}
                <button
                  type="button"
                  className="ipd-btn-secondary"
                  disabled={historyLoading}
                  onClick={() => setHistoryAttempt((attempt) => attempt + 1)}
                >
                  Retry history
                </button>
              </div>
            )}
            {!historyLoading && !historyError && history.length === 0 && (
              <p className="ipd-transfer-history-empty">
                No bed transfers recorded for this admission.
              </p>
            )}
            {history.length > 0 && (
              <ol className="ipd-transfer-history-list">
                {history.map((item, index) => (
                  <li key={`${item.transferredAt}-${item.oldBed?.id}-${item.newBed?.id}-${index}`}>
                    <p>
                      <strong>From:</strong> {historyBedLabel(item.oldBed)}
                    </p>
                    <p>
                      <strong>To:</strong> {historyBedLabel(item.newBed)}
                    </p>
                    <time dateTime={item.transferredAt}>
                      {formatTransferTime(item.transferredAt)}
                    </time>
                    <p>
                      <strong>Reason:</strong> {item.reason || 'Not recorded'}
                    </p>
                    <p>
                      <strong>Performed by:</strong> {item.performedByName || 'Name unavailable'}
                      {item.performedByUserId ? ` (${item.performedByUserId})` : ''}
                    </p>
                  </li>
                ))}
              </ol>
            )}
          </section>

          <div className="ipd-modal-footer">
            <button type="button" className="ipd-btn-secondary" onClick={handleCancel}>
              {transferSuccess ? 'Done' : 'Cancel'}
            </button>
            {review && (
              <button
                type="button"
                className="ipd-btn-secondary"
                onClick={() => setReview(false)}
                disabled={submitting}
              >
                Edit transfer
              </button>
            )}
            {review ? (
              <button type="submit" className="ipd-btn-primary" disabled={submitting}>
                <ArrowLeftRight size={15} />
                {submitting ? 'Transferring…' : 'Confirm transfer'}
              </button>
            ) : (
              <button type="submit" className="ipd-btn-primary" disabled={loading || !canReview}>
                Review transfer
              </button>
            )}
          </div>
        </form>
      </div>
    </div>
  );
}

export default IPDTransferForm;
