import './ProfileSecurity.css';

import { useState } from 'react';
import { ShieldCheck } from 'lucide-react';
import { Alert, Button, TextField } from '@mui/material';

import { stamp } from '../../utils/display';
import { useDemo } from '../../context/DemoContext';
import { Page, Panel, Select, Status, DataTable } from '../../components/Shared';

export default function ProfileSecurity() {
  const { state: s, act } = useDemo();
  const [profile, setProfile] = useState(s.profile);
  const [actor, setActor] = useState('');
  const [date, setDate] = useState('');
  return (
    <Page
      title="Profile & security"
      subtitle="Your branch identity, session and permission boundaries."
    >
      <div className="rx-two-col">
        <Panel title="Receptionist profile">
          <form
            className="rx-panel-body"
            onSubmit={async (e) => {
              e.preventDefault();
              await act('profile', profile);
            }}
          >
            <div className="rx-profile-avatar">
              {profile.name
                .split(' ')
                .map((n) => n[0])
                .slice(0, 2)
                .join('')}
            </div>
            <div className="rx-form-grid">
              {['name', 'email', 'mobile'].map((key) => (
                <TextField
                  key={key}
                  label={
                    key === 'name' ? 'Full name' : key === 'email' ? 'Email address' : 'Mobile'
                  }
                  value={profile[key]}
                  onChange={(e) => setProfile((p) => ({ ...p, [key]: e.target.value }))}
                />
              ))}
            </div>
            <Button variant="contained" type="submit">
              Save profile
            </Button>
          </form>
        </Panel>
        <Panel title="Branch & demo session">
          <div className="rx-panel-body">
            <dl>
              <dt>Hospital</dt>
              <dd>City Care Hospital</dd>
              <dt>Branch</dt>
              <dd>Main Branch</dd>
              <dt>Role</dt>
              <dd>Receptionist</dd>
              <dt>Session</dt>
              <dd>Local demo session</dd>
              <dt>Data storage</dt>
              <dd>This browser • LocalStorage</dd>
              <dt>Application version</dt>
              <dd>Receptionist V2.0</dd>
            </dl>
            <Alert severity="info">
              Demo changes persist on this browser. Demo Tools can restore seed data. Use the topbar
              logout button to end this demo session.
            </Alert>
          </div>
        </Panel>
      </div>
      <Panel title="Role permissions" subtitle="Enforced in the UI and mock service">
        <div className="rx-panel-body rx-permissions">
          {[
            'Register new patients',
            'Book existing-patient appointments',
            'Check-in and record late / missed arrivals',
            'Collect payments and print receipts',
            'Submit admission requests',
            'Record cleared discharge handover and checkout',
          ].map((p) => (
            <div key={p}>
              <ShieldCheck size={14} /> {p} <Status value="Allowed" />
            </div>
          ))}
          {[
            'Approve admissions or assign beds',
            'Grant clinical discharge approval',
            'Authorize billing clearance',
            'Complete consultations / call next token',
            'Release beds after cleaning',
            'Apply patient corrections or refunds',
          ].map((p) => (
            <div key={p}>
              {p} <Status value="Restricted" />
            </div>
          ))}
        </div>
      </Panel>
      <Panel
        title="Audit activity explorer"
        subtitle="Includes payments, print attempts, corrections and authorized demo events"
      >
        <DataTable
          rows={s.audit.filter(
            (a) => (!actor || a.actor === actor) && (!date || a.at.startsWith(date))
          )}
          filters={
            <>
              <Select
                label="Actor"
                value={actor}
                onChange={setActor}
                options={[
                  { value: '', label: 'All actors' },
                  'Receptionist',
                  'Demo Simulator',
                  'System',
                ]}
              />
              <TextField
                size="small"
                label="Activity date"
                type="date"
                value={date}
                onChange={(e) => setDate(e.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
              />
            </>
          }
          columns={[
            { key: 'id', label: 'Audit ID' },
            { key: 'text', label: 'Activity' },
            { key: 'actor', label: 'Actor' },
            { key: 'at', label: 'Date / time', render: (a) => stamp(a.at) },
          ]}
        />
      </Panel>
      <Panel title="Correction requests">
        <DataTable
          rows={s.corrections}
          columns={[
            { key: 'id', label: 'Request ID' },
            {
              key: 'patientId',
              label: 'Patient / record',
              render: (c) => c.patientId || c.recordId,
            },
            { key: 'reason', label: 'Requested correction' },
            { key: 'status', label: 'Status', render: (c) => <Status value={c.status} /> },
          ]}
        />
      </Panel>
    </Page>
  );
}
