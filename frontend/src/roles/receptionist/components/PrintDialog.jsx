import { Printer } from 'lucide-react';
import { Button, Dialog, DialogTitle, DialogActions, DialogContent } from '@mui/material';

import { useDemo } from '../context/DemoContext';
import { money, stamp, person, doctorName } from '../utils/display';

export default function PrintDialog({ record, kind, onClose }) {
  const { state, act } = useDemo();
  const doctor = state.doctors.find((d) => d.id === record?.doctorId);
  if (!record) return null;
  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="sm" className="rx-print-dialog">
      <DialogTitle>{kind === 'token' ? 'Patient token' : 'Payment receipt'} • Demo</DialogTitle>
      <DialogContent>
        <article id="rx-print-document">
          <div className="rx-print-brand">✚</div>
          <h1>City Care Hospital</h1>
          <p>Main Branch • 24, MG Road, Pune • 020 4000 1200</p>
          <hr />
          <h2>{kind === 'token' ? 'OPD PATIENT TOKEN' : 'PAYMENT RECEIPT'}</h2>
          {kind === 'token' ? (
            <>
              <div className="rx-token-number">{record.token}</div>
              <dl>
                <dt>Patient</dt>
                <dd>{person(state, record.patientId)}</dd>
                <dt>Patient ID</dt>
                <dd>{record.patientId}</dd>
                <dt>Appointment</dt>
                <dd>{record.id}</dd>
                <dt>Doctor</dt>
                <dd>{doctorName(state, record.doctorId)}</dd>
                <dt>Department / Room</dt>
                <dd>
                  {doctor?.department} / {doctor?.room}
                </dd>
                <dt>Date / Time</dt>
                <dd>
                  {record.date} • {record.time}
                </dd>
              </dl>
            </>
          ) : (
            <dl>
              <dt>Receipt number</dt>
              <dd>{record.id}</dd>
              <dt>Patient</dt>
              <dd>
                {person(state, record.patientId)} • {record.patientId}
              </dd>
              <dt>Bill reference</dt>
              <dd>{record.targetId}</dd>
              <dt>Amount received</dt>
              <dd>{money(record.amount)}</dd>
              <dt>Method</dt>
              <dd>{record.method}</dd>
              <dt>Transaction reference</dt>
              <dd>{record.reference || 'Cash payment'}</dd>
              <dt>Date / Time</dt>
              <dd>{stamp(record.at)}</dd>
              <dt>Status at payment</dt>
              <dd>{record.status}</dd>
            </dl>
          )}
          <hr />
          <p>Demo Mode • This document is for demonstration only.</p>
        </article>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
        <Button
          variant="contained"
          startIcon={<Printer size={16} />}
          onClick={async () => {
            if (await act('print', { id: record.id, kind })) window.print();
          }}
        >
          Print / audited reprint
        </Button>
      </DialogActions>
    </Dialog>
  );
}
