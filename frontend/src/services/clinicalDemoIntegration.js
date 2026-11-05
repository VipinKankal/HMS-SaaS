/* eslint-disable perfectionist/sort-named-imports */
import { getClinicalDemoSession } from './clinicalDemoSession.js';
import { STORAGE_KEY, createSharedWorkflowStore } from './sharedWorkflowStore.js';
import { createRadiologyAdapter, createLaboratoryAdapter, createDoctorAdapter, createReceptionistAdapter } from './sharedWorkflowAdapters.js';
import { validateConnectedDemoSeed, INSTALLATION_STATUS, CONNECTED_DEMO_SCHEMA_VERSION, CONNECTED_DEMO_SEED_KEY, bootstrapConnectedDemoSeed } from './connectedDemoSeed.js';
/* eslint-enable perfectionist/sort-named-imports */

export const CLINICAL_INTEGRATION_KEY = 'hms-clinical-demo-integration-v1';
export const CLINICAL_ROLES = Object.freeze(['RECEPTIONIST', 'DOCTOR', 'LABORATORY_STAFF', 'RADIOLOGY_STAFF']);
export const CLINICAL_SCHEMA_COMPATIBILITY = Object.freeze({ manifestSchemaVersion: 2, storeSchemaVersion: 1, compatible: true, contract: 'Manifest schema validates seed structure; store schema validates persisted collection container. Neither version is migrated by Phase E.2.' });
export const CLINICAL_WORKFLOW_EVENT = 'hms-clinical-workflow-change';

const readJson = (storage, key) => { try { return JSON.parse(storage?.getItem(key) || 'null'); } catch { return null; } };

export function resolveCanonicalIdentity({ organizationId, branchId, dataset }) {
  const branch = dataset?.branches?.find((item) => item.branchId === branchId);
  if (!branch || branch.organizationId !== organizationId) return { valid: false, reason: 'Canonical organization/branch scope could not be verified.' };
  return { valid: true, organizationId, branchId };
}

export function initializeClinicalDemoIntegration({ storage = globalThis.localStorage, organizationId, branchId, actorId, role, permissions = [] } = {}) {
  if (!CLINICAL_ROLES.includes(role)) return { status: 'LEGACY_FALLBACK', reason: 'Unsupported clinical role.' };
  if (['LABORATORY_STAFF', 'RADIOLOGY_STAFF'].includes(role)) {
    const session = getClinicalDemoSession(globalThis.sessionStorage);
    if (!session || session.role !== role) return { status: 'LEGACY_FALLBACK', reason: 'A valid matching clinical demo session is required.' };
    if ((actorId && actorId !== session.actorId) || (organizationId && organizationId !== session.organizationId) || (branchId && branchId !== session.branchId)) return { status: 'LEGACY_FALLBACK', reason: 'Clinical demo session scope mismatch.' };
    actorId = session.actorId;
    organizationId = session.organizationId;
    branchId = session.branchId;
    permissions = session.permissions;
  }
  const existingManifest = readJson(storage, CONNECTED_DEMO_SEED_KEY);
  if (existingManifest && existingManifest.installationStatus !== INSTALLATION_STATUS.INSTALLED) return { status: 'LEGACY_FALLBACK', reason: 'Canonical seed initialization is not installed.', seed: existingManifest };
  const seed = existingManifest?.installationStatus === INSTALLATION_STATUS.INSTALLED ? existingManifest : bootstrapConnectedDemoSeed(storage);
  if (seed?.installationStatus !== INSTALLATION_STATUS.INSTALLED) return { status: 'LEGACY_FALLBACK', reason: 'Canonical seed is not installed.', seed };
  if (seed.schemaVersion !== CONNECTED_DEMO_SCHEMA_VERSION) return { status: 'LEGACY_FALLBACK', reason: 'Canonical seed schema version is incompatible.', seed };
  const store = createSharedWorkflowStore(storage);
  const state = store.read();
  if (state.schemaVersion !== CLINICAL_SCHEMA_COMPATIBILITY.storeSchemaVersion) return { status: 'LEGACY_FALLBACK', reason: `Shared workflow store schema ${state.schemaVersion} is not supported by the current adapter.`, seed };
  const organization = state.organizations.find((item) => item.organizationId === organizationId);
  const identity = resolveCanonicalIdentity({ organizationId, branchId, dataset: state });
  if (!organization || !identity.valid) return { status: 'LEGACY_FALLBACK', reason: 'Canonical tenant/branch identity was not verified.', seed };
  const adapterArgs = { store, actorId, branchId, permissions };
  const adapter = role === 'RECEPTIONIST' ? createReceptionistAdapter(adapterArgs) : role === 'DOCTOR' ? createDoctorAdapter(adapterArgs) : role === 'LABORATORY_STAFF' ? createLaboratoryAdapter(adapterArgs) : createRadiologyAdapter(adapterArgs);
  return { status: 'CONNECTED', role, organizationId, branchId, adapter, seed, validation: validateConnectedDemoSeed(storage), storageKeys: { canonical: STORAGE_KEY, manifest: CONNECTED_DEMO_SEED_KEY, integration: CLINICAL_INTEGRATION_KEY } };
}

export function createClinicalProviderBridge(options = {}) {
  const initialization = initializeClinicalDemoIntegration(options);
  const storage = options.storage || globalThis.localStorage;
  let snapshot;
  const read = () => {
    if (snapshot) return snapshot;
    if (initialization.status !== 'CONNECTED') { snapshot = { status: initialization.status, reason: initialization.reason, records: {} }; return snapshot; }
    const state = createSharedWorkflowStore(storage).read();
    const collections = ['patients', 'appointments', 'queueEntries', 'encounters', 'consultations', 'prescriptions', 'laboratoryOrders', 'laboratorySamples', 'laboratoryResults', 'laboratoryReports', 'radiologyStudies', 'radiologyImages', 'radiologyReports', 'ipdAdmissions', 'bedAssignments', 'notifications'];
    snapshot = { status: 'CONNECTED', records: Object.fromEntries(collections.map((collection) => [collection, (state[collection] || []).filter((item) => item.branchId === options.branchId && item.organizationId === options.organizationId)])) };
    return snapshot;
  };
  const subscribe = (listener) => { const onChange = () => { snapshot = null; listener(); }; globalThis.addEventListener?.(CLINICAL_WORKFLOW_EVENT, onChange); globalThis.addEventListener?.('storage', onChange); return () => { globalThis.removeEventListener?.(CLINICAL_WORKFLOW_EVENT, onChange); globalThis.removeEventListener?.('storage', onChange); }; };
  return { ...initialization, read, subscribe };
}
