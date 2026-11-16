import { demoUuid } from '../../../utils/demo-uuid.js';
import { buildStaffPayload } from '../schemas/staffSchema.js';
import { catalogs, catalogSchema } from '../schemas/catalogSchema.js';

export const staffHeaders = [
  'fullName',
  'email',
  'roleCode',
  'departmentId',
  'phone',
  'qualification',
  'designation',
  'registrationNumber',
  'medicalCouncil',
  'registrationJurisdiction',
  'workUnit',
];
export function bulkHeaders(kind) {
  return kind === 'staff'
    ? staffHeaders
    : catalogs[kind].fields
        .filter((field) => !['branch', 'readonly', 'unsupported'].includes(field.type))
        .map((field) => field.name);
}
export function validateBulk(rows, kind, data, branchId) {
  const seen = new Set();
  return rows.map((row, index) => {
    let value = { ...row };
    let error = '';
    try {
      if (Object.keys(row).some((key) => !bulkHeaders(kind).includes(key)))
        throw new Error('Unsupported column; use the template.');
      const key = String(
        kind === 'staff'
          ? row.email
          : row.code || row.number || row.roomNumber || row.bedNumber || ''
      ).toLowerCase();
      if (!key) throw new Error('Email or catalog code / number is required.');
      const scopedKey = ['rooms', 'beds'].includes(kind)
        ? (row.roomId || row.wardId || '') + ':' + key
        : key;
      if (seen.has(scopedKey)) throw new Error('Duplicate in uploaded CSV.');
      seen.add(scopedKey);
      const existing = kind === 'staff' ? data.staff : data.catalogs[kind];
      if (
        existing.some(
          (item) =>
            String(
              kind === 'staff'
                ? item.email
                : item.code || item.number || item.roomNumber || item.bedNumber || ''
            ).toLowerCase() === key &&
            (!['rooms', 'beds'].includes(kind) ||
              item.wardId === row.wardId ||
              item.roomId === row.roomId)
        )
      )
        throw new Error('Record already exists.');
      if (kind === 'staff') {
        if (
          !data.departments.some((item) => item.id === row.departmentId && item.status === 'ACTIVE')
        )
          throw new Error('Select an active department from this branch.');
        value = buildStaffPayload(
          {
            gender: '',
            dateOfBirth: '',
            joiningDate: '',
            employmentType: 'FULL_TIME',
            experienceYears: '',
            shiftDefinitionId: '',
            ...row,
            branchId,
          },
          'bulk-' + demoUuid()
        );
      } else {
        if (kind === 'ipd-packages' && row.includedServices)
          value.includedServices = JSON.parse(row.includedServices);
        value = catalogSchema(kind).parse(value);
        if (
          kind === 'rooms' &&
          !data.catalogs.wards.some((item) => item.id === value.wardId && item.status === 'ACTIVE')
        )
          throw new Error('Valid active parent ward is required.');
        if (
          kind === 'beds' &&
          !data.catalogs.rooms.some((item) => item.id === value.roomId && item.status === 'ACTIVE')
        )
          throw new Error('Valid active parent room is required.');
      }
    } catch (failure) {
      error = failure.issues
        ? failure.issues.map((issue) => issue.path.join('.') + ': ' + issue.message).join('; ')
        : failure.message;
    }
    return { row: index + 1, source: row, value, error, status: error ? 'INVALID' : 'VALID' };
  });
}
