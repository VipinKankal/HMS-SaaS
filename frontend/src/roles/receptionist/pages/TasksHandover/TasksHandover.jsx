import './TasksHandover.css';

import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Alert, Button, TextField } from '@mui/material';

import { useDemo } from '../../context/DemoContext';
import BookingDialog from '../../components/BookingDialog';
import PaymentDialog from '../../components/PaymentDialog';
import { stamp, person, doctorName } from '../../utils/display';
import { Page, Panel, Status, DataTable, PatientLabel } from '../../components/Shared';

export default function TasksHandover() {
  const { state: s, act } = useDemo();
  const navigate = useNavigate();
  const [text, setText] = useState('');
  const [handover, setHandover] = useState('');
  const [followup, setFollowup] = useState(null);
  const [payment, setPayment] = useState(null);
  return (
    <Page
      title="Tasks & handover"
      subtitle="Close the loop on follow-ups and leave a clear trail for the next shift."
    >
      <div className="rx-task-summary">
        <span>
          <b>{s.tasks.filter((t) => t.status === 'Pending').length}</b> pending tasks
        </span>
        <span>
          <b>{s.followups.filter((f) => f.status === 'Due').length}</b> follow-ups due
        </span>
        <span>
          <b>{s.followups.filter((f) => f.status === 'Missed').length}</b> missed follow-ups
        </span>
        <span>
          <b>{s.requests.filter((r) => r.status === 'Pending Approval').length}</b> pending
          admissions
        </span>
      </div>
      <Panel
        title="Doctor-advised follow-ups"
        subtitle="Eligibility is checked against the selected patient and advising doctor"
      >
        <DataTable
          rows={s.followups.map((f) => ({
            ...f,
            patient: person(s, f.patientId),
            doctor: doctorName(s, f.doctorId),
          }))}
          columns={[
            { key: 'patient', label: 'Patient', render: (f) => <PatientLabel id={f.patientId} /> },
            { key: 'doctor', label: 'Advising doctor' },
            { key: 'due', label: 'Due date' },
            { key: 'advice', label: 'Doctor advice' },
            {
              key: 'eligibility',
              label: 'Eligibility',
              render: (f) => <Status value={f.eligibility} />,
            },
            {
              key: 'status',
              label: 'Follow-up status',
              render: (f) => <Status value={f.status} />,
            },
            { key: 'reminder', label: 'Reminder' },
            {
              key: 'action',
              label: '',
              sort: false,
              render: (f) => (
                <div className="rx-actions">
                  <Button
                    disabled={f.reminder !== 'Not sent'}
                    onClick={async () => { await act('reminder', { id: f.id }); }}
                  >
                    Record reminder
                  </Button>
                  <Button disabled={f.status === 'Booked'} onClick={() => setFollowup(f)}>
                    Book follow-up
                  </Button>
                </div>
              ),
            },
          ]}
        />
      </Panel>
      <div className="rx-two-col">
        <Panel title="Pending tasks & task history">
          <div className="rx-panel-body">
            <div className="rx-flex">
              <TextField
                size="small"
                label="New front desk task"
                value={text}
                onChange={(e) => setText(e.target.value)}
              />
                <Button
                  variant="contained"
                  onClick={async () => {
                    if (await act('task', { text })) setText('');
                  }}
                >
                Add task
              </Button>
            </div>
            {s.tasks.map((t) => (
              <div key={t.id} className="rx-task-row">
                <span>
                  {t.text}
                  <small className="rx-subline">{t.id}</small>
                </span>
                {t.status === 'Pending' ? (
                  <Button onClick={async () => { await act('task', { id: t.id }); }}>Complete</Button>
                ) : (
                  <Status value="Completed" />
                )}
              </div>
            ))}
          </div>
        </Panel>
        <Panel title="Admission & discharge exceptions">
          <div className="rx-panel-body">
            {s.requests
              .filter((r) => r.status === 'Pending Approval')
              .map((r) => (
                <div className="rx-task-row" key={r.id}>
                  <span>
                    {r.id} • {person(s, r.patientId)}
                    <small className="rx-subline">Awaiting admission approval</small>
                  </span>
                </div>
              ))}
            {s.ipd
              .filter(
                (i) => i.status === 'Admitted' && i.clinical && (!i.clearance || i.paid < i.total)
              )
              .map((i) => (
                <div key={i.id} className="rx-task-row">
                  <span>
                    {i.id} • {person(s, i.patientId)}
                    <small className="rx-subline">
                      {i.paid < i.total
                        ? 'Outstanding payment'
                        : 'Awaiting authorized billing clearance'}
                    </small>
                  </span>
                </div>
              ))}
            <Button onClick={() => navigate('/receptionist/ipd-admission-discharge')}>
              Open IPD desk →
            </Button>
          </div>
        </Panel>
      </div>
      <Panel title="Shift handover" subtitle="Record pending work, exceptions and priorities">
        <div className="rx-panel-body">
          <TextField
            label="Handover notes"
            fullWidth
            multiline
            rows={4}
            value={handover}
            onChange={(e) => setHandover(e.target.value)}
          />
          <Button
            sx={{ mt: 2 }}
            variant="contained"
            onClick={async () => {
              if (await act('shift', { text: handover, author: s.profile.name })) setHandover('');
            }}
          >
            Save shift handover
          </Button>
          {s.handovers.length ? (
            s.handovers.map((h) => (
              <div key={h.id} className="rx-handover-note">
                <strong>
                  {h.author} • {stamp(h.at)}
                </strong>
                <p>{h.text}</p>
              </div>
            ))
          ) : (
            <Alert severity="info" sx={{ mt: 2 }}>
              No shift handover saved yet.
            </Alert>
          )}
        </div>
      </Panel>
      {followup && (
        <BookingDialog
          followup={followup}
          onClose={() => setFollowup(null)}
          onBooked={(a) => {
            if (a.fee > 0) setPayment(a);
          }}
        />
      )}
      {payment && <PaymentDialog target={payment} onClose={() => setPayment(null)} />}
    </Page>
  );
}
