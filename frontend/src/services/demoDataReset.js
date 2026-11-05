// Central, browser-only cleanup for data created by the frontend demo stores.
// It deliberately never calls Storage.clear(), so auth and unrelated app data survive.
export const DEMO_RESET_EVENT = 'hms-demo-data-reset';
export const DEMO_RESET_MARKER = 'hms-demo-data-reset:v1';

const localExactKeys = new Set([
  'city-care-receptionist-v2',
  'hms-laboratory-demo-v1',
  'hms-radiology-demo-v1',
  'hms-hospital-admin-demo:v1',
  'hms-hospital-admin-branch-staff:v1',
  'hms-branch-pending-requests:v1',
  'hms-super-admin-hospital-onboarding:v1',
  'hms-super-admin-branch-workflow-v1',
  'hms-super-admin-subscriptions-v1',
  'hms-owner-organization-demo-v1',
  'hms-notifications-cleared-before',
]);

const localPrefixes = [
  'hms-owner-branch-requests:v1:',
  'hms-owner-hospital-admins:v1:',
  'hms-owner-workspace:v1:',
  'hms-super-admin-hospital-onboarding:v1:recovery:',
];

const sessionKeys = new Set([
  'hms-onboarding-owner-session:v1',
  'hms-onboarding-admin-session:v1',
  'hms-hospital-registration-preview',
]);

function matchingKeys(storage, exact, prefixes) {
  const keys = [];
  for (let index = 0; index < (storage?.length || 0); index += 1) {
    const key = storage.key(index);
    if (key && (exact.has(key) || prefixes.some((prefix) => key.startsWith(prefix)))) keys.push(key);
  }
  return keys;
}

export function isDemoDataReset(storage = globalThis.localStorage) {
  return storage?.getItem(DEMO_RESET_MARKER) === 'true';
}

export function resetAllDemoData({ localStorage = globalThis.localStorage, sessionStorage = globalThis.sessionStorage } = {}) {
  const removed = {
    local: matchingKeys(localStorage, localExactKeys, localPrefixes),
    session: matchingKeys(sessionStorage, sessionKeys, []),
  };
  removed.local.forEach((key) => localStorage.removeItem(key));
  removed.session.forEach((key) => sessionStorage.removeItem(key));
  // The marker prevents legacy fallback seed factories from recreating records on refresh.
  localStorage.setItem(DEMO_RESET_MARKER, 'true');
  if (typeof window !== 'undefined') window.dispatchEvent(new CustomEvent(DEMO_RESET_EVENT, { detail: removed }));
  return removed;
}

export function listenForDemoDataReset(callback) {
  if (typeof window === 'undefined') return undefined;
  window.addEventListener(DEMO_RESET_EVENT, callback);
  window.addEventListener('storage', callback);
  return () => {
    window.removeEventListener(DEMO_RESET_EVENT, callback);
    window.removeEventListener('storage', callback);
  };
}
