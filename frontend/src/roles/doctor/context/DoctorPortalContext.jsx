import { useMemo, useState, useEffect, useContext, createContext, useSyncExternalStore } from 'react';
/* eslint-disable perfectionist/sort-imports */
import { createClinicalProviderBridge } from '../../../services/clinicalDemoIntegration.js';
/* eslint-enable perfectionist/sort-imports */

const seedPatients = [
  { id: 'UID-2025-0012', name: 'Priya Sharma', age: 28, gender: 'Female', phone: '+91 98765 43210', department: 'General Medicine', lastVisit: '26 Apr 2025', status: 'Active', allergy: 'No known drug allergies', vitals: '120/80 · 78 bpm · 98.4°F' },
  { id: 'UID-2025-0013', name: 'Rohit Verma', age: 42, gender: 'Male', phone: '+91 87654 32109', department: 'Cardiology', lastVisit: '25 Apr 2025', status: 'Active', allergy: 'Penicillin', vitals: '128/82 · 80 bpm · 98.1°F' },
  { id: 'UID-2025-0014', name: 'Anjali Sharma', age: 34, gender: 'Female', phone: '+91 98765 43210', department: 'General Medicine', lastVisit: '24 Apr 2025', status: 'Follow-up', allergy: 'None recorded', vitals: '118/76 · 76 bpm · 98.2°F' },
  { id: 'UID-2025-0015', name: 'Suresh Yadav', age: 56, gender: 'Male', phone: '+91 91234 56789', department: 'General Medicine', lastVisit: '22 Apr 2025', status: 'Review due', allergy: 'Sulfa drugs', vitals: '136/88 · 84 bpm · 98.6°F' },
  { id: 'UID-2025-0016', name: 'Neha Patel', age: 31, gender: 'Female', phone: '+91 98765 54321', department: 'Gynecology', lastVisit: '21 Apr 2025', status: 'Active', allergy: 'None recorded', vitals: '114/72 · 74 bpm · 98.0°F' },
  { id: 'UID-2025-0017', name: 'Amit Kumar', age: 45, gender: 'Male', phone: '+91 88765 43218', department: 'Diabetology', lastVisit: '20 Apr 2025', status: 'Under review', allergy: 'None recorded', vitals: '130/84 · 82 bpm · 98.3°F' },
  { id: 'UID-2025-0018', name: 'Pooja Singh', age: 29, gender: 'Female', phone: '+91 90011 22334', department: 'Orthopedics', lastVisit: '19 Apr 2025', status: 'Active', allergy: 'Ibuprofen', vitals: '116/75 · 72 bpm · 98.2°F' },
  { id: 'UID-2025-0019', name: 'Vikram Mehta', age: 40, gender: 'Male', phone: '+91 93456 77890', department: 'General Medicine', lastVisit: '18 Apr 2025', status: 'Active', allergy: 'None recorded', vitals: '122/80 · 77 bpm · 98.4°F' },
];

const seedAppointments = [
  { id: 'APT-1001', time: '09:00 AM', patientId: 'UID-2025-0012', type: 'Follow-up', reason: 'Fever & cold', room: 'Room 3', status: 'Completed' },
  { id: 'APT-1002', time: '09:30 AM', patientId: 'UID-2025-0013', type: 'New consultation', reason: 'General check-up', room: 'Room 2', status: 'In Consultation' },
  { id: 'APT-1003', time: '10:00 AM', patientId: 'UID-2025-0014', type: 'Consultation', reason: 'Diabetes follow-up', room: 'Room 1', status: 'Waiting' },
  { id: 'APT-1004', time: '10:45 AM', patientId: 'UID-2025-0015', type: 'Consultation', reason: 'Skin allergy', room: 'Room 4', status: 'Upcoming' },
  { id: 'APT-1005', time: '01:00 PM', patientId: 'UID-2025-0016', type: 'Follow-up', reason: 'Routine review', room: 'Room 2', status: 'Upcoming' },
  { id: 'APT-1006', time: '01:30 PM', patientId: 'UID-2025-0017', type: 'Consultation', reason: 'Hypertension', room: 'Room 3', status: 'Cancelled' },
];

const seedLabs = [
  { date: '26 Apr 2025', name: 'Complete Blood Count (CBC)', department: 'Pathology', result: 'WBC 7,800 /µL', status: 'Completed' },
  { date: '22 Apr 2025', name: 'Chest X-Ray', department: 'Radiology', result: 'No acute findings', status: 'Completed' },
  { date: '18 Apr 2025', name: 'Lipid Profile', department: 'Pathology', result: 'Cholesterol 168 mg/dL', status: 'Completed' },
  { date: '12 Apr 2025', name: 'Thyroid Profile', department: 'Pathology', result: 'Awaiting validation', status: 'Pending' },
  { date: '08 Apr 2025', name: 'MRI Brain', department: 'Radiology', result: 'Normal', status: 'Completed' },
];

const seedTemplates = [
  { id: 'TPL-01', name: 'Fever & URI', category: 'General Medicine', description: 'Supportive care, hydration and review in 3 days.', favorite: true, version: 'v1.2' },
  { id: 'TPL-02', name: 'Diabetes follow-up', category: 'Chronic Care', description: 'Review glucose log and continue current plan.', favorite: true, version: 'v1.0' },
  { id: 'TPL-03', name: 'Routine examination', category: 'General OPD', description: 'Stable examination with preventive advice.', favorite: false, version: 'v1.1' },
];
export const doctorInvestigationCatalog = seedLabs;

const DoctorPortalContext = createContext(null);
const STORAGE_KEY = 'hms-doctor-portal-v1';

const clone = (value) => JSON.parse(JSON.stringify(value));
const readStored = () => {
  try {
    const raw = globalThis.localStorage?.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== 'object') return null;
    return parsed;
  } catch {
    return null;
  }
};

export function DoctorPortalProvider({ children }) {
  const [clinical] = useState(() => createClinicalProviderBridge({ role: 'DOCTOR', actorId: 'STAFF-0001', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01' }));
  const clinicalSnapshot = useSyncExternalStore(clinical.subscribe, clinical.read, clinical.read);
  const [initial] = useState(readStored);
  const [patients, setPatients] = useState(() => initial?.patients || clone(seedPatients));
  const [appointments, setAppointments] = useState(() => initial?.appointments || clone(seedAppointments));
  const [labs, setLabs] = useState(() => initial?.labs || clone(seedLabs));
  const [templates, setTemplates] = useState(() => initial?.templates || clone(seedTemplates));
  const [consultations, setConsultations] = useState(() => initial?.consultations || []);

  useEffect(() => {
    try {
      globalThis.localStorage?.setItem(
        STORAGE_KEY,
        JSON.stringify({ patients, appointments, labs, templates, consultations })
      );
    } catch {
      // Demo persistence is best effort; the in-memory session remains usable.
    }
  }, [appointments, consultations, labs, patients, templates]);

  const value = useMemo(() => ({
    clinical: { ...clinical, snapshot: clinicalSnapshot },
    patients,
    appointments,
    labs,
    templates,
    consultations,
    patient(id) { return patients.find((item) => item.id === id) || patients[0]; },
    toggleTemplate(id) { setTemplates((items) => items.map((item) => item.id === id ? { ...item, favorite: !item.favorite } : item)); },
    updateAppointment(id, status) { setAppointments((items) => items.map((item) => item.id === id ? { ...item, status } : item)); },
    saveConsultation(record) { setConsultations((items) => [...items, { ...record, id: record.id || `CONS-${items.length + 1}` }]); },
    createInvestigationOrder(payload) {
      if (clinical.status !== 'CONNECTED') throw new Error('Canonical clinical integration is unavailable; order remains local-only.');
      const records = clinicalSnapshot.records;
      const patient = records.patients.find((item) => item.patientId === payload.patientId) || records.patients[0];
      const encounter = records.encounters.find((item) => item.encounterId === payload.encounterId && item.patientId === patient?.patientId) || records.encounters.find((item) => item.patientId === patient?.patientId);
      if (!patient || !encounter) throw new Error('Select an authorized patient encounter before ordering an investigation.');
      const catalog = payload.category === 'LABORATORY' ? seedLabs.filter((item) => item.department === 'Pathology') : seedLabs.filter((item) => item.department === 'Radiology');
      if (!catalog.some((item) => item.name === payload.testName)) throw new Error('Select a valid investigation from the Doctor catalog.');
      if (!payload.indication?.trim()) throw new Error('Clinical indication is required.');
      const modality = payload.category === 'LABORATORY' ? 'LAB' : 'RADIOLOGY';
      const catalogId = payload.testName.replace(/[^A-Z0-9]+/gi, '-').toUpperCase();
      const orderInstanceId = payload.orderInstanceId || 'LEGACY-DEFAULT';
      const orderId = `DOC-${modality}-${patient.patientId}-${encounter.encounterId}-${catalogId}-${orderInstanceId}`;
      const committed = clinical.adapter.createInvestigation({ orderId, catalogId, name: payload.testName, indication: payload.indication.trim(), priority: payload.priority || 'Routine', notes: payload.notes || '', patientId: patient.patientId, encounterId: encounter.encounterId }, modality);
      setLabs((items) => items.some((item) => item.canonicalOrderId === committed.orderId) ? items : [{ name: committed.name, department: modality === 'LAB' ? 'Pathology' : 'Radiology', result: 'Awaiting processing', status: 'Pending', canonicalOrderId: committed.orderId, date: new Date().toLocaleDateString('en-IN') }, ...items]);
      return committed;
    },
    addTemplate(record) { setTemplates((items) => [...items, { ...record, id: `TPL-${items.length + 1}`, version: 'v1.0', favorite: false }]); },
    resetDemo() { setPatients(clone(seedPatients)); setAppointments(clone(seedAppointments)); setLabs(clone(seedLabs)); setTemplates(clone(seedTemplates)); setConsultations([]); },
  }), [appointments, consultations, labs, patients, templates, clinical, clinicalSnapshot]);

  return <DoctorPortalContext.Provider value={value}>{children}</DoctorPortalContext.Provider>;
}

export function useDoctorPortal() {
  const value = useContext(DoctorPortalContext);
  if (!value) throw new Error('useDoctorPortal must be used inside DoctorPortalProvider');
  return value;
}
