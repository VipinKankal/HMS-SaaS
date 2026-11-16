import { useState } from 'react';
import { Alert, Button, TextField } from '@mui/material';

import { Select, DetailDialog } from './Shared';
import { useDemo } from '../context/DemoContext';
import { money, person } from '../utils/display';

export default function PaymentDialog({ target, onClose, onPaid }) {
  const { state, act } = useDemo();
  const [amount, setAmount] = useState(String((target.total ?? target.fee) - target.paid));
  const [method, setMethod] = useState('Cash');
  const [reference, setReference] = useState('');
  const current = [...state.appointments, ...state.ipd].find((x) => x.id === target.id) || target;
  const due = (current.total ?? current.fee) - current.paid;
  return (
    <DetailDialog
      open
      title={`Record payment • ${current.id}`}
      onClose={onClose}
      actions={
        <Button
          variant="contained"
          onClick={async () => {
            const response = await act('payment', { targetId: current.id, amount, method, reference });
            if (response.ok) {
              onClose();
              onPaid?.(response.result);
            }
          }}
        >
          Record payment
        </Button>
      }
    >
      <Alert severity="info">
        {person(state, current.patientId)} • Total {money(current.total ?? current.fee)} • Paid{' '}
        {money(current.paid)} • Outstanding {money(due)}
      </Alert>
      <div className="rx-form-grid rx-space">
        <TextField
          type="number"
          label="Amount received"
          value={amount}
          onChange={(e) => setAmount(e.target.value)}
          slotProps={{ htmlInput: { min: 0.01, max: due, step: 0.01 } }}
        />
        <Select
          label="Payment method"
          value={method}
          onChange={setMethod}
          options={['Cash', 'UPI', 'Card', 'Bank Transfer', 'Advance adjustment']}
        />
        <TextField
          label="Transaction / advance reference"
          value={reference}
          onChange={(e) => setReference(e.target.value)}
        />
      </div>
      <p className="rx-muted">
        Advance adjustments use the patient’s unused cancelled-appointment credit. Payments do not
        grant authorized billing clearance.
      </p>
    </DetailDialog>
  );
}
