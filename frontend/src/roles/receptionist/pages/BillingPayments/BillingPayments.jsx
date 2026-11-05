import './BillingPayments.css';

import { useState } from 'react';

import { Button } from '@mui/material';

import { useDemo } from '../../context/DemoContext';
import PrintDialog from '../../components/PrintDialog';
import PaymentDialog from '../../components/PaymentDialog';
import { money, stamp, person } from '../../utils/display';
import {
  Page,
  Panel,
  Select,
  Status,
  DataTable,
  PatientLabel,
  CorrectionDialog,
} from '../../components/Shared';

export default function BillingPayments() {
  const { state: s } = useDemo();
  const [payment, setPayment] = useState(null);
  const [receipt, setReceipt] = useState(null);
  const [correction, setCorrection] = useState(null);
  const [kind, setKind] = useState('');
  const [method, setMethod] = useState('');
  const bills = [
    ...s.appointments
      .filter((a) => a.status !== 'Cancelled')
      .map((a) => ({ ...a, total: a.fee, kind: 'OPD' })),
    ...s.ipd.map((i) => ({ ...i, kind: 'IPD' })),
  ].map((b) => ({ ...b, outstanding: b.total - b.paid, patient: person(s, b.patientId) }));
  const due = bills.reduce((sum, b) => sum + b.outstanding, 0);
  return (
    <Page title="Billing & payments" subtitle="Collect accurately. Keep every payment traceable.">
      <div className="rx-billing-summary">
        <div>
          <span>Total collected</span>
          <b>
            {money(
              s.payments
                .filter((p) => p.method !== 'Advance adjustment')
                .reduce((sum, p) => sum + p.amount, 0)
            )}
          </b>
        </div>
        <div>
          <span>Outstanding balance</span>
          <b>{money(due)}</b>
        </div>
        <div>
          <span>Payment transactions</span>
          <b>{s.payments.length}</b>
        </div>
        <div>
          <span>Correction / refund requests</span>
          <b>{s.corrections.filter((c) => c.id && !c.patientId).length}</b>
        </div>
      </div>
      <Panel title="Bills & outstanding balances">
        <DataTable
          rows={bills.filter((b) => !kind || b.kind === kind)}
          filters={
            <Select
              label="Bill type"
              value={kind}
              onChange={setKind}
              options={[{ value: '', label: 'All bills' }, 'OPD', 'IPD']}
            />
          }
          columns={[
            { key: 'id', label: 'Bill / visit ID' },
            { key: 'patient', label: 'Patient', render: (b) => <PatientLabel id={b.patientId} /> },
            { key: 'kind', label: 'Type' },
            { key: 'total', label: 'Bill total', render: (b) => money(b.total) },
            { key: 'paid', label: 'Paid / deposit', render: (b) => money(b.paid) },
            { key: 'outstanding', label: 'Outstanding', render: (b) => money(b.outstanding) },
            {
              key: 'status',
              label: 'Payment status',
              render: (b) => (
                <Status
                  value={b.outstanding <= 0 ? 'Payment Clear' : b.paid > 0 ? 'Partial' : 'Pending'}
                />
              ),
            },
            {
              key: 'actions',
              label: '',
              sort: false,
              render: (b) =>
                b.outstanding > 0 && b.status !== 'Checked out' ? (
                  <Button onClick={() => setPayment(b)}>Record payment</Button>
                ) : (
                  <span className="rx-muted">Cleared</span>
                ),
            },
          ]}
        />
      </Panel>
      <Panel
        title="Payment history"
        subtitle="Receipts, deposit history, advance adjustments and review requests"
      >
        <DataTable
          rows={s.payments
            .filter((p) => !method || p.method === method)
            .map((p) => ({ ...p, patient: person(s, p.patientId) }))}
          filters={
            <Select
              label="Payment method"
              value={method}
              onChange={setMethod}
              options={[
                { value: '', label: 'All methods' },
                'Cash',
                'UPI',
                'Card',
                'Bank Transfer',
                'Advance adjustment',
              ]}
            />
          }
          columns={[
            { key: 'id', label: 'Receipt' },
            { key: 'patient', label: 'Patient', render: (p) => <PatientLabel id={p.patientId} /> },
            { key: 'targetId', label: 'Bill reference' },
            { key: 'amount', label: 'Amount', render: (p) => money(p.amount) },
            { key: 'method', label: 'Method' },
            { key: 'reference', label: 'Transaction' },
            { key: 'at', label: 'Received', render: (p) => stamp(p.at) },
            { key: 'status', label: 'Status', render: (p) => <Status value={p.status} /> },
            {
              key: 'action',
              label: '',
              sort: false,
              render: (p) => (
                <div className="rx-actions">
                  <Button onClick={() => setReceipt(p)}>Receipt</Button>
                  <Button onClick={() => setCorrection({ id: p.id })}>Refund / correction</Button>
                </div>
              ),
            },
          ]}
        />
      </Panel>
      {payment && (
        <PaymentDialog target={payment} onClose={() => setPayment(null)} onPaid={setReceipt} />
      )}
      {receipt && <PrintDialog record={receipt} kind="receipt" onClose={() => setReceipt(null)} />}
      {correction && <CorrectionDialog record={correction} onClose={() => setCorrection(null)} />}
    </Page>
  );
}
