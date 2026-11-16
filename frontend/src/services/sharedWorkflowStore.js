const STORAGE_KEY = 'hms-shared-workflow-v1';
const CHANGE_EVENT = 'hms-clinical-workflow-change';
const SCHEMA_VERSION = 1;

export const WORKFLOW_EVENTS = Object.freeze({
  PATIENT_REGISTERED: 'PATIENT_REGISTERED',
  APPOINTMENT_BOOKED: 'APPOINTMENT_BOOKED',
  PATIENT_CHECKED_IN: 'PATIENT_CHECKED_IN',
  CONSULTATION_STARTED: 'CONSULTATION_STARTED',
  LAB_ORDER_CREATED: 'LAB_ORDER_CREATED',
  RADIOLOGY_ORDER_CREATED: 'RADIOLOGY_ORDER_CREATED',
  LAB_RESULT_SUBMITTED: 'LAB_RESULT_SUBMITTED',
  LAB_RESULT_VERIFIED: 'LAB_RESULT_VERIFIED',
  LAB_REPORT_RELEASED: 'LAB_REPORT_RELEASED',
  RADIOLOGY_IMAGES_READY: 'RADIOLOGY_IMAGES_READY',
  RADIOLOGY_REPORT_VERIFIED: 'RADIOLOGY_REPORT_VERIFIED',
  RADIOLOGY_REPORT_RELEASED: 'RADIOLOGY_REPORT_RELEASED',
  IPD_ADMISSION_ADVICE_CREATED: 'IPD_ADMISSION_ADVICE_CREATED',
  IPD_DISCHARGE_ADVICE_CREATED: 'IPD_DISCHARGE_ADVICE_CREATED',
});

export const ROLES = Object.freeze({
  RECEPTIONIST: 'RECEPTIONIST',
  DOCTOR: 'DOCTOR',
  LABORATORY_STAFF: 'LABORATORY_STAFF',
  RADIOLOGY_STAFF: 'RADIOLOGY_STAFF',
});

const EMPTY_STATE = () => ({
  schemaVersion: SCHEMA_VERSION,
  organizations: [],
  branches: [],
  staffProfiles: [],
  patients: [],
  appointments: [],
  queueEntries: [],
  encounters: [],
  consultations: [],
  prescriptions: [],
  investigations: [],
  laboratoryOrders: [],
  laboratorySamples: [],
  laboratoryResults: [],
  laboratoryReports: [],
  radiologyStudies: [],
  radiologyImages: [],
  radiologyReports: [],
  ipdAdmissions: [],
  beds: [],
  bedAssignments: [],
  payments: [],
  notifications: [],
  auditEvents: [],
  workflowEvents: [],
});

const arrayKeys = Object.keys(EMPTY_STATE()).filter((key) => key !== 'schemaVersion');
const clone = (value) => JSON.parse(JSON.stringify(value));
const makeId = (prefix) => `${prefix}-${crypto.randomUUID()}`;
const now = () => new Date().toISOString();
const recordMatchesId = (record, recordId) => [record.organizationId, record.branchId, record.staffId, record.patientId, record.appointmentId, record.queueEntryId, record.encounterId, record.orderId, record.sampleId, record.resultId, record.studyId, record.reportId, record.admissionId, record.bedAssignmentId, record.dischargeId, record.notificationId].includes(recordId);
const collectionRecordId = (record) => [record.organizationId, record.branchId, record.staffId, record.patientId, record.appointmentId, record.queueEntryId, record.encounterId, record.orderId, record.sampleId, record.resultId, record.studyId, record.reportId, record.admissionId, record.bedAssignmentId, record.dischargeId, record.notificationId].find(Boolean);

function readStorage(storage) {
  try {
    const raw = storage?.getItem(STORAGE_KEY);
    if (!raw) return EMPTY_STATE();
    const parsed = JSON.parse(raw);
    if (!parsed || typeof parsed !== 'object') return EMPTY_STATE();
    const state = { ...EMPTY_STATE(), ...parsed, schemaVersion: SCHEMA_VERSION };
    arrayKeys.forEach((key) => { if (!Array.isArray(state[key])) state[key] = []; });
    return state;
  } catch {
    return EMPTY_STATE();
  }
}

function writeStorage(storage, state) {
  try { storage?.setItem(STORAGE_KEY, JSON.stringify(state)); globalThis.dispatchEvent?.(new Event(CHANGE_EVENT)); return true; } catch { return false; }
}

export function migrateSharedWorkflow(storage = globalThis.localStorage) {
  const state = readStorage(storage);
  if (!storage?.getItem(STORAGE_KEY)) writeStorage(storage, state);
  return clone(state);
}

export function createSharedWorkflowStore(storage = globalThis.localStorage) {
  let state = migrateSharedWorkflow(storage);
  const persist = () => { if (!writeStorage(storage, state)) throw new Error('Shared workflow storage is unavailable'); };
  const read = () => clone(state);
  const query = (collection, predicate = () => true) => read()[collection].filter(predicate);
  const append = (collection, record) => { if (!Array.isArray(state[collection])) throw new Error(`Unknown workflow collection: ${collection}`); state[collection].push(clone(record)); persist(); return clone(record); };
  const update = (collection, recordId, branchId, patch) => {
    const rows = state[collection];
    if (!Array.isArray(rows)) throw new Error(`Unknown workflow collection: ${collection}`);
    const index = rows.findIndex((record) => recordMatchesId(record, recordId) && record.branchId === branchId);
    if (index < 0) throw new Error('Workflow record not found in branch');
    rows[index] = { ...rows[index], ...clone(patch) };
    persist();
    return clone(rows[index]);
  };
  const upsert = (collection, record, branchId) => {
    const id = collectionRecordId(record);
    if (!id) throw new Error('Workflow record requires a stable ID');
    const existing = state[collection]?.find((item) => recordMatchesId(item, id) && item.branchId === branchId);
    return existing ? update(collection, id, branchId, record) : append(collection, record);
  };

  const emit = ({ type, actorId, actorRole, branchId, targetId, payload = {} }) => {
    if (!Object.values(WORKFLOW_EVENTS).includes(type) || !actorId || !branchId || !targetId) throw new Error('Invalid workflow event');
    if (state.workflowEvents.some((event) => event.type === type && event.targetId === targetId && event.payload?.dedupeKey === payload.dedupeKey && payload.dedupeKey)) return clone(state.workflowEvents.find((event) => event.type === type && event.targetId === targetId && event.payload?.dedupeKey === payload.dedupeKey));
    const event = { eventId: makeId('EVT'), type, actorId, actorRole, branchId, targetId, timestamp: now(), payload: clone(payload) };
    state.workflowEvents.push(event);
    state.auditEvents.push({ eventId: event.eventId, actorId, actorRole, branchId, targetId, timestamp: event.timestamp, type, payload: clone(payload) });
    persist();
    return clone(event);
  };

  const notify = ({ eventId, recipientRole, recipientId, branchId, targetId, message }) => {
    if (state.notifications.some((item) => item.eventId === eventId && item.recipientId === recipientId)) return;
    state.notifications.push({ eventId, notificationId: makeId('NTF'), recipientRole, recipientId, branchId, targetId, message, read: false, createdAt: now() });
    persist();
  };

  const setNotificationRead = (notificationId, recipientId, branchId, isRead = true) => {
    const notification = state.notifications.find((item) => item.notificationId === notificationId && item.recipientId === recipientId && item.branchId === branchId);
    if (!notification) throw new Error('Notification not found in branch');
    notification.read = isRead;
    persist();
    return clone(notification);
  };

  const can = ({ role, permission }) => ({
    [ROLES.RECEPTIONIST]: ['PATIENT_REGISTER', 'APPOINTMENT_MANAGE', 'QUEUE_MANAGE', 'IPD_ADMIN'].includes(permission),
    [ROLES.DOCTOR]: ['CLINICAL_CONSULTATION', 'INVESTIGATION_ORDER', 'IPD_CLINICAL_ADVICE'].includes(permission),
    [ROLES.LABORATORY_STAFF]: ['LAB_PROCESS'].includes(permission),
    [ROLES.RADIOLOGY_STAFF]: ['RADIOLOGY_PROCESS'].includes(permission),
  }[role] || false);

  const transition = (current, next, allowed) => {
    if (!allowed[current]?.includes(next)) throw new Error(`Invalid workflow transition: ${current} -> ${next}`);
    return next;
  };

  return { read, query, append, update, upsert, emit, notify, setNotificationRead, can, transition, storageKey: STORAGE_KEY };
}

export { STORAGE_KEY };
