import './Patients.css';

import { useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';

import { Alert, Button, TextField } from '@mui/material';

import { useDemo } from '../../context/DemoContext';
import { doctorName, ageFromDob } from '../../utils/display';
import {
  Page,
  Panel,
  Select,
  Status,
  Timeline,
  DataTable,
  DetailDialog,
  CorrectionDialog,
} from '../../components/Shared';

export default function Patients() {
  const { state: s } = useDemo();
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const [gender, setGender] = useState('');
  const [blood, setBlood] = useState('');
  const [minAge, setMinAge] = useState('');
  const [correction, setCorrection] = useState(null);
  const [historyDate, setHistoryDate] = useState('');
  const patient = s.patients.find((p) => p.id === params.get('patient'));
  const appointments = s.appointments.filter((a) => a.patientId === patient?.id);
  const ipds = s.ipd.filter((i) => i.patientId === patient?.id);
  const followups = s.followups.filter((f) => f.patientId === patient?.id);
  const visits = [
    ...appointments.flatMap((a) =>
      a.timeline.map((t) => ({ ...t, text: `${a.id} • ${doctorName(s, a.doctorId)} • ${t.text}` }))
    ),
    ...ipds.flatMap((i) => i.timeline.map((t) => ({ ...t, text: `${i.id} • ${t.text}` }))),
  ]
    .filter((t) => !historyDate || t.at.startsWith(historyDate))
    .sort((a, b) => a.at.localeCompare(b.at));
  return (
    <Page
      title="Patients"
      subtitle="One connected patient record, across every visit."
      action={
        <Button variant="contained" onClick={() => navigate('/receptionist/patient-registration')}>
          Register new patient
        </Button>
      }
    >
      <Panel
        title="Patient directory"
        subtitle="Search demographics, review history or request a correction"
      >
        <DataTable
          rows={s.patients.filter(
            (p) =>
              (!gender || p.gender === gender) &&
              (!blood || p.bloodGroup === blood) &&
              (!minAge || Number(p.dob ? ageFromDob(p.dob) : p.age) >= Number(minAge))
          )}
          filters={
            <>
              <Select
                label="Gender"
                value={gender}
                onChange={setGender}
                options={[{ value: '', label: 'All genders' }, 'Male', 'Female', 'Other']}
              />
              <Select
                label="Blood group"
                value={blood}
                onChange={setBlood}
                options={[
                  { value: '', label: 'All groups' },
                  'A+',
                  'A-',
                  'B+',
                  'B-',
                  'O+',
                  'O-',
                  'AB+',
                  'AB-',
                ]}
              />
              <TextField
                size="small"
                label="Minimum age"
                type="number"
                value={minAge}
                onChange={(e) => setMinAge(e.target.value)}
              />
            </>
          }
          columns={[
            { key: 'id', label: 'Patient ID' },
            { key: 'name', label: 'Patient', render: (p) => <strong>{p.name}</strong> },
            { key: 'gender', label: 'Gender' },
            {
              key: 'dob',
              label: 'Age',
              render: (p) => `${p.dob ? ageFromDob(p.dob) : p.age} years`,
            },
            { key: 'mobile', label: 'Mobile' },
            { key: 'bloodGroup', label: 'Blood group' },
            {
              key: 'action',
              label: '',
              sort: false,
              render: (p) => (
                <Button onClick={() => setParams({ patient: p.id })}>View profile</Button>
              ),
            },
          ]}
        />
      </Panel>
      {patient && (
        <DetailDialog
          open
          title={`${patient.name} • ${patient.id}`}
          onClose={() => setParams({})}
          actions={
            <>
              <Button onClick={() => setCorrection({ id: patient.id, patientId: patient.id })}>
                Request correction
              </Button>
              <Button
                variant="contained"
                onClick={() => navigate(`/receptionist/appointments?patient=${patient.id}`)}
              >
                Book appointment
              </Button>
            </>
          }
        >
          <div className="rx-patient-demographics">
            <dl>
              {[
                ['Gender', patient.gender],
                ['DOB / age', patient.dob || `${patient.age} estimated years`],
                ['Primary mobile', patient.mobile],
                ['Alternate mobile', patient.alternateMobile || '—'],
                ['Blood group', patient.bloodGroup || 'Unknown'],
                ['Email', patient.email || '—'],
                ['Address', patient.address || '—'],
                ['Aadhaar', patient.aadhaar || 'Not provided'],
                [
                  'Emergency contact',
                  `${patient.emergencyName || 'Not provided'} ${patient.emergencyMobile || ''}`,
                ],
                ['Relationship', patient.relationship || '—'],
              ].map(([label, value]) => (
                <div key={label}>
                  <dt>{label}</dt>
                  <dd>{value}</dd>
                </div>
              ))}
            </dl>
          </div>
          <h3>OPD & appointment history</h3>
          {appointments.length ? (
            appointments.map((a) => (
              <div className="rx-history-row" key={a.id}>
                <span>
                  {a.date} • {a.time} • {doctorName(s, a.doctorId)}
                  <small className="rx-subline">
                    {a.id} • {a.type}
                  </small>
                </span>
                <Status value={a.status} />
              </div>
            ))
          ) : (
            <Alert severity="info">No OPD visits yet.</Alert>
          )}
          <h3>IPD history</h3>
          {ipds.length ? (
            ipds.map((i) => (
              <div className="rx-history-row" key={i.id}>
                {i.id} • {i.bedId}
                <Status value={i.status} />
              </div>
            ))
          ) : (
            <Alert severity="info">No IPD admissions.</Alert>
          )}
          <h3>Follow-up history</h3>
          {followups.length ? (
            followups.map((f) => (
              <div className="rx-history-row" key={f.id}>
                {f.due} • {f.advice} • {f.eligibility}
                <Status value={f.status} />
              </div>
            ))
          ) : (
            <Alert severity="info">No advised follow-ups.</Alert>
          )}
          <h3>Document records</h3>
          {patient.documents.length ? (
            patient.documents.map((d, i) => (
              <div className="rx-history-row" key={i}>
                {d.name} • {Math.ceil(d.size / 1024)} KB
                {d.url && (
                  <Button component="a" href={d.url} download={d.name}>
                    Download
                  </Button>
                )}
              </div>
            ))
          ) : (
            <p>No documents uploaded.</p>
          )}
          <h3>Date-wise visit timeline</h3>
          <TextField
            type="date"
            label="Filter date"
            value={historyDate}
            onChange={(e) => setHistoryDate(e.target.value)}
            slotProps={{ inputLabel: { shrink: true } }}
            size="small"
            sx={{ mb: 3 }}
          />
          <Timeline rows={visits} />
        </DetailDialog>
      )}
      {correction && <CorrectionDialog record={correction} onClose={() => setCorrection(null)} />}
    </Page>
  );
}
