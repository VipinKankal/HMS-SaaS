import { useMemo, useState, useEffect, useContext, createContext } from 'react';

import { doctorApi } from '../services/doctorApiService';

const DoctorPortalContext = createContext(null);

export const doctorInvestigationCatalog = [
  ['LAB-CBC', 'Complete Blood Count (CBC)', 'Laboratory'],
  ['LAB-CRP', 'C-Reactive Protein (CRP)', 'Laboratory'],
  ['LAB-URINE', 'Urine Routine Examination', 'Laboratory'],
  ['RAD-KNEE', 'X-Ray Knee AP & Lateral', 'Radiology'],
  ['RAD-CHEST', 'Chest X-Ray PA View', 'Radiology'],
  ['RAD-MRI', 'MRI Knee Joint', 'Radiology'],
];

export function DoctorPortalProvider({ children }) {
  const [patients, setPatients] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [consultations, setConsultations] = useState([]);
  const [labs, setLabs] = useState([]);
  const [templates, setTemplates] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadData = async () => {
    setLoading(true);
    try {
      await Promise.all([
        doctorApi.listPatients({ size: 100 }).then(async (r) => {
          const b = await r.json().catch(() => ({}));
          if (r.ok && b.data) setPatients(b.data.content || []);
        }),
        doctorApi.listAppointments({ size: 100 }).then(async (r) => {
          const b = await r.json().catch(() => ({}));
          if (r.ok && b.data) setAppointments(b.data.content || []);
        }),
      ]);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const saveConsultation = async (record) => {
    const response = await doctorApi.createConsultation(record.visitId, {
      diagnosis: record.diagnosis || '',
      treatment: record.treatment || '',
      notes: record.notes || '',
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.message || 'Consultation save failed');
    setConsultations((items) => [...items, { ...record, id: body.data?.id || `CONS-${Date.now()}` }]);
    return body.data;
  };

  const updateAppointment = async (id, status) => {
    const response = await doctorApi.updateAppointment(id, { status });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.message || 'Appointment update failed');
    setAppointments((items) => items.map((a) => (a.id === id ? { ...a, status } : a)));
    return body.data;
  };

  const createInvestigationOrder = async (payload) => {
    const modality = payload.category === 'LABORATORY' ? 'LAB' : 'RADIOLOGY';
    const response = await doctorApi.createOpdVisit({
      patientId: payload.patientId,
      doctorId: payload.doctorId || '',
      visitType: payload.category,
      reason: payload.indication || '',
      notes: payload.notes || '',
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.message || 'Investigation order failed');
    setLabs((items) => [
      { name: payload.testName, department: modality === 'LAB' ? 'Pathology' : 'Radiology', result: 'Awaiting processing', status: 'Pending', canonicalOrderId: body.data?.id || `ORD-${Date.now()}`, date: new Date().toLocaleDateString('en-IN') },
      ...items,
    ]);
    return body.data;
  };

  const addTemplate = (record) => setTemplates((items) => [...items, { ...record, id: `TPL-${items.length + 1}`, version: 'v1.0', favorite: false }]);

  const resetDemo = () => {
    setPatients([]);
    setAppointments([]);
    setLabs([]);
    setTemplates([]);
    setConsultations([]);
  };

  const value = useMemo(() => {
    const patient = (id) => patients.find((item) => item.id === id) || patients[0];
    return {
      patients,
      appointments,
      labs,
      templates,
      consultations,
      loading,
      error,
      patient,
      toggleTemplate: (id) => setTemplates((items) => items.map((item) => item.id === id ? { ...item, favorite: !item.favorite } : item)),
      updateAppointment,
      saveConsultation,
      createInvestigationOrder,
      addTemplate,
      resetDemo,
    };
  }, [patients, appointments, labs, templates, consultations, loading, error]);

  return <DoctorPortalContext.Provider value={value}>{children}</DoctorPortalContext.Provider>;
}

export function useDoctorPortal() {
  const value = useContext(DoctorPortalContext);
  if (!value) throw new Error('useDoctorPortal must be used inside DoctorPortalProvider');
  return value;
}
