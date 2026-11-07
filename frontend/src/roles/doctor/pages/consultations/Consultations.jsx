import './Consultations.css';

import { useMemo, useState } from 'react';
import {
  X,
  Save,
  Edit3,
  Search,
  Trash2,
  History,
  ChevronLeft,
  ShieldCheck,
  Stethoscope,
  ChevronRight,
  AlertTriangle,
} from 'lucide-react';

import DigitalA4Viewer from '../../components/DigitalA4Viewer';
import { useDoctorPortal } from '../../context/DoctorPortalContext';
import { Panel, PageFrame } from '../../components/DoctorPortalPrimitives';

const medicineCatalog = [
  ['MED-PARA-500', 'Paracetamol 500 mg Tablet'],
  ['MED-PARA-650', 'Paracetamol 650 mg Tablet'],
  ['MED-PANTO-40', 'Pantoprazole 40 mg Tablet'],
  ['MED-CET-10', 'Cetirizine 10 mg Tablet'],
  ['MED-CAL-D3', 'Calcium + Vitamin D3 Tablet'],
  ['MED-B-COMPLEX', 'Vitamin B Complex Tablet'],
  ['MED-AMOX-500', 'Amoxicillin 500 mg Capsule'],
];
const investigationCatalog = [
  ['LAB-CBC', 'Complete Blood Count (CBC)', 'Laboratory'],
  ['LAB-CRP', 'C-Reactive Protein (CRP)', 'Laboratory'],
  ['LAB-URINE', 'Urine Routine Examination', 'Laboratory'],
  ['RAD-KNEE', 'X-Ray Knee AP & Lateral', 'Radiology'],
  ['RAD-CHEST', 'Chest X-Ray PA View', 'Radiology'],
  ['RAD-MRI', 'MRI Knee Joint', 'Radiology'],
];
const templates = [
  {
    id: 'TPL-KNEE',
    name: 'Knee Pain Consultation',
    category: 'Orthopedics',
    assessment: 'Mechanical knee pain; assess range of motion and swelling.',
    medicines: [
      {
        id: 'MED-CAL-D3',
        name: 'Calcium + Vitamin D3 Tablet',
        dose: '1 tablet',
        frequency: '1-0-0',
        duration: 30,
        unit: 'Days',
        food: 'After Food',
      },
      {
        id: 'MED-B-COMPLEX',
        name: 'Vitamin B Complex Tablet',
        dose: '1 tablet',
        frequency: '1-0-0',
        duration: 15,
        unit: 'Days',
        food: 'After Food',
      },
    ],
    investigations: [['RAD-KNEE', 'X-Ray Knee AP & Lateral', 'Radiology']],
    advice: 'Rest, ice application and review after imaging.',
  },
  {
    id: 'TPL-FEVER',
    name: 'General Fever Assessment',
    category: 'General Medicine',
    assessment: 'Likely viral febrile illness without red flags.',
    medicines: [
      {
        id: 'MED-PARA-500',
        name: 'Paracetamol 500 mg Tablet',
        dose: '1 tablet',
        frequency: '1-1-1',
        duration: 5,
        unit: 'Days',
        food: 'After Food',
      },
    ],
    investigations: [['LAB-CBC', 'Complete Blood Count (CBC)', 'Laboratory']],
    advice: 'Hydration and return if fever persists beyond 3 days.',
  },
  {
    id: 'TPL-DIABETES',
    name: 'Diabetes Follow-up',
    category: 'Chronic Care',
    assessment: 'Diabetes follow-up; review home glucose log.',
    medicines: [
      {
        id: 'MED-PANTO-40',
        name: 'Pantoprazole 40 mg Tablet',
        dose: '1 tablet',
        frequency: '1-0-0',
        duration: 30,
        unit: 'Days',
        food: 'Before Food',
      },
    ],
    investigations: [['LAB-CBC', 'Complete Blood Count (CBC)', 'Laboratory']],
    advice: 'Continue glucose monitoring and diet plan.',
  },
  {
    id: 'TPL-BACK',
    name: 'Back Pain Assessment',
    category: 'Orthopedics',
    assessment: 'Mechanical low back pain; no neurological red flags.',
    medicines: [
      {
        id: 'MED-PARA-650',
        name: 'Paracetamol 650 mg Tablet',
        dose: '1 tablet',
        frequency: '1-0-1',
        duration: 5,
        unit: 'Days',
        food: 'After Food',
      },
    ],
    investigations: [['RAD-KNEE', 'X-Ray Knee AP & Lateral', 'Radiology']],
    advice: 'Posture advice, gentle exercises and review in one week.',
  },
  {
    id: 'TPL-HTN',
    name: 'Hypertension Follow-up',
    category: 'Cardiology',
    assessment: 'Blood pressure requires continued home monitoring.',
    medicines: [
      {
        id: 'MED-B-COMPLEX',
        name: 'Vitamin B Complex Tablet',
        dose: '1 tablet',
        frequency: '1-0-0',
        duration: 30,
        unit: 'Days',
        food: 'With Food',
      },
    ],
    investigations: [['LAB-CRP', 'C-Reactive Protein (CRP)', 'Laboratory']],
    advice: 'Low-salt diet and bring BP log to next review.',
  },
  {
    id: 'TPL-JOINT',
    name: 'Joint Pain Review',
    category: 'Orthopedics',
    assessment: 'Ongoing joint pain; review response to conservative care.',
    medicines: [
      {
        id: 'MED-CAL-D3',
        name: 'Calcium + Vitamin D3 Tablet',
        dose: '1 tablet',
        frequency: '1-0-0',
        duration: 30,
        unit: 'Days',
        food: 'After Food',
      },
    ],
    investigations: [],
    advice: 'Continue physiotherapy and avoid high-impact activity.',
  },
];
const patient = {
  name: 'Rajesh Kumar',
  id: 'P000123',
  age: 46,
  gender: 'Male',
  department: 'Orthopedics',
  allergy: 'Unverified',
  vitals: { BP: '128/82', Pulse: '78 bpm', 'SpOâ‚‚': '98%', Temperature: '36.8Â°C' },
  history: ['Hypertension â€” Active', 'Knee Pain â€” Ongoing'],
  visits: [
    ['15 Oct 2026', 'Knee Pain Follow-up'],
    ['12 Sep 2026', 'Fever'],
    ['20 Aug 2026', 'Routine Check-up'],
  ],
};
const stepNames = [
  'Assessment',
  'Medicines',
  'Investigations',
  'Advice & Follow-up',
  'Final Review',
];
const initial = {
  complaint: 'Bilateral knee pain for 3 weeks, worse on stairs.',
  examination: 'Tenderness around medial joint line. Range of motion mildly restricted.',
  diagnosis: 'Likely mechanical knee pain; evaluate for osteoarthritis.',
  notes: '',
  medicines: [],
  investigations: [],
  advice: 'Rest, ice application and avoid prolonged squatting.',
  followUp: true,
  followUpDate: '2026-11-08',
};

function Field({ label, required, value, onChange, error, multiline }) {
  return (
    <label className={`consult-field ${error ? 'has-error' : ''}`}>
      <span>
        {label}
        {required && <em> *</em>}
      </span>
      {multiline ? (
        <textarea value={value} onChange={(event) => onChange(event.target.value)} />
      ) : (
        <input value={value} onChange={(event) => onChange(event.target.value)} />
      )}
      {error && <small>{error}</small>}
    </label>
  );
}
function Review({ title, text, edit }) {
  return (
    <div className="review-section">
      <div>
        <b>{title}</b>
        <span>{text}</span>
      </div>
      <button onClick={edit}>
        <Edit3 size={13} /> Edit
      </button>
    </div>
  );
}

function MedicineForm({ editing, onSave, onCancel }) {
  const [query, setQuery] = useState(editing?.name || '');
  const [active, setActive] = useState(0);
  const [form, setForm] = useState(
    editing || {
      id: '',
      name: '',
      dose: '1 tablet',
      frequency: '1-0-0',
      duration: 3,
      unit: 'Days',
      food: 'After Food',
    }
  );
  const matches = useMemo(
    () =>
      medicineCatalog
        .filter((item) => item[1].toLowerCase().includes(query.toLowerCase()))
        .slice(0, 4),
    [query]
  );
  const select = (item) => {
    setForm({ ...form, id: item[0], name: item[1] });
    setQuery(item[1]);
    setActive(0);
  };
  const keyDown = (event) => {
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      setActive((value) => Math.min(value + 1, Math.max(matches.length - 1, 0)));
    }
    if (event.key === 'ArrowUp') {
      event.preventDefault();
      setActive((value) => Math.max(value - 1, 0));
    }
    if (event.key === 'Enter' && matches[active]) {
      event.preventDefault();
      select(matches[active]);
    }
    if (event.key === 'Escape') setQuery(form.name);
  };
  return (
    <div className="medicine-entry-form">
      <div className="medicine-search-wrap">
        <Field
          label="Medicine Search"
          value={query}
          onChange={(value) => {
            setQuery(value);
            setForm({ ...form, id: '', name: value });
          }}
        />
        <input
          className="medicine-keyboard-input"
          value={query}
          onChange={(event) => {
            setQuery(event.target.value);
            setForm({ ...form, id: '', name: event.target.value });
          }}
          onKeyDown={keyDown}
          placeholder="Type medicine name"
        />
        {query && !form.id && (
          <div className="inline-suggestions">
            {matches.map((item, index) => (
              <button
                className={index === active ? 'highlighted' : ''}
                key={item[0]}
                onMouseDown={(event) => event.preventDefault()}
                onClick={() => select(item)}
              >
                {item[1]}
              </button>
            ))}
          </div>
        )}
      </div>
      <div className="medicine-form-grid">
        <Field
          label="Dose"
          value={form.dose}
          onChange={(value) => setForm({ ...form, dose: value })}
        />
        <Field
          label="Frequency"
          value={form.frequency}
          onChange={(value) => setForm({ ...form, frequency: value })}
        />
        <div className="shortcut-line">
          {['Â½ tablet', '1 tablet', '2 tablets'].map((item) => (
            <button key={item} onClick={() => setForm({ ...form, dose: item })}>
              {item}
            </button>
          ))}
        </div>
        <div className="shortcut-line">
          {['1-0-0', '0-1-0', '0-0-1', '1-0-1', '1-1-0', '0-1-1', '1-1-1'].map((item) => (
            <button key={item} onClick={() => setForm({ ...form, frequency: item })}>
              {item}
            </button>
          ))}
        </div>
        <label className="consult-field">
          <span>Duration</span>
          <div className="duration-controls">
            <input
              className="duration-number-input"
              type="number"
              min="1"
              value={form.duration}
              onChange={(event) => setForm({ ...form, duration: event.target.value })}
            />
            <select
              value={form.unit}
              onChange={(event) => setForm({ ...form, unit: event.target.value })}
            >
              <option>Days</option>
              <option>Weeks</option>
              <option>Months</option>
            </select>
          </div>
        </label>
        <div className="shortcut-line">
          {['3D', '5D', '7D', '15D', '1M', '3M', '6M'].map((item) => (
            <button
              key={item}
              onClick={() =>
                setForm({
                  ...form,
                  duration: item.endsWith('M')
                    ? Number(item.slice(0, -1))
                    : Number(item.slice(0, -1)),
                  unit: item.endsWith('M') ? 'Months' : 'Days',
                })
              }
            >
              {item}
            </button>
          ))}
        </div>
        <Field
          label="Food Timing"
          value={form.food}
          onChange={(value) => setForm({ ...form, food: value })}
        />
      </div>
      <div className="medicine-form-actions">
        {editing && <button onClick={onCancel}>Cancel</button>}
        <button
          className="consult-primary"
          onClick={() =>
            onSave({
              ...form,
              id: form.id || `CUSTOM-${Date.now()}`,
              entryId: editing?.entryId || `${form.id || 'custom'}-${Date.now()}`,
            })
          }
        >
          {editing ? 'Update medicine' : 'Add medicine'}
        </button>
      </div>
    </div>
  );
}
function MedicineRows({ items, edit, remove }) {
  return (
    <div className="medicine-rows">
      {items.map((item, index) => (
        <div className="medicine-row" key={item.entryId}>
          <b>{index + 1}</b>
          <span>
            <strong>{item.name}</strong>
            <small>
              {item.dose} Â· {item.frequency} Â· {item.duration} {item.unit} Â· {item.food}
            </small>
          </span>
          <button onClick={() => edit(item)}>
            <Edit3 size={13} />
          </button>
          <button onClick={() => remove(item.entryId)}>
            <Trash2 size={13} />
          </button>
        </div>
      ))}
    </div>
  );
}
function InvestigationStep({ draft, setDraft }) {
  const [query, setQuery] = useState('');
  const found = investigationCatalog.filter((item) =>
    item[1].toLowerCase().includes(query.toLowerCase())
  );
  return (
    <div className="step-content">
      <div className="investigation-search">
        <Search size={14} />
        <input
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder="Search lab or radiology investigation"
        />
        {query && (
          <div className="inline-suggestions">
            {found.slice(0, 5).map((item) => (
              <button
                key={item[0]}
                onClick={() => {
                  if (!draft.investigations.some((row) => row[0] === item[0]))
                    setDraft({ ...draft, investigations: [...draft.investigations, item] });
                  setQuery('');
                }}
              >
                {item[1]}
                <small>{item[2]}</small>
              </button>
            ))}
          </div>
        )}
      </div>
      {draft.investigations.map((item) => (
        <div className="selected-investigation" key={item[0]}>
          <span>
            <strong>{item[1]}</strong>
            <small>{item[2]}</small>
          </span>
          <button
            onClick={() =>
              setDraft({
                ...draft,
                investigations: draft.investigations.filter((row) => row[0] !== item[0]),
              })
            }
          >
            <X size={13} />
          </button>
        </div>
      ))}
      {!draft.investigations.length && <p className="muted-copy">No investigations selected.</p>}
    </div>
  );
}
function TemplateDrawer({ item, draft, setDraft, close }) {
  const [meds, setMeds] = useState(item.medicines.map((row) => row.id));
  const [tests, setTests] = useState(item.investigations.map((row) => row[0]));
  const apply = () => {
    const additions = item.medicines
      .filter((row) => meds.includes(row.id))
      .map((row) => ({ ...row, entryId: `${row.id}-${Date.now()}-${Math.random()}` }));
    const uniqueMeds = [...draft.medicines, ...additions].filter(
      (row, index, list) => list.findIndex((candidate) => candidate.id === row.id) === index
    );
    const uniqueTests = [
      ...draft.investigations,
      ...item.investigations.filter((row) => tests.includes(row[0])),
    ].filter(
      (row, index, list) => list.findIndex((candidate) => candidate[0] === row[0]) === index
    );
    setDraft({
      ...draft,
      diagnosis: draft.diagnosis || item.assessment,
      medicines: uniqueMeds,
      investigations: uniqueTests,
      advice: draft.advice || item.advice,
    });
    close();
  };
  return (
    <div className="template-drawer-overlay">
      <aside className="template-drawer">
        <div className="drawer-heading">
          <div>
            <p className="doctor-kicker">Template preview</p>
            <h2>{item.name}</h2>
            <span>{item.category}</span>
          </div>
          <button onClick={close}>
            <X size={16} />
          </button>
        </div>
        <div className="template-drawer-section">
          <h3>Assessment preview</h3>
          <p>{item.assessment}</p>
          <button onClick={() => setDraft({ ...draft, diagnosis: item.assessment })}>
            Apply assessment
          </button>
        </div>
        <div className="template-drawer-section">
          <div className="section-title-row">
            <h3>Medicines</h3>
            <div>
              <button onClick={() => setMeds(item.medicines.map((row) => row.id))}>
                Select all
              </button>
              <button onClick={() => setMeds([])}>Clear all</button>
            </div>
          </div>
          {item.medicines.map((row) => (
            <label className="template-check-row" key={row.id}>
              <input
                type="checkbox"
                checked={meds.includes(row.id)}
                onChange={() =>
                  setMeds((values) =>
                    values.includes(row.id)
                      ? values.filter((id) => id !== row.id)
                      : [...values, row.id]
                  )
                }
              />
              <span>
                <strong>{row.name}</strong>
                <small>
                  {row.dose} Â· {row.frequency} Â· {row.duration} {row.unit}
                </small>
              </span>
            </label>
          ))}
        </div>
        <div className="template-drawer-section">
          <h3>Investigations</h3>
          {item.investigations.map((row) => (
            <label className="template-check-row" key={row[0]}>
              <input
                type="checkbox"
                checked={tests.includes(row[0])}
                onChange={() =>
                  setTests((values) =>
                    values.includes(row[0])
                      ? values.filter((id) => id !== row[0])
                      : [...values, row[0]]
                  )
                }
              />
              <span>
                <strong>{row[1]}</strong>
                <small>{row[2]}</small>
              </span>
            </label>
          ))}
        </div>
        <div className="template-drawer-section">
          <h3>Advice preview</h3>
          <p>{item.advice}</p>
          <button onClick={() => setDraft({ ...draft, advice: item.advice })}>Apply advice</button>
        </div>
        <div className="conflict-warning">
          <AlertTriangle size={15} />
          <span>
            Existing assessment and advice are preserved. Apply selected sections explicitly.
          </span>
        </div>
        <button className="consult-primary drawer-apply" onClick={apply}>
          Apply selected items
        </button>
      </aside>
    </div>
  );
}
function VisitDrawer({ close }) {
  return (
    <div className="template-drawer-overlay">
      <aside className="template-drawer">
        <div className="drawer-heading">
          <div>
            <p className="doctor-kicker">Medical history</p>
            <h2>Previous visits</h2>
          </div>
          <button onClick={close}>
            <X size={16} />
          </button>
        </div>
        {patient.visits.map(([date, title]) => (
          <div className="visit-record" key={date}>
            <span>
              <strong>{date}</strong>
              {title}
            </span>
            <button>View records</button>
          </div>
        ))}
      </aside>
    </div>
  );
}
function CasePaperPage({ snapshot }) {
  return (
    <article className="case-paper-sheet">
      <header>
        <div>
          <h1>City Care Hospital</h1>
          <p>44 MG Road, Main Branch, New Delhi · +91 11 4567 8900</p>
        </div>
        <div>
          <strong>OPD CASE PAPER</strong>
          <span>{snapshot.id}</span>
          <span>{snapshot.date}</span>
        </div>
      </header>
      <div className="paper-meta">
        {[
          ['Patient', snapshot.patient.name],
          ['Patient ID', snapshot.patient.id],
          ['Age / Gender', `${snapshot.patient.age} / ${snapshot.patient.gender}`],
          ['Doctor', snapshot.doctor.name],
          ['Department', snapshot.doctor.department],
        ].map(([label, value]) => (
          <div key={label}>
            <small>{label}</small>
            <b>{value}</b>
          </div>
        ))}
      </div>
      <section>
        <h2>Vitals</h2>
        <div className="paper-vitals">
          {Object.entries(snapshot.patient.vitals).map(([label, value]) => (
            <span key={label}>
              {label}
              <b>{value}</b>
            </span>
          ))}
        </div>
      </section>
      {[
        ['Chief Complaint', snapshot.draft.complaint],
        ['Clinical Examination', snapshot.draft.examination],
        ['Diagnosis / Clinical Impression', snapshot.draft.diagnosis],
      ].map(([label, value]) => (
        <section key={label}>
          <h2>{label}</h2>
          <p>{value}</p>
        </section>
      ))}
      <section>
        <h2>Rx Medicines</h2>
        {snapshot.draft.medicines.length ? (
          <ol>
            {snapshot.draft.medicines.map((row) => (
              <li key={row.entryId}>
                <b>{row.name}</b>
                <span>
                  {row.dose} · {row.frequency} · {row.duration} {row.unit} · {row.food}
                </span>
              </li>
            ))}
          </ol>
        ) : (
          <p>None prescribed.</p>
        )}
      </section>
      <section>
        <h2>Investigations</h2>
        <p>{snapshot.draft.investigations.map((row) => row[1]).join(' · ') || 'None ordered.'}</p>
      </section>
      <section>
        <h2>Advice & Follow-up</h2>
        <p>{snapshot.draft.advice}</p>
        {snapshot.draft.followUp && <p>Follow-up date: {snapshot.draft.followUpDate}</p>}
      </section>
      <footer>
        <b>{snapshot.doctor.name}</b>
        <span>Signature placeholder · Document ID: {snapshot.id}-LOCAL</span>
      </footer>
    </article>
  );
}
export default function Consultations() {
  const { saveConsultation } = useDoctorPortal();
  const [step, setStep] = useState(0);
  const [draft, setDraft] = useState(initial);
  const [editing, setEditing] = useState(null);
  const [errors, setErrors] = useState({});
  const [snapshot, setSnapshot] = useState(null);
  const [historyOpen, setHistoryOpen] = useState(false);
  const [template, setTemplate] = useState(null);
  const [showHistory, setShowHistory] = useState(true);
  const [showTemplates, setShowTemplates] = useState(true);
  const [query, setQuery] = useState('');
  const [category, setCategory] = useState('All');
  const visibleTemplates = templates.filter(
    (item) =>
      (category === 'All' || item.category === category) &&
      item.name.toLowerCase().includes(query.toLowerCase())
  );
  const update = (key, value) => setDraft((current) => ({ ...current, [key]: value }));
  const saveMedicine = (item) => {
    if (draft.medicines.some((row) => row.id === item.id && row.entryId !== editing?.entryId)) {
      setErrors({ ...errors, medicines: 'Duplicate medicine detected.' });
      return;
    }
    update(
      'medicines',
      editing
        ? draft.medicines.map((row) => (row.entryId === editing.entryId ? item : row))
        : [...draft.medicines, item]
    );
    setEditing(null);
    setErrors({ ...errors, medicines: '' });
  };
  const validate = () => {
    const next = {};
    if (!draft.complaint.trim()) next.complaint = 'Chief Complaint is required.';
    if (!draft.diagnosis.trim()) next.diagnosis = 'Diagnosis / Clinical Impression is required.';
    if (
      draft.medicines.some(
        (row) =>
          !row.name ||
          !row.dose ||
          !row.frequency ||
          !row.unit ||
          Number(row.duration) <= 0 ||
          !row.food
      )
    )
      next.medicines = 'Complete all medicine fields.';
    if (
      draft.medicines.some(
        (row, index, list) => list.findIndex((item) => item.id === row.id) !== index
      )
    )
      next.medicines = 'Duplicate medicines detected.';
    if (
      draft.investigations.some(
        (row, index, list) => list.findIndex((item) => item[0] === row[0]) !== index
      )
    )
      next.investigations = 'Duplicate investigations detected.';
    if (draft.followUp && !draft.followUpDate) next.followUpDate = 'Follow-up date is required.';
    if (patient.allergy === 'Unverified' && !draft.allergyHandled)
      next.allergy = 'Allergy status is unverified; authorized clinical review is required.';
    setErrors(next);
    return !Object.keys(next).length;
  };
  const finalize = async () => {
    if (!validate()) {
      setStep(4);
      return;
    }
    const next = {
      id: `CONS-DEMO-${Date.now()}`,
      date: new Date().toLocaleDateString('en-IN'),
      patient,
      doctor: { name: 'Dr. Meera Kapoor', department: 'Orthopedics' },
      draft: JSON.parse(JSON.stringify(draft)),
    };
    await saveConsultation(next);
    setSnapshot(next);
  };
  const saveDraft = async () =>
    await saveConsultation({
      patientId: patient.id,
      draft: JSON.parse(JSON.stringify(draft)),
      status: 'Draft · Local Only',
    });
  const stepBody =
    step === 0 ? (
      <div className="step-content">
        <Field
          label="Chief Complaint"
          required
          value={draft.complaint}
          onChange={(value) => update('complaint', value)}
          error={errors.complaint}
        />
        <Field
          label="Clinical Examination"
          value={draft.examination}
          onChange={(value) => update('examination', value)}
          multiline
        />
        <Field
          label="Diagnosis / Clinical Impression"
          required
          value={draft.diagnosis}
          onChange={(value) => update('diagnosis', value)}
          error={errors.diagnosis}
        />
        <details className="additional-notes">
          <summary>Additional Clinical Notes</summary>
          <Field
            label="Notes"
            value={draft.notes}
            onChange={(value) => update('notes', value)}
            multiline
          />
        </details>
      </div>
    ) : step === 1 ? (
      <div className="step-content">
        <MedicineForm editing={editing} onSave={saveMedicine} onCancel={() => setEditing(null)} />
        {errors.medicines && (
          <p className="inline-error">
            <AlertTriangle size={14} />
            {errors.medicines}
          </p>
        )}
        <MedicineRows
          items={draft.medicines}
          edit={setEditing}
          remove={(id) =>
            update(
              'medicines',
              draft.medicines.filter((row) => row.entryId !== id)
            )
          }
        />
      </div>
    ) : step === 2 ? (
      <div className="step-content">
        <InvestigationStep draft={draft} setDraft={setDraft} />
        {errors.investigations && <p className="inline-error">{errors.investigations}</p>}
      </div>
    ) : step === 3 ? (
      <div className="step-content">
        <Field
          label="Advice"
          value={draft.advice}
          onChange={(value) => update('advice', value)}
          multiline
        />
        <label className="follow-up-toggle">
          <input
            type="checkbox"
            checked={draft.followUp}
            onChange={(event) => update('followUp', event.target.checked)}
          />{' '}
          Follow-up required
        </label>
        {draft.followUp && (
          <Field
            label="Follow-up date"
            required
            value={draft.followUpDate}
            onChange={(value) => update('followUpDate', value)}
            error={errors.followUpDate}
          />
        )}
      </div>
    ) : (
      <div className="final-review">
        <Review
          title="Assessment"
          text={`${draft.complaint} Â· ${draft.diagnosis}`}
          edit={() => setStep(0)}
        />
        <Review
          title="Medicines"
          text={draft.medicines.map((row) => row.name).join(', ') || 'None'}
          edit={() => setStep(1)}
        />
        <Review
          title="Investigations"
          text={draft.investigations.map((row) => row[1]).join(', ') || 'None'}
          edit={() => setStep(2)}
        />
        <Review
          title="Advice & Follow-up"
          text={`${draft.advice}${draft.followUp ? ` Â· ${draft.followUpDate || 'date missing'}` : ''}`}
          edit={() => setStep(3)}
        />
        <div className="safety-review">
          <ShieldCheck size={16} />
          <span>
            <b>Clinical safety review</b>Frontend validates completeness and duplicates only.
            Allergy and drug-interaction checks require authorized clinical workflow.
            {errors.allergy && <small>{errors.allergy}</small>}
            <label className="allergy-review-check">
              <input
                type="checkbox"
                checked={Boolean(draft.allergyHandled)}
                onChange={(event) => update('allergyHandled', event.target.checked)}
              />
              Demo authorized workflow: allergy status reviewed
            </label>
          </span>
        </div>
        <div className="review-actions">
          <button onClick={saveDraft}>
            <Save size={14} /> Save Draft
          </button>
          <button className="consult-primary" onClick={finalize}>
            Final Submit
          </button>
        </div>
      </div>
    );
  return (
    <PageFrame
      icon={Stethoscope}
      title="Clinical Consultation Workspace"
      subtitle={`${patient.name} Â· ${patient.id} Â· ${patient.department} Â· Demo mode`}
      action={
        <div className="workspace-view-actions">
          <button onClick={() => setShowHistory(!showHistory)}>
            {showHistory ? 'Hide history' : 'Show history'}
          </button>
          <button onClick={() => setShowTemplates(!showTemplates)}>
            {showTemplates ? 'Hide templates' : 'Show templates'}
          </button>
        </div>
      }
    >
      <div
        className={`consultation-grid ${!showHistory ? 'history-hidden' : ''} ${!showTemplates ? 'templates-hidden' : ''}`}
      >
        <div className="consultation-column">
          {showHistory && (
            <Panel kicker="Patient history" title={patient.name}>
              <div className="patient-history-card">
                <div className="patient-history-head">
                  <div className="doctor-avatar-large">RK</div>
                  <div>
                    <strong>{patient.name}</strong>
                    <span>
                      {patient.id} Â· {patient.age} years Â· {patient.gender}
                    </span>
                    <span>{patient.department}</span>
                  </div>
                </div>
                <div className="vitals-compact">
                  {Object.entries(patient.vitals).map(([label, value]) => (
                    <span key={label}>
                      <small>{label}</small>
                      <strong>{value}</strong>
                    </span>
                  ))}
                </div>
                <div className="allergy-flag">
                  <AlertTriangle size={14} /> Allergy status: <strong>{patient.allergy}</strong>
                </div>
                <div className="medical-history-list">
                  {patient.history.map((item) => (
                    <p key={item}>
                      <History size={13} />
                      {item}
                    </p>
                  ))}
                </div>
                <button className="wide-secondary" onClick={() => setHistoryOpen(true)}>
                  View All Medical History
                </button>
                {patient.visits.map(([date, title]) => (
                  <div className="visit-record" key={date}>
                    <span>
                      <strong>{date}</strong>
                      {title}
                    </span>
                    <button onClick={() => setHistoryOpen(true)}>View records</button>
                  </div>
                ))}
              </div>
            </Panel>
          )}
        </div>
        <div className="consultation-column">
          <Panel kicker={`Step ${step + 1} of 5`} title={stepNames[step]}>
            <div className="step-progress">
              {stepNames.map((name, index) => (
                <button
                  className={index === step ? 'active' : index < step ? 'complete' : ''}
                  key={name}
                  onClick={() => setStep(index)}
                >
                  <span>{index + 1}</span>
                  {name}
                </button>
              ))}
            </div>
            {stepBody}
            <div className="step-navigation">
              <button disabled={!step} onClick={() => setStep((value) => value - 1)}>
                <ChevronLeft size={14} /> Previous
              </button>
              {step < 4 ? (
                <button className="consult-primary" onClick={() => setStep((value) => value + 1)}>
                  Next <ChevronRight size={14} />
                </button>
              ) : (
                <span className="demo-status">Demo local workflow</span>
              )}
            </div>
          </Panel>
        </div>
        <div className="consultation-column">
          {showTemplates && (
            <Panel kicker="Smart templates" title="Doctor favorites">
              <div className="template-controls">
                <div className="inline-search">
                  <Search size={14} />
                  <input
                    value={query}
                    onChange={(event) => setQuery(event.target.value)}
                    placeholder="Search templates"
                  />
                </div>
                <select value={category} onChange={(event) => setCategory(event.target.value)}>
                  <option>All</option>
                  <option>Orthopedics</option>
                  <option>General Medicine</option>
                  <option>Chronic Care</option>
                  <option>Cardiology</option>
                </select>
              </div>
              {visibleTemplates.map((item) => (
                <article className="template-list-row" key={item.id}>
                  <div>
                    <strong>{item.name}</strong>
                    <span>
                      {item.category} Â· {item.medicines.length} medicine(s)
                    </span>
                  </div>
                  <button onClick={() => setTemplate(item)}>Preview & Select</button>
                </article>
              ))}
            </Panel>
          )}
        </div>
      </div>
      {historyOpen && <VisitDrawer close={() => setHistoryOpen(false)} />}
      {template && (
        <TemplateDrawer
          item={template}
          draft={draft}
          setDraft={setDraft}
          close={() => setTemplate(null)}
        />
      )}
      {snapshot && (
        <DigitalA4Viewer
          open={Boolean(snapshot)}
          onClose={() => setSnapshot(null)}
          document={{ title: 'OPD Case Paper', id: snapshot.id }}
          pages={[
            {
              id: snapshot.id,
              label: 'Case Paper',
              content: <CasePaperPage snapshot={snapshot} />,
            },
          ]}
          allowCompare={false}
        />
      )}
    </PageFrame>
  );
}
