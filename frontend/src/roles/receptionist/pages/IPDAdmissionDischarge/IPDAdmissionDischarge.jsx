import './IPDAdmissionDischarge.css';

import { useState } from 'react';
import { Alert, Button, TextField } from '@mui/material';

import { useDemo } from '../../context/DemoContext';
import PaymentDialog from '../../components/PaymentDialog';
import { money, stamp, person, doctorName } from '../../utils/display';
import {
  Page,
  Panel,
  Select,
  Status,
  Timeline,
  DataTable,
  DetailDialog,
  PatientLabel,
  PatientPicker,
} from '../../components/Shared';

export default function IPDAdmissionDischarge() {
  const { state: s, act } = useDemo();
  const [requestOpen, setRequestOpen] = useState(false);
  const [data, setData] = useState({
    patientId: '',
    doctorId: '',
    type: 'Planned',
    reason: '',
    ward: 'General',
    attendant: '',
    mobile: '',
    deposit: '3000',
  });
  const [selected, setSelected] = useState(null);
  const [payment, setPayment] = useState(null);
  const [requestTimeline, setRequestTimeline] = useState(null);
  const [ward, setWard] = useState('');
  const change = (key, value) => setData((d) => ({ ...d, [key]: value }));
  const patient = s.patients.find((p) => p.id === data.patientId);
  const ipd = s.ipd.find((i) => i.id === selected);
  return (
    <Page
      title="IPD admission & discharge"
      subtitle="Coordinate inpatient care, with approval gates at every handover."
      action={
        <Button variant="contained" onClick={() => setRequestOpen(true)}>
          + Admission request
        </Button>
      }
    >
      <Alert severity="info" sx={{ mb: 3 }}>
        Admission requests do not reserve beds. Authorized confirmation, clinical approval, billing
        clearance and cleaning release are available only in Demo Tools.
      </Alert>
      <Panel
        title="Bed availability"
        subtitle="Reserved, blocked, maintenance and cleaning-pending beds are excluded from availability"
        action={
          <Select
            label="Ward"
            value={ward}
            onChange={setWard}
            options={[{ value: '', label: 'All wards' }, 'General', 'Private', 'ICU']}
          />
        }
      >
        <div className="rx-panel-body">
          <div className="rx-bed-legend">
            {[
              'Available',
              'Occupied',
              'Cleaning Pending',
              'Reserved',
              'Blocked',
              'Maintenance',
            ].map((status) => (
              <span key={status}>
                {status}:{' '}
                <b>
                  {s.beds.filter((b) => b.status === status && (!ward || b.ward === ward)).length}
                </b>
              </span>
            ))}
          </div>
          <div className="rx-bed-grid">
            {s.beds
              .filter((b) => !ward || b.ward === ward)
              .map((b) => (
                <div key={b.id} className={`rx-bed ${b.status}`}>
                  <b>{b.id}</b>
                  {b.ward}
                  <small className="rx-subline">{b.status}</small>
                </div>
              ))}
          </div>
        </div>
      </Panel>
      <Panel title="Admission requests">
        <DataTable
          rows={s.requests.map((r) => ({
            ...r,
            patient: person(s, r.patientId),
            doctor: doctorName(s, r.doctorId),
          }))}
          columns={[
            { key: 'id', label: 'Request' },
            { key: 'patient', label: 'Patient', render: (r) => <PatientLabel id={r.patientId} /> },
            { key: 'doctor', label: 'Admitting doctor' },
            { key: 'ward', label: 'Preferred ward' },
            { key: 'deposit', label: 'Proposed deposit', render: (r) => money(r.deposit) },
            { key: 'status', label: 'Request status', render: (r) => <Status value={r.status} /> },
            {
              key: 'action',
              label: '',
              sort: false,
              render: (r) => <Button onClick={() => setRequestTimeline(r.id)}>View request</Button>,
            },
          ]}
        />
      </Panel>
      <Panel
        title="IPD patients & discharge desk"
        subtitle="Payment Clear and authorized Billing Clearance are separate gates"
      >
        <DataTable
          rows={s.ipd.map((i) => ({
            ...i,
            patient: person(s, i.patientId),
            doctor: doctorName(s, i.doctorId),
            outstanding: i.total - i.paid,
          }))}
          columns={[
            { key: 'id', label: 'IPD number' },
            { key: 'patient', label: 'Patient', render: (i) => <PatientLabel id={i.patientId} /> },
            { key: 'bedId', label: 'Bed' },
            { key: 'doctor', label: 'Doctor' },
            {
              key: 'status',
              label: 'Admission status',
              render: (i) => <Status value={i.status} />,
            },
            {
              key: 'clinical',
              label: 'Doctor approval',
              render: (i) => <Status value={i.clinical ? 'Approved' : 'Pending'} />,
            },
            { key: 'outstanding', label: 'Outstanding', render: (i) => money(i.outstanding) },
            {
              key: 'clearance',
              label: 'Billing clearance',
              render: (i) => <Status value={i.clearance ? 'Authorized Clear' : 'Pending'} />,
            },
            {
              key: 'action',
              label: '',
              sort: false,
              render: (i) => <Button onClick={() => setSelected(i.id)}>Discharge desk</Button>,
            },
          ]}
        />
      </Panel>
      {requestOpen && (
        <DetailDialog
          open
          title="Admission request • existing patient only"
          onClose={() => setRequestOpen(false)}
          actions={
            <Button
              variant="contained"
              onClick={async () => {
                if (await act('requestAdmission', data)) {
                  setRequestOpen(false);
                  setData({
                    patientId: '',
                    doctorId: '',
                    type: 'Planned',
                    reason: '',
                    ward: 'General',
                    attendant: '',
                    mobile: '',
                    deposit: '3000',
                  });
                }
              }}
            >
              Submit for approval
            </Button>
          }
        >
          <div className="rx-form-grid">
            <div className="rx-full">
              <PatientPicker
                value={data.patientId}
                onChange={(v) => {
                  const chosen = s.patients.find((p) => p.id === v);
                  setData((d) => ({
                    ...d,
                    patientId: v,
                    doctorId: chosen?.adviceDoctorId || '',
                    reason: chosen?.advice || '',
                  }));
                }}
              />
            </div>
            <div className="rx-full">
              <Alert severity={patient?.advice ? 'success' : 'warning'}>
                {patient?.advice
                  ? `Verified demo doctor admission advice: ${patient.advice}`
                  : 'Choose a patient with doctor admission advice. No new-patient registration is available here.'}
              </Alert>
            </div>
            <Select
              label="Admitting doctor"
              value={data.doctorId}
              onChange={(v) => change('doctorId', v)}
              options={s.doctors
                .filter((d) => d.id === patient?.adviceDoctorId)
                .map((d) => ({ value: d.id, label: d.name }))}
            />
            <Select
              label="Admission type"
              value={data.type}
              onChange={(v) => change('type', v)}
              options={['Planned', 'Emergency', 'Referral']}
            />
            <TextField
              label="Reason for admission"
              value={data.reason}
              onChange={(e) => change('reason', e.target.value)}
            />
            <Select
              label="Preferred ward"
              value={data.ward}
              onChange={(v) => change('ward', v)}
              options={['General', 'Private', 'ICU'].map((w) => ({
                value: w,
                label: `${w} • ${s.beds.filter((b) => b.ward === w && b.status === 'Available').length} available`,
              }))}
            />
            <TextField
              label="Attendant name"
              value={data.attendant}
              onChange={(e) => change('attendant', e.target.value)}
            />
            <TextField
              label="Attendant mobile"
              value={data.mobile}
              onChange={(e) => change('mobile', e.target.value)}
            />
            <TextField
              label="Proposed deposit (not yet collected)"
              type="number"
              value={data.deposit}
              onChange={(e) => change('deposit', e.target.value)}
            />
          </div>
        </DetailDialog>
      )}
      {requestTimeline && (
        <DetailDialog
          open
          title={`Admission request • ${requestTimeline}`}
          onClose={() => setRequestTimeline(null)}
        >
          {(() => {
            const r = s.requests.find((x) => x.id === requestTimeline);
            return (
              <>
                <dl>
                  <dt>Patient</dt>
                  <dd>{person(s, r.patientId)}</dd>
                  <dt>Reason</dt>
                  <dd>{r.reason}</dd>
                  <dt>Attendant</dt>
                  <dd>
                    {r.attendant} • {r.mobile}
                  </dd>
                  <dt>Preferred ward</dt>
                  <dd>{r.ward}</dd>
                  <dt>Proposed deposit</dt>
                  <dd>{money(r.deposit)}</dd>
                </dl>
                <Timeline rows={r.timeline} />
              </>
            );
          })()}
        </DetailDialog>
      )}
      {ipd && (
        <DetailDialog open title={`Discharge desk • ${ipd.id}`} onClose={() => setSelected(null)}>
          <h3>{person(s, ipd.patientId)}</h3>
          <p>
            {ipd.bedId} • {doctorName(s, ipd.doctorId)}
          </p>
          <h3>Doctor discharge summary</h3>
          <Alert severity={ipd.clinical ? 'success' : 'warning'}>{ipd.summary}</Alert>
          <div className="rx-clearance-grid">
            {[
              ['Clinical approval', ipd.clinical],
              ['Payment clear', ipd.paid >= ipd.total],
              ['Authorized billing clearance', ipd.clearance],
              ['Documents & medicines handed over', ipd.handover],
            ].map(([label, ok]) => (
              <div key={label}>
                <span>{label}</span>
                <Status value={ok ? 'Clear' : 'Pending'} />
              </div>
            ))}
          </div>
          <dl>
            <dt>Final bill</dt>
            <dd>{money(ipd.total)}</dd>
            <dt>Deposit / payments</dt>
            <dd>{money(ipd.paid)}</dd>
            <dt>Outstanding</dt>
            <dd>{money(ipd.total - ipd.paid)}</dd>
          </dl>
          <h3>Deposit & payment history</h3>
          {s.payments
            .filter((p) => p.targetId === ipd.id)
            .map((p) => (
              <div className="rx-ipd-payment" key={p.id}>
                {p.id} • {money(p.amount)} • {p.method}
                <small>{stamp(p.at)}</small>
              </div>
            ))}
          <div className="rx-flex rx-space">
            {ipd.status === 'Admitted' && (
              <>
                {ipd.paid < ipd.total && (
                  <Button variant="contained" onClick={() => setPayment(ipd)}>
                    Record payment
                  </Button>
                )}
                <Button
                  disabled={!ipd.clinical || !ipd.clearance || ipd.paid < ipd.total || ipd.handover}
                  onClick={async () => { await act('handover', { id: ipd.id }); }}
                >
                  Record handover
                </Button>
                <Button
                  variant="outlined"
                  disabled={
                    !ipd.clinical || !ipd.clearance || ipd.paid < ipd.total || !ipd.handover
                  }
                  onClick={async () => { await act('checkout', { id: ipd.id }); }}
                >
                  Complete checkout
                </Button>
              </>
            )}
          </div>
          <h3>Discharge timeline</h3>
          <Timeline rows={ipd.timeline} />
        </DetailDialog>
      )}
      {payment && <PaymentDialog target={payment} onClose={() => setPayment(null)} />}
    </Page>
  );
}
