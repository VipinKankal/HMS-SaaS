/* eslint-disable perfectionist/sort-imports, perfectionist/sort-named-imports */
import toast from 'react-hot-toast';
import { useState, useSyncExternalStore } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';

import { DemoContext } from './demoState';
import { resetAllDemoData } from '../../../services/demoDataReset.js';
import { createClinicalProviderBridge } from '../../../services/clinicalDemoIntegration.js';
import { createMockService } from '../services/receptionistMockService.js';
/* eslint-enable perfectionist/sort-imports, perfectionist/sort-named-imports */

export function DemoProvider({ children }) {
  const [service] = useState(() => createMockService());
  const [queryClient] = useState(() => new QueryClient());
  const state = useSyncExternalStore(service.subscribe, service.getSnapshot);
  const [clinical] = useState(() => createClinicalProviderBridge({ role: 'RECEPTIONIST', actorId: 'STAFF-0002', organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01' }));
  const clinicalSnapshot = useSyncExternalStore(clinical.subscribe, clinical.read, clinical.read);
  const act = (action, data, simulate = false) => {
    try {
      const result = simulate ? service.simulate(action, data) : service.act(action, data);
      if (!simulate && clinical.status === 'CONNECTED' && action === 'book') {
        const patientId = `PAT-LEGACY-${result.result.patientId}`;
        clinical.adapter.registerPatient({ patientId, legacyPatientId: result.result.patientId, organizationId: 'DEMO-HOSP-001', branchId: 'DEMO-HOSP-001-BR-01', name: result.result.patientName || result.result.patientId, status: 'ACTIVE', version: 1 });
        clinical.adapter.bookAppointment({ appointmentId: `APT-LEGACY-${result.result.id}`, legacyAppointmentId: result.result.id, organizationId: 'DEMO-HOSP-001', patientId, doctorId: result.result.doctorId, date: result.result.date, status: result.result.status, legacyRecord: true });
      }
      if (!simulate && clinical.status === 'CONNECTED' && action === 'appointment' && ['Checked-in', 'Late'].includes(data.status)) clinical.adapter.checkInAppointment(`APT-LEGACY-${result.result.id}`);
      queryClient.invalidateQueries({ queryKey: ['receptionist'] });
      if (action !== 'read') toast.success('Demo changes saved');
      return { ok: true, result };
    } catch (error) {
      toast.error(error.message);
      return { ok: false, error: error.message };
    }
  };
  const reset = () => {
    try {
      resetAllDemoData();
      service.clear();
      queryClient.removeQueries({ queryKey: ['receptionist'] });
      toast.success('Demo data cleared');
    } catch (error) {
      toast.error(`Unable to reset demo: ${error.message}`);
    }
  };
  return (
    <QueryClientProvider client={queryClient}>
      <DemoContext.Provider value={{ state, act, reset, clinical: { ...clinical, snapshot: clinicalSnapshot } }}>{children}</DemoContext.Provider>
    </QueryClientProvider>
  );
}
export { useDemo } from './demoState';
