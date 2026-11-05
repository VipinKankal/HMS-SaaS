import { createConnectedDemoDataset } from './connectedDemoSeed.js';

export const CLINICAL_DEMO_SESSION_KEY = 'hms-clinical-demo-session-v1';
const DEMO_MODE = 'DEMO_ONLY';
const SESSION_TTL_MS = 8 * 60 * 60 * 1000;

// Explicit fixture: process access is assigned to the existing context-compatible accounts.
// Elevated clinical permissions remain unassigned until an approved account assignment exists.
export const CLINICAL_DEMO_ASSIGNMENTS = Object.freeze({
  'STAFF-0003': Object.freeze(['LAB_PROCESS']),
  'STAFF-0004': Object.freeze(['RADIOLOGY_PROCESS']),
});

const read = (storage) => { try { return JSON.parse(storage?.getItem(CLINICAL_DEMO_SESSION_KEY) || 'null'); } catch { return null; } };
const write = (storage, value) => storage.setItem(CLINICAL_DEMO_SESSION_KEY, JSON.stringify(value));

export function listClinicalDemoAccounts(dataset = createConnectedDemoDataset()) {
  return dataset.staffProfiles.filter((staff) => ['LABORATORY_STAFF', 'RADIOLOGY_STAFF'].includes(staff.role));
}

export function startClinicalDemoSession(accountId, storage = globalThis.sessionStorage, dataset = createConnectedDemoDataset(), now = Date.now()) {
  const account = listClinicalDemoAccounts(dataset).find((staff) => staff.staffId === accountId && staff.status === 'ACTIVE');
  if (!account) throw new Error('An active seeded Laboratory or Radiology account is required');
  const session = { mode: DEMO_MODE, sessionId: `clinical-demo-${account.staffId}`, actorId: account.staffId, organizationId: account.organizationId, branchId: account.branchId, role: account.role, permissions: [...(CLINICAL_DEMO_ASSIGNMENTS[account.staffId] || [])], active: true, issuedAt: new Date(now).toISOString(), expiresAt: new Date(now + SESSION_TTL_MS).toISOString() };
  write(storage, session);
  globalThis.dispatchEvent?.(new Event('hms-clinical-demo-session-change'));
  return session;
}

export function endClinicalDemoSession(storage = globalThis.sessionStorage) { storage?.removeItem(CLINICAL_DEMO_SESSION_KEY); globalThis.dispatchEvent?.(new Event('hms-clinical-demo-session-change')); }

export function getClinicalDemoSession(storage = globalThis.sessionStorage, dataset = createConnectedDemoDataset(), now = Date.now()) {
  const session = read(storage);
  if (!session || session.mode !== DEMO_MODE || session.active !== true || Date.parse(session.expiresAt) <= now) return null;
  const account = listClinicalDemoAccounts(dataset).find((staff) => staff.staffId === session.actorId);
  if (!account || account.status !== 'ACTIVE' || account.role !== session.role || account.organizationId !== session.organizationId || account.branchId !== session.branchId) return null;
  const permissions = CLINICAL_DEMO_ASSIGNMENTS[account.staffId] || [];
  if (JSON.stringify(session.permissions || []) !== JSON.stringify(permissions)) return null;
  return { ...session, permissions: [...permissions] };
}

export function hasClinicalDemoPermission(permission, storage = globalThis.sessionStorage, dataset, now) { return Boolean(getClinicalDemoSession(storage, dataset, now)?.permissions.includes(permission)); }

export function getClinicalDemoCapabilities(storage = globalThis.sessionStorage, dataset, now) {
  const session = getClinicalDemoSession(storage, dataset, now);
  const has = (permission) => Boolean(session?.permissions.includes(permission));
  return { session, canProcess: has(session?.role === 'LABORATORY_STAFF' ? 'LAB_PROCESS' : 'RADIOLOGY_PROCESS'), canVerify: has(session?.role === 'LABORATORY_STAFF' ? 'LAB_VERIFY' : 'RADIOLOGY_VERIFY'), canRelease: has(session?.role === 'LABORATORY_STAFF' ? 'LAB_RELEASE' : 'RADIOLOGY_RELEASE'), canPerformQC: has('RADIOLOGY_QC') };
}
