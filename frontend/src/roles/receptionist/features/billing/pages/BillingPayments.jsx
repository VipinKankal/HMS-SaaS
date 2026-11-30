import '../styles/BillingPayments.css';

import { useRef, useMemo, useState, useEffect } from 'react';
import { Plus, Search, FileText, UserRound, CreditCard, AlertCircle } from 'lucide-react';

import { fetchPatientDirectory } from '../../patients/services/patientApi';
import {
  issuePatientBill,
  createPatientBill,
  fetchPatientBills,
  createPatientCharge,
  fetchPatientCharges,
  fetchPaymentMethods,
  fetchServiceCatalog,
  recordPatientPayment,
} from '../services/billingApi';

const money = (value) =>
  new Intl.NumberFormat(undefined, { style: 'currency', currency: 'INR' }).format(Number(value) || 0);

function createIdempotencyKey() {
  return globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`;
}

function getPatientName(patient) {
  return [patient?.firstName, patient?.middleName, patient?.lastName].filter(Boolean).join(' ') || 'Patient';
}

export function BillingPayments({ onToast }) {
  const [patientQuery, setPatientQuery] = useState('');
  const [patientMatches, setPatientMatches] = useState([]);
  const [patient, setPatient] = useState(null);
  const [charges, setCharges] = useState([]);
  const [bills, setBills] = useState([]);
  const [services, setServices] = useState([]);
  const [paymentMethods, setPaymentMethods] = useState([]);
  const [serviceId, setServiceId] = useState('');
  const [quantity, setQuantity] = useState('1');
  const [paymentBillId, setPaymentBillId] = useState('');
  const [paymentMethodId, setPaymentMethodId] = useState('');
  const [paymentAmount, setPaymentAmount] = useState('');
  const [referenceNumber, setReferenceNumber] = useState('');
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [queryError, setQueryError] = useState('');
  const paymentAttempt = useRef(null);

  useEffect(() => {
    let active = true;
    Promise.all([fetchServiceCatalog(), fetchPaymentMethods()])
      .then(([serviceRows, methodRows]) => {
        if (!active) return;
        setServices(serviceRows);
        setPaymentMethods(methodRows);
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Billing catalogs could not be loaded.');
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!patient) {
      setCharges([]);
      setBills([]);
      return undefined;
    }
    let active = true;
    setLoading(true);
    setError('');
    Promise.all([fetchPatientCharges(patient.id), fetchPatientBills(patient.id)])
      .then(([chargeRows, billRows]) => {
        if (!active) return;
        setCharges(chargeRows);
        setBills(billRows);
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

  const unbilledCharges = useMemo(
    () => {
      const billedChargeIds = new Set(
        bills.flatMap((bill) => (bill.items ?? []).map((item) => item.patientChargeId))
      );
      return charges.filter(
        (charge) => charge.status === 'ACTIVE' && !billedChargeIds.has(charge.id)
      );
    },
    [bills, charges]
  );
  const outstandingBills = useMemo(
    () => bills.filter((bill) => Number(bill.outstandingAmount) > 0),
    [bills]
  );

  async function searchPatients(event) {
    event.preventDefault();
    const term = patientQuery.trim();
    if (term.length < 2) {
      setQueryError('Enter at least two characters to search.');
      return;
    }
    setQueryError('');
    try {
      const result = await fetchPatientDirectory({ query: term, size: 20 });
      setPatientMatches(result?.content ?? []);
      if (!result?.content?.length) setQueryError('No matching patients found.');
    } catch (failure) {
      setQueryError(failure.message || 'Patient search failed.');
    }
  }

  async function refreshBilling() {
    if (!patient) return;
    setLoading(true);
    setError('');
    try {
      const [chargeRows, billRows] = await Promise.all([
        fetchPatientCharges(patient.id),
        fetchPatientBills(patient.id),
      ]);
      setCharges(chargeRows);
      setBills(billRows);
    } catch (failure) {
      setError(failure.message || 'Patient billing records could not be loaded.');
    } finally {
      setLoading(false);
    }
  }

  async function addCharge(event) {
    event.preventDefault();
    if (!patient || !serviceId || Number(quantity) <= 0) return;
    setSubmitting(true);
    setError('');
    try {
      await createPatientCharge({
        patientId: patient.id,
        serviceId,
        quantity: Number(quantity),
      });
      setQuantity('1');
      await refreshBilling();
      onToast('Patient charge added.');
    } catch (failure) {
      setError(failure.message || 'Could not add patient charge.');
    } finally {
      setSubmitting(false);
    }
  }

  async function createBill() {
    if (!patient || !unbilledCharges.length) return;
    setSubmitting(true);
    setError('');
    let billCreated = false;
    try {
      const bill = await createPatientBill({
        patientId: patient.id,
        chargeIds: unbilledCharges.map((charge) => charge.id),
      });
      billCreated = true;
      await issuePatientBill(bill.id);
      await refreshBilling();
      onToast(`Bill ${bill.billNumber || bill.id} issued.`);
    } catch (failure) {
      if (billCreated) await refreshBilling();
      setError(failure.message || 'Could not create or issue bill.');
    } finally {
      setSubmitting(false);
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
      await recordPatientPayment(bill.id, {
        ...payload,
      }, paymentAttempt.current.key);
      paymentAttempt.current = null;
      setPaymentAmount('');
      setReferenceNumber('');
      await refreshBilling();
      onToast('Payment recorded.');
    } catch (failure) {
      setError(failure.message || 'Could not record payment.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="billing-page" aria-labelledby="billing-page-title">
      <header className="billing-page-heading">
        <div>
          <div className="eyebrow">RECEPTION WORKSPACE <span className="live-dot" /> BILLING DESK</div>
          <h1 id="billing-page-title">Billing &amp; Payments</h1>
          <p>Search real patient records, create bills from configured services, and record payments.</p>
        </div>
      </header>

      <section className="billing-patient-card">
        <form className="billing-patient-search" onSubmit={searchPatients}>
          <label htmlFor="billing-patient-query">Find patient</label>
          <div className="billing-search-control">
            <Search aria-hidden="true" />
            <input
              id="billing-patient-query"
              value={patientQuery}
              onChange={(event) => setPatientQuery(event.target.value)}
              placeholder="Search patient name, UHID, or mobile"
            />
            <button type="submit" className="secondary-action" disabled={loading}>Search</button>
          </div>
          {queryError && <span className="billing-inline-error" role="status">{queryError}</span>}
          {patientMatches.length > 0 && (
            <div className="billing-search-results" role="listbox" aria-label="Patient search results">
              {patientMatches.map((match) => (
                <button
                  type="button"
                  role="option"
                  aria-selected={patient?.id === match.id}
                  key={match.id}
                  onClick={() => {
                    setPatient(match);
                    setPatientMatches([]);
                    setPatientQuery('');
                    setPaymentBillId('');
                  }}
                >
                  <UserRound aria-hidden="true" />
                  <span>{getPatientName(match)} · {match.uhid || match.id}</span>
                </button>
              ))}
            </div>
          )}
        </form>
        {patient && (
          <div className="billing-selected-patient">
            <span className="billing-selected-avatar"><UserRound aria-hidden="true" /></span>
            <div className="billing-selected-copy">
              <strong>{getPatientName(patient)}</strong>
              <small>{patient.uhid || patient.id}</small>
            </div>
          </div>
        )}
      </section>

      {error && <div className="billing-error" role="alert"><AlertCircle />{error}</div>}
      {!patient ? (
        <div className="billing-empty-state"><UserRound /><strong>Select a patient to view billing records.</strong></div>
      ) : (
        <>
          <section className="billing-overview-grid">
            <article className="billing-records-card">
              <header className="billing-card-heading billing-records-heading">
                <div><span className="billing-card-kicker">PATIENT BILLING</span><h2>Bills</h2></div>
                <span>{bills.length} records</span>
              </header>
              {loading ? <p className="billing-state">Loading billing records…</p> : (
                <div className="billing-table-wrap">
                  <table className="billing-records-table">
                    <thead><tr><th>BILL</th><th>STATUS</th><th>TOTAL</th><th>PAID</th><th>DUE</th></tr></thead>
                    <tbody>
                      {bills.map((bill) => (
                        <tr key={bill.id}>
                          <td><strong className="billing-bill-id">{bill.billNumber || bill.id}</strong></td>
                          <td>{bill.status}</td>
                          <td>{money(bill.grandTotal)}</td>
                          <td>{money(bill.paidAmount)}</td>
                          <td>{money(bill.outstandingAmount)}</td>
                        </tr>
                      ))}
                      {!bills.length && <tr><td colSpan="5" className="billing-empty-cell">No bills for this patient.</td></tr>}
                    </tbody>
                  </table>
                </div>
              )}
            </article>
            <article className="billing-summary-card">
              <header className="billing-card-heading"><FileText /><div><span className="billing-card-kicker">READY TO BILL</span><h2>Unbilled charges</h2></div></header>
              <p className="billing-summary-total">{money(unbilledCharges.reduce((sum, item) => sum + Number(item.grossAmount || 0), 0))}</p>
              <span>{unbilledCharges.length} charges</span>
              <button type="button" className="billing-add-button" onClick={createBill} disabled={!unbilledCharges.length || submitting}>
                <FileText aria-hidden="true" /> Create &amp; issue bill
              </button>
            </article>
          </section>

          <section className="billing-create-grid">
            <article className="billing-facility-card">
              <header className="billing-card-heading"><div><span className="billing-card-kicker">CONFIGURED CATALOG</span><h2>Add patient charge</h2></div></header>
              <form className="billing-charge-form" onSubmit={addCharge}>
                <label className="billing-field">
                  <span>Service</span>
                  <select required value={serviceId} onChange={(event) => setServiceId(event.target.value)}>
                    <option value="">Select a configured service</option>
                    {services.map((service) => (
                      <option key={service.id} value={service.id}>{service.name} · {money(service.defaultPrice)}</option>
                    ))}
                  </select>
                </label>
                <label className="billing-field"><span>Quantity</span><input type="number" min="0.001" step="0.001" value={quantity} onChange={(event) => setQuantity(event.target.value)} required /></label>
                <button type="submit" className="billing-add-button" disabled={!serviceId || submitting}><Plus aria-hidden="true" /> Add charge</button>
              </form>
              <div className="billing-charge-list">
                {charges.map((charge) => (
                  <div key={charge.id}><span>{services.find((service) => service.id === charge.serviceId)?.name || charge.serviceId} · {charge.quantity}</span><strong>{money(charge.grossAmount)}</strong></div>
                ))}
                {!charges.length && <p>No charges have been recorded for this patient.</p>}
              </div>
            </article>

            <article className="billing-payment-card">
              <header className="billing-card-heading"><div><span className="billing-card-kicker">PAYMENT COLLECTION</span><h2>Record payment</h2></div><CreditCard /></header>
              <form className="billing-charge-form" onSubmit={collectPayment}>
                <label className="billing-field">
                  <span>Outstanding bill</span>
                  <select required value={paymentBillId} onChange={(event) => setPaymentBillId(event.target.value)}>
                    <option value="">Select a bill</option>
                    {outstandingBills.map((bill) => <option key={bill.id} value={bill.id}>{bill.billNumber || bill.id} · due {money(bill.outstandingAmount)}</option>)}
                  </select>
                </label>
                <label className="billing-field">
                  <span>Payment method</span>
                  <select required value={paymentMethodId} onChange={(event) => setPaymentMethodId(event.target.value)}>
                    <option value="">Select a payment method</option>
                    {paymentMethods.map((method) => <option key={method.id} value={method.id}>{method.name}</option>)}
                  </select>
                </label>
                <label className="billing-field"><span>Amount (INR)</span><input required type="number" min="0.01" step="0.01" value={paymentAmount} onChange={(event) => setPaymentAmount(event.target.value)} /></label>
                <label className="billing-field"><span>Reference (optional)</span><input value={referenceNumber} onChange={(event) => setReferenceNumber(event.target.value)} /></label>
                <button type="submit" className="billing-add-button" disabled={!paymentBillId || !paymentMethodId || Number(paymentAmount) <= 0 || submitting}>
                  <CreditCard aria-hidden="true" /> Record payment
                </button>
              </form>
            </article>
          </section>
        </>
      )}
    </section>
  );
}
