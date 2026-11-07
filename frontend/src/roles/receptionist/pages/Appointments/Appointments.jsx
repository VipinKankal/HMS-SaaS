import './Appointments.css';

import { useState } from 'react';
import { Button, TextField } from '@mui/material';
import { useSearchParams } from 'react-router-dom';

import { useDemo } from '../../context/DemoContext';
import PrintDialog from '../../components/PrintDialog';
import { money, doctorName } from '../../utils/display';
import BookingDialog from '../../components/BookingDialog';
import PaymentDialog from '../../components/PaymentDialog';
import {
  Page,
  Panel,
  Select,
  Status,
  Timeline,
  DataTable,
  DetailDialog,
  PatientLabel,
} from '../../components/Shared';

export default function Appointments() {
  const { state: s, act } = useDemo();
  const [params] = useSearchParams();
  const [booking, setBooking] = useState(!!params.get('patient'));
  const [payment, setPayment] = useState(null);
  const [print, setPrint] = useState(null);
  const [timeline, setTimeline] = useState(null);
  const [reschedule, setReschedule] = useState(null);
  const [status, setStatus] = useState('');
  const [doctor, setDoctor] = useState('');
  const [date, setDate] = useState('');
  const [cancel, setCancel] = useState(null);
  const rows = s.appointments
    .filter(
      (a) =>
        (!status || a.status === status) &&
        (!doctor || a.doctorId === doctor) &&
        (!date || a.date === date)
    )
    .map((a) => ({
      ...a,
      patient: s.patients.find((p) => p.id === a.patientId)?.name,
      doctor: doctorName(s, a.doctorId),
    }));
  return (
    <Page
      title="Appointments"
      subtitle="Existing patients only. Schedule, collect payment and check in at one desk."
      action={
        <Button variant="contained" onClick={() => setBooking(true)}>
          + New appointment
        </Button>
      }
    >
      <Panel
        title="Appointment desk"
        subtitle="Walk-ins, repeat visits, referrals and advised follow-ups"
      >
        <DataTable
          rows={rows}
          filters={
            <>
              <Select
                label="Status"
                value={status}
                onChange={setStatus}
                options={[
                  { value: '', label: 'All statuses' },
                  'Booked',
                  'Checked-in',
                  'Serving',
                  'Late',
                  'Missed',
                  'Completed',
                  'Cancelled',
                ]}
              />
              <Select
                label="Doctor"
                value={doctor}
                onChange={setDoctor}
                options={[
                  { value: '', label: 'All doctors' },
                  ...s.doctors.map((d) => ({ value: d.id, label: d.name })),
                ]}
              />
              <TextField
                size="small"
                label="Date"
                type="date"
                value={date}
                onChange={(e) => setDate(e.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
              />
            </>
          }
          columns={[
            {
              key: 'id',
              label: 'Appointment',
              render: (a) => (
                <span>
                  {a.id}
                  <small className="rx-subline">
                    {a.date} • {a.time}
                  </small>
                </span>
              ),
            },
            { key: 'patient', label: 'Patient', render: (a) => <PatientLabel id={a.patientId} /> },
            {
              key: 'doctor',
              label: 'Doctor',
              render: (a) => (
                <span>
                  {a.doctor}
                  <small className="rx-subline">{a.type}</small>
                </span>
              ),
            },
            { key: 'status', label: 'Status', render: (a) => <Status value={a.status} /> },
            { key: 'token', label: 'Token' },
            {
              key: 'paid',
              label: 'Payment',
              render: (a) => (
                <span>
                  {money(a.paid)} / {money(a.fee)}
                </span>
              ),
            },
            {
              key: 'actions',
              label: 'Actions',
              sort: false,
              render: (a) => (
                <div className="rx-actions">
                  <Button onClick={() => setTimeline(a.id)}>Timeline</Button>
                  {!['Completed', 'Cancelled', 'Serving'].includes(a.status) && (
                    <>
                      <Button onClick={() => setReschedule({ ...a })}>Reschedule</Button>
                      <Button color="error" onClick={() => setCancel(a)}>
                        Cancel
                      </Button>
                      {a.paid < a.fee && <Button onClick={() => setPayment(a)}>Pay</Button>}
                      {['Booked', 'Late', 'Missed'].includes(a.status) && (
                         <Button
                           onClick={async () => { await act('appointment', { id: a.id, status: 'Checked-in' }); }}
                         >
                           Check-in
                         </Button>
                      )}
                      {['Booked', 'Checked-in'].includes(a.status) && (
                         <Button onClick={async () => { await act('appointment', { id: a.id, status: 'Late' }); }}>
                           Late arrival
                         </Button>
                      )}
                    </>
                  )}
                  {a.token && <Button onClick={() => setPrint(a)}>Print token</Button>}
                </div>
              ),
            },
          ]}
        />
      </Panel>
      {booking && (
        <BookingDialog
          patientId={params.get('patient') || ''}
          onClose={() => setBooking(false)}
          onBooked={(a) => {
            if (a.fee > 0) setPayment(a);
          }}
        />
      )}
      {payment && <PaymentDialog target={payment} onClose={() => setPayment(null)} />}
      {print && <PrintDialog record={print} kind="token" onClose={() => setPrint(null)} />}
      {timeline && (
        <DetailDialog
          open
          title={`Appointment timeline • ${timeline}`}
          onClose={() => setTimeline(null)}
        >
          <Timeline rows={s.appointments.find((a) => a.id === timeline)?.timeline} />
        </DetailDialog>
      )}
      {reschedule && (
        <DetailDialog
          open
          title={`Reschedule ${reschedule.id}`}
          onClose={() => setReschedule(null)}
          actions={
            <Button
              variant="contained"
              onClick={async () => {
                if (
                  await act('appointment', {
                    id: reschedule.id,
                    status: 'Rescheduled',
                    date: reschedule.date,
                    time: reschedule.time,
                  })
                )
                  setReschedule(null);
              }}
            >
              Confirm new slot
            </Button>
          }
        >
          <div className="rx-form-grid">
            <TextField
              label="Date"
              type="date"
              value={reschedule.date}
              onChange={(e) => setReschedule((a) => ({ ...a, date: e.target.value }))}
              slotProps={{ inputLabel: { shrink: true } }}
            />
            <TextField
              label="Time"
              type="time"
              value={reschedule.time}
              onChange={(e) => setReschedule((a) => ({ ...a, time: e.target.value }))}
              slotProps={{ inputLabel: { shrink: true } }}
            />
          </div>
        </DetailDialog>
      )}
      {cancel && (
        <DetailDialog
          open
          title="Cancel appointment?"
          onClose={() => setCancel(null)}
          actions={
            <Button
              color="error"
              variant="contained"
              onClick={async () => {
                if (await act('appointment', { id: cancel.id, status: 'Cancelled' })) setCancel(null);
              }}
            >
              Cancel appointment
            </Button>
          }
        >
          <p>
            {cancel.id} will be removed from the active schedule. Any existing payment remains in
            the audit trail and can be requested for refund or used as advance credit.
          </p>
        </DetailDialog>
      )}
    </Page>
  );
}
