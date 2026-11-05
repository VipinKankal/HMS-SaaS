import { linkedDemo } from '../demo-data/linkedDemo.js';
import { isDemoDataReset } from '../../../services/demoDataReset.js';
import { seedDemo, demoBranch, demoOrganization } from '../demo-data/seedDemo.js';

export const DEMO_KEY = 'hms-hospital-admin-demo:v1';
export const DEMO_EVENT = 'hms-hospital-admin-demo-changed';
const emptyDemoState = (value) => Array.isArray(value) ? [] : value && typeof value === 'object' ? Object.fromEntries(Object.entries(value).map(([key, entry]) => [key, emptyDemoState(entry)])) : value;
export function readDemo(storage = localStorage) {
  const saved = storage.getItem(DEMO_KEY);
  if (saved !== null) {
    let data;
    try {
      data = JSON.parse(saved);
    } catch {
      throw new Error('Saved demo data is invalid. Use Reset Demo Data to start again.');
    }
    if (
      data?.version !== 1 ||
      data.organizationId !== demoOrganization.id ||
      data.branchId !== demoBranch.id ||
      ![
        'staff',
        'invitations',
        'shifts',
        'documents',
        'audit',
        'notifications',
        'departments',
        'definitions',
      ].every((key) => Array.isArray(data[key])) ||
      !data.catalogs ||
      !data.checklists ||
      !data.professional
    )
      throw new Error(
        'Saved demo data is incompatible. It has been preserved. Reset is available.'
      );
    return linkedDemo(data);
  }
  const data = linkedDemo(isDemoDataReset(storage) ? emptyDemoState(seedDemo()) : seedDemo());
  storage.setItem(DEMO_KEY, JSON.stringify(linkedDemo(data)));
  return data;
}
export function persistDemo(data, storage = localStorage) {
  storage.setItem(DEMO_KEY, JSON.stringify(data));
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(DEMO_EVENT));
  return data;
}
export function resetDemo(storage = localStorage) {
  return persistDemo(linkedDemo(seedDemo()), storage);
}
