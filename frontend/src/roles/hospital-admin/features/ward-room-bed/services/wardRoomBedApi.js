import { apiFetch } from '../../../../../services/apiClient';

const ENDPOINTS = {
  ward: '/api/v1/wards',
  room: '/api/v1/rooms',
  bed: '/api/v1/beds',
  setup: '/api/v1/facility-setup',
};
const PAGE_SIZE = 100;
const ROOM_TYPES_FROM_API = {
  GENERAL: 'General',
  SEMI_PRIVATE: 'Semi-Private',
  PRIVATE: 'Private',
  DELUXE: 'Deluxe',
  ICU: 'ICU Room',
  HDU: 'HDU',
  ISOLATION: 'Isolation',
};
const ROOM_TYPES_TO_API = Object.fromEntries(
  Object.entries(ROOM_TYPES_FROM_API).map(([code, label]) => [label, code])
);
const BED_TYPE_LABELS = {
  STANDARD: 'General Bed',
  SEMI_PRIVATE: 'Semi-Private Bed',
  PRIVATE: 'Private Bed',
  ICU: 'ICU Bed',
  ELECTRIC: 'Electric Bed',
  HDU: 'HDU Bed',
  PEDIATRIC: 'Pediatric Bed',
  ISOLATION: 'Isolation Bed',
};

function titleCase(value) {
  return String(value ?? '')
    .toLowerCase()
    .replace(/_/g, ' ')
    .replace(/\b\w/g, (letter) => letter.toUpperCase());
}

function normalizeStatus(value) {
  const status = String(value ?? '').toUpperCase();
  if (status === 'ACTIVE') return 'Active';
  if (status === 'INACTIVE') return 'Inactive';
  if (status === 'ARCHIVED') return 'Archived';
  throw new Error('The facility record status is invalid.');
}

function normalizeWard(record) {
  if (!record?.id || !record?.code || !record?.name || !record?.wardType) {
    throw new Error('The ward response is incomplete.');
  }
  const knownTypes = [
    'General Ward',
    'Private Ward',
    'ICU',
    'NICU',
    'PICU',
    'Maternity Ward',
    'Emergency Ward',
  ];
  const wardType = record.wardType;
  const isKnownType = knownTypes.includes(wardType);
  return {
    ...record,
    type: isKnownType ? wardType : 'Other',
    customType: isKnownType ? '' : wardType,
    status: normalizeStatus(record.status),
    building: record.building ?? '',
    floor: record.floor ?? 0,
    genderPolicy: record.genderPolicy ?? 'ANY',
    description: record.description ?? '',
    internalNotes: record.internalNotes ?? '',
    isLive: true,
  };
}

function normalizeRoom(record) {
  if (!record?.id || !record?.serviceCode || !record?.roomNumber || !record?.wardId) {
    throw new Error('The room response is incomplete.');
  }
  const type = ROOM_TYPES_FROM_API[String(record.roomType ?? '').toUpperCase()];
  if (!type) throw new Error('The room response contains an unsupported room type.');
  return {
    ...record,
    code: record.serviceCode,
    name: record.roomNumber,
    type,
    customType: '',
    status: normalizeStatus(record.status),
    capacity: record.capacity,
    description: record.notes || '',
    location: record.location || '',
    eligibility: record.eligibility || 'ANY',
    facilities: record.facilities || '',
    updatedAt: record.updatedAt,
    isLive: true,
  };
}

function normalizeBed(record, bedTypes) {
  if (!record?.id || !record?.serviceCode || !record?.bedNumber || !record?.bedType) {
    throw new Error('The bed response is incomplete.');
  }
  const option = bedTypes.find((item) => item.code === record.bedType);
  const isConfiguredType = Boolean(option);
  const occupancy = String(record.status ?? '').toUpperCase();
  if (!['AVAILABLE', 'OCCUPIED', 'RESERVED', 'MAINTENANCE', 'CLEANING'].includes(occupancy)) {
    throw new Error('The bed occupancy status is invalid.');
  }
  return {
    ...record,
    code: record.serviceCode,
    name: record.bedNumber,
    type: isConfiguredType ? record.bedType : 'Other',
    typeLabel: option?.label || BED_TYPE_LABELS[record.bedType] || record.bedType,
    customType: isConfiguredType ? '' : record.bedType,
    eligibility: record.eligibility || 'ANY',
    status: record.configurationStatus
      ? normalizeStatus(record.configurationStatus)
      : record.active ? 'Active' : 'Inactive',
    occupancy: titleCase(occupancy),
    equipment: Array.isArray(record.equipment) ? record.equipment : [],
    notes: record.notes || '',
    updatedAt: record.updatedAt,
    isLive: true,
  };
}

async function readApiResponse(response, entity) {
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(
      body?.message || body?.error?.message || `${entity} request failed (${response.status}).`
    );
  }
  return body?.data ?? body;
}

async function listAll(kind, normalize, status = 'ALL') {
  const records = [];
  let page = 0;
  let totalPages = 1;
  while (page < totalPages) {
    const statusParameter = kind === 'bed' ? 'configurationStatus' : 'status';
    const response = await apiFetch(
      `${ENDPOINTS[kind]}?${statusParameter}=${encodeURIComponent(status)}&page=${page}&size=${PAGE_SIZE}`, {
      method: 'GET',
      });
    const result = await readApiResponse(response, kind);
    const content = Array.isArray(result) ? result : result?.content;
    if (!Array.isArray(content)) throw new Error(`The ${kind} list response is invalid.`);
    records.push(...content.map(normalize));
    totalPages = Array.isArray(result) ? 1 : Number(result.totalPages);
    if (!Number.isInteger(totalPages) || totalPages < 0) {
      throw new Error(`The ${kind} pagination response is invalid.`);
    }
    page += 1;
  }
  return records;
}

function requestStatus(record) {
  return String(record.status || 'Active').toUpperCase();
}

function toWardRequest(record) {
  return {
    name: record.name.trim(),
    code: record.code || null,
    wardType: record.type === 'Other' ? record.customType.trim() : record.type,
    status: requestStatus(record),
    building: record.building.trim(),
    floor: Number(record.floor),
    genderPolicy: record.genderPolicy || 'ANY',
    description: record.description?.trim() || null,
    internalNotes: record.internalNotes?.trim() || null,
  };
}

function toRoomRequest(record) {
  const roomType = ROOM_TYPES_TO_API[record.type];
  if (!roomType) throw new Error('Select a supported room type.');
  return {
    wardId: record.wardId,
    roomNumber: record.name.trim(),
    roomName: record.roomName?.trim() || null,
    roomType,
    status: requestStatus(record),
    location: record.location.trim(),
    capacity: Number(record.capacity),
    eligibility: record.eligibility || 'ANY',
    facilities: record.facilities?.trim() || null,
    notes: record.description?.trim() || null,
    expectedUpdatedAt: record.updatedAt || null,
  };
}

function toBedRequest(record, isEdit) {
  const isCustomType = record.type === 'Other';
  const bedType = isCustomType ? record.customType.trim() : record.type;
  return {
    roomId: record.roomId,
    wardId: record.wardId,
    bedNumber: record.name.trim(),
    bedType,
    status: isEdit ? null : String(record.occupancy || 'Available').toUpperCase(),
    eligibility: record.eligibility || 'ANY',
    equipment: record.equipment || [],
    notes: record.notes?.trim() || null,
    active: record.status !== 'Inactive',
    expectedUpdatedAt: record.updatedAt || null,
    customBedType: isCustomType,
  };
}

async function save(kind, record, isEdit) {
  const request =
    kind === 'ward'
      ? toWardRequest(record)
      : kind === 'room'
        ? toRoomRequest(record)
        : toBedRequest(record, isEdit);
  const url = isEdit ? `${ENDPOINTS[kind]}/${encodeURIComponent(record.id)}` : ENDPOINTS[kind];
  const response = await apiFetch(url, {
    method: isEdit ? 'PUT' : 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  });
  const result = await readApiResponse(response, kind);
  if (kind === 'ward') return normalizeWard(result);
  if (kind === 'room') return normalizeRoom(result);
  return normalizeBed(result, record.bedTypes || []);
}

export const listWards = () => listAll('ward', normalizeWard);
export const listRooms = () => listAll('room', normalizeRoom);

export async function listBeds(bedTypes) {
  return listAll('bed', (record) => normalizeBed(record, bedTypes));
}

export async function getBedInventoryOptions() {
  const response = await apiFetch(`${ENDPOINTS.bed}/options`, { method: 'GET' });
  const result = await readApiResponse(response, 'bed options');
  for (const key of ['bedTypes', 'eligibility', 'equipment']) {
    if (!Array.isArray(result?.[key])) {
      throw new Error(`The bed ${key} options response is invalid.`);
    }
    if (result[key].some((option) => !option?.code || !option?.label)) {
      throw new Error(`A bed ${key} option is incomplete.`);
    }
  }
  return {
    ...result,
    bedTypes: result.bedTypes.map((option) => ({
      ...option,
      label: BED_TYPE_LABELS[option.code] || option.label,
    })),
    eligibility: result.eligibility.map((option) => ({
      ...option,
      label: titleCase(option.code),
    })),
    equipment: result.equipment.map((option) => ({
      ...option,
      label: titleCase(option.code),
    })),
  };
}

export const saveWard = (record, isEdit) => save('ward', record, isEdit);
export const saveRoom = (record, isEdit) => save('room', record, isEdit);
export const saveBed = (record, isEdit, bedTypes) => save('bed', { ...record, bedTypes }, isEdit);

export async function changeFacilityStatus(kind, id, status, reason, bedTypes = []) {
  const response = await apiFetch(`${ENDPOINTS[kind]}/${encodeURIComponent(id)}/status`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status: status.toUpperCase(), reason: reason.trim() }),
  });
  const result = await readApiResponse(response, kind);
  if (kind === 'ward') return normalizeWard(result);
  if (kind === 'room') return normalizeRoom(result);
  return normalizeBed(result, bedTypes);
}

export async function changeBedReservation(id, status, reason, bedTypes = []) {
  const response = await apiFetch(`${ENDPOINTS.bed}/${encodeURIComponent(id)}/reservation`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status, reason: reason.trim() }),
  });
  const result = await readApiResponse(response, 'bed reservation');
  return normalizeBed(result, bedTypes);
}

export async function changeBedMaintenance(id, status, reason, bedTypes = []) {
  const response = await apiFetch(`${ENDPOINTS.bed}/${encodeURIComponent(id)}/maintenance`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ status, reason: reason.trim() }),
  });
  const result = await readApiResponse(response, 'bed maintenance');
  return normalizeBed(result, bedTypes);
}

export async function completeBedCleaning(id, bedTypes = []) {
  const response = await apiFetch(
    `${ENDPOINTS.bed}/${encodeURIComponent(id)}/cleaning-complete`,
    { method: 'POST' }
  );
  const result = await readApiResponse(response, 'bed cleaning');
  return normalizeBed(result, bedTypes);
}

export async function removeFacilityRecord(kind, id, reason, bedTypes = []) {
  const response = await apiFetch(`${ENDPOINTS[kind]}/${encodeURIComponent(id)}`, {
    method: 'DELETE',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ reason: reason.trim() }),
  });
  const result = await readApiResponse(response, kind);
  if (kind === 'ward') return normalizeWard(result);
  if (kind === 'room') return normalizeRoom(result);
  return normalizeBed(result, bedTypes);
}

export async function permanentlyDeleteFacilityRecord(kind, id) {
  const response = await apiFetch(
    `${ENDPOINTS[kind]}/${encodeURIComponent(id)}/permanent`,
    {
      method: 'DELETE',
    }
  );
  await readApiResponse(response, kind);
}

export function normalizeFacilityRecord(kind, record, bedTypes = []) {
  if (kind === 'ward') return normalizeWard(record);
  if (kind === 'room') return normalizeRoom(record);
  return normalizeBed(record, bedTypes);
}

export async function getFacilitySetup() {
  const response = await apiFetch(ENDPOINTS.setup, { method: 'GET' });
  const result = await readApiResponse(response, 'facility setup');
  if (!result?.branchId || !['NOT_STARTED', 'IN_PROGRESS', 'SETUP_COMPLETED'].includes(result.setupStatus)
      || !Array.isArray(result.requirements) || !Array.isArray(result.unmetRequirements)) {
    throw new Error('The facility setup response is invalid.');
  }
  return result;
}

export async function completeFacilitySetup() {
  const response = await apiFetch('/api/v1/facility-setup/complete', { method: 'POST' });
  const result = await readApiResponse(response, 'facility setup');
  if (!result?.branchId || !['NOT_STARTED', 'IN_PROGRESS', 'SETUP_COMPLETED'].includes(result.setupStatus)
      || !Array.isArray(result.requirements) || !Array.isArray(result.unmetRequirements)) {
    throw new Error('The facility setup completion response is invalid.');
  }
  return result;
}


