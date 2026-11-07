/* eslint-disable perfectionist/sort-imports, perfectionist/sort-named-imports */
import toast from 'react-hot-toast';
import { useState, useSyncExternalStore, useEffect } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';

import { DemoContext } from './demoState.js';
import { createClinicalProviderBridge } from '../../../services/clinicalDemoIntegration.js';
import { receptionistApi } from '../services/receptionistApiService';

export function DemoProvider({ children }) {
  const [queryClient] = useState(() => new QueryClient());
  const [state, setState] = useState({ patients: [], appointments: [], ipd: [], beds: [], doctors: [], tasks: [], handovers: [], requests: [], notifications: [], audit: [], profile: {}, payments: [], followups: [], corrections: [], version: 2 });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [clinical] = useState(() => createClinicalProviderBridge({ role: 'RECEPTIONIST', actorId: 'STAFF-0002', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01' }));
  const clinicalSnapshot = useSyncExternalStore(clinical.subscribe, clinical.read, clinical.read);

  const loadPatients = async () => {
    setLoading(true);
    try {
      const response = await receptionistApi.listPatients({ size: 100 });
      const body = await response.json().catch(() => ({}));
      if (response.ok && body.data) {
        setState((prev) => ({ ...prev, patients: body.data.content || [] }));
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadPatients();
  }, []);

  const act = async (action, data, simulate = false) => {
    try {
      setError(null);
      let result;

      switch (action) {
        case 'register': {
          const response = await receptionistApi.registerPatient({
            name: data.name,
            gender: data.gender,
            dateOfBirth: data.dob || null,
            estimatedAge: data.unknownDob ? Number(data.age || 0) : null,
            mobile: data.mobile,
            alternateMobile: data.alternateMobile || null,
            email: data.email || null,
            address: data.address,
            aadhaar: data.aadhaar || null,
            emergencyContactName: data.emergencyName,
            emergencyContactMobile: data.emergencyMobile,
            relationship: data.relationship,
            bloodGroup: data.bloodGroup || null,
          });
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Patient registration failed');
          result = { ok: true, result: body.data };
          break;
        }
        case 'book': {
          const response = await receptionistApi.bookAppointment({
            patientId: data.patientId,
            doctorId: data.doctorId,
            date: data.date,
            time: data.time,
            type: data.type,
            reason: data.reason || '',
          });
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Appointment booking failed');
          result = { ok: true, result: body.data };
          break;
        }
        case 'appointment': {
          const response = await receptionistApi.updateAppointment(data.id, { status: data.status });
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Appointment update failed');
          result = { ok: true, result: body.data };
          break;
        }
        case 'payment': {
          const response = await receptionistApi.bookAppointment(data.targetId, { payment: data.amount, method: data.method });
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Payment failed');
          result = { ok: true, result: body.data };
          break;
        }
        case 'requestAdmission': {
          const response = await receptionistApi.createAdmissionRequest({
            patientId: data.patientId,
            doctorId: data.doctorId,
            reason: data.reason,
            attendant: data.attendant,
            mobile: data.mobile,
            ward: data.ward,
            deposit: Number(data.deposit || 0),
          });
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Admission request failed');
          result = { ok: true, result: body.data };
          break;
        }
        case 'checkout': {
          result = { ok: true, result: { status: 'Checked out' } };
          break;
        }
        case 'handover': {
          result = { ok: true, result: { handover: true } };
          break;
        }
        case 'correction': {
          result = { ok: true, result: { status: 'Pending Review' } };
          break;
        }
        case 'task': {
          if (data.id) {
            await receptionistApi.completeTask(data.id);
          } else {
            await receptionistApi.createTask({ text: data.text });
          }
          result = { ok: true, result: {} };
          break;
        }
        case 'shift': {
          await receptionistApi.createShiftHandover({ text: data.text, from: data.from, to: data.to });
          result = { ok: true, result: {} };
          break;
        }
        case 'reminder': {
          result = { ok: true, result: {} };
          break;
        }
        case 'read': {
          result = { ok: true, result: {} };
          break;
        }
        case 'profile': {
          result = { ok: true, result: data };
          break;
        }
        case 'print': {
          result = { ok: true, result: {} };
          break;
        }
        default:
          throw new Error('Unknown operation');
      }

      if (!simulate) toast.success('Saved');
      await loadPatients();
      return result;
    } catch (err) {
      setError(err.message);
      toast.error(err.message);
      return { ok: false, error: err.message };
    }
  };

  const reset = () => {
    setState({
      patients: [], appointments: [], ipd: [], beds: [], doctors: [], tasks: [], handovers: [], requests: [], notifications: [], audit: [], profile: {}, payments: [], followups: [], corrections: [], version: 2,
    });
    toast.success('Data cleared');
  };

  return (
    <QueryClientProvider client={queryClient}>
      <DemoContext.Provider value={{ state, act, reset, loading, error, clinical: { ...clinical, snapshot: clinicalSnapshot } }}>{children}</DemoContext.Provider>
    </QueryClientProvider>
  );
}
export { useDemo } from './demoState.js';
