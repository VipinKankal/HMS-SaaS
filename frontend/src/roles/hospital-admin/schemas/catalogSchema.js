import { z } from 'zod';

const f = (name, label, type = 'text', options, required = true) => ({
  name,
  label,
  type,
  options,
  required,
});
export const catalogs = {
  laboratory: {
    title: 'Laboratory Tests',
    path: '/api/v1/lab-test-masters',
    fields: [
      f('name', 'Test Name'),
      f('code', 'Test Code (generated on save)', 'readonly', undefined, false),
      f('categoryId', 'Category', 'labCategory', undefined, false),
      f('sampleTypeId', 'Sample Type', 'sample', undefined, false),
      f('collectionMethod', 'Collection Method / Instructions', 'text', undefined, false),
      f('measurementUnits', 'Measurement Unit', 'text', undefined, false),
      f('referenceRangeConfig', 'Reference Range', 'textarea', undefined, false),
      f('turnaroundMinutes', 'Turnaround Time (minutes)', 'number', undefined, false),
      f('preparationInstructions', 'Preparation Instructions', 'textarea', undefined, false),
      f('resultFormat', 'Result Format', 'select', ['STRUCTURED', 'NUMERIC', 'TEXT'], false),
      f('status', 'Availability Status', 'select', ['ACTIVE', 'INACTIVE']),
      f('branch', 'Assigned Branch', 'branch', undefined, false),
    ],
    columns: [
      'code',
      'name',
      'categoryId',
      'sampleTypeId',
      'turnaroundMinutes',
      'status',
      'updatedAt',
    ],
    labels: [
      'Test Code',
      'Test Name',
      'Category',
      'Sample Type',
      'Turnaround (min)',
      'Status',
      'Updated At',
    ],
    preserve: [
      'description',
      'billingUnitId',
      'turnaroundHours',
      'sampleContainer',
      'patientPreparation',
      'fastingInstructions',
      'methodology',
      'testParameters',
      'criticalValuePolicy',
      'reportingDepartment',
      'internalNotes',
    ],
  },
  radiology: {
    title: 'Radiology Services',
    path: '/api/v1/radiology/procedures',
    fields: [
      f('name', 'Service Name'),
      f('code', 'Service Code (generated on save)', 'readonly', undefined, false),
      f('modalityId', 'Modality', 'modality', undefined, false),
      f('bodyPart', 'Body Part', 'text', undefined, false),
      f('description', 'Procedure Description', 'textarea', undefined, false),
      f('patientPreparation', 'Preparation Instructions', 'textarea', undefined, false),
      f('durationMinutes', 'Estimated Duration (minutes)', 'number', undefined, false),
      f(
        'contrastRequirement',
        'Contrast Requirement',
        'select',
        ['REQUIRED', 'NOT_REQUIRED'],
        false
      ),
      f('reportingDepartment', 'Reporting Department / Method', 'text', undefined, false),
      f('status', 'Availability Status', 'select', ['ACTIVE', 'INACTIVE']),
      f('branch', 'Assigned Branch', 'branch', undefined, false),
      f('internalNotes', 'Additional Notes', 'textarea', undefined, false),
    ],
    columns: ['code', 'name', 'modalityName', 'bodyPart', 'durationMinutes', 'status', 'updatedAt'],
    labels: [
      'Service Code',
      'Service Name',
      'Modality',
      'Body Part',
      'Duration (min)',
      'Status',
      'Updated At',
    ],
    preserve: [
      'categoryId',
      'imagingProtocol',
      'reportingTurnaround',
      'equipmentRequirements',
      'safetyFlags',
      'eligibilityNotes',
    ],
  },
  wards: {
    title: 'Wards',
    path: '/api/v1/wards',
    fields: [
      f('name', 'Ward Name'),
      f('code', 'Ward Code (generated on save)', 'readonly', undefined, false),
      f('wardType', 'Ward Type', 'select', [
        'GENERAL',
        'ICU',
        'HDU',
        'PEDIATRIC',
        'MATERNITY',
        'ISOLATION',
        'OTHER',
      ]),
      f('description', 'Ward Description', 'textarea', undefined, false),
      f('status', 'Operational Status', 'select', ['ACTIVE', 'INACTIVE']),
      f('branch', 'Assigned Branch', 'branch', undefined, false),
    ],
    columns: ['code', 'name', 'wardType', 'branchName', 'status'],
    labels: ['Ward Code', 'Ward Name', 'Ward Type', 'Branch', 'Operational Status'],
    preserve: ['internalNotes', 'building', 'floor', 'genderPolicy'],
  },
  rooms: {
    title: 'Rooms',
    path: '/api/v1/rooms',
    fields: [
      f('wardId', 'Parent Ward', 'ward'),
      f('roomNumber', 'Room Number'),
      f('roomType', 'Room Category', 'select', [
        'GENERAL',
        'SEMI_PRIVATE',
        'PRIVATE',
        'DELUXE',
        'ICU',
        'HDU',
        'ISOLATION',
      ]),
      f('location', 'Room Location / Floor'),
      f('status', 'Operational Status', 'select', ['ACTIVE', 'INACTIVE']),
      f('notes', 'Room Notes', 'textarea', undefined, false),
    ],
    columns: ['serviceCode', 'roomNumber', 'wardName', 'roomType', 'location', 'capacity', 'status'],
    labels: ['Service Code', 'Room Number', 'Parent Ward', 'Category', 'Location', 'Capacity', 'Status'],
    preserve: ['expectedUpdatedAt', 'capacity', 'roomName', 'eligibility', 'facilities'],
  },
  beds: {
    title: 'Beds',
    path: '/api/v1/beds',
    fields: [
      f('roomId', 'Parent Room', 'room'),
      f('bedNumber', 'Bed Number'),
      f('bedType', 'Bed Type', 'bedType'),
      f('status', 'Initial Status', 'bedStatus'),
      f('equipment', 'Bed Features', 'equipment', undefined, false),
      f('notes', 'Bed Notes', 'textarea', undefined, false),
    ],
    columns: ['serviceCode', 'bedNumber', 'roomName', 'wardName', 'bedType', 'status', 'active'],
    labels: ['Service Code', 'Bed Number', 'Room', 'Ward', 'Bed Type', 'Current Status', 'Active'],
    preserve: ['wardId', 'eligibility', 'active', 'expectedUpdatedAt'],
  },
  'ipd-packages': {
    title: 'IPD Packages',
    path: '/api/v1/hospital-admin/ipd-packages',
    fields: [
      f('name', 'Package Name'),
      f('code', 'Package Code (generated on save)', 'readonly', undefined, false),
      f('description', 'Description', 'textarea'),
      f('category', 'Category'),
      f('departmentId', 'Applicable Department', 'department'),
      f('includedServices', 'Included Services', 'services'),
      f('exclusions', 'Excluded Services / Exclusions', 'textarea', undefined, false),
      f('includedDays', 'Duration (days)', 'integer'),
      f('clinicalEligibilityNotes', 'Eligibility Criteria', 'textarea', undefined, false),
      f('status', 'Configuration Status', 'readonly', undefined, false),
      f('branch', 'Assigned Branch', 'branch', undefined, false),
      f('internalNotes', 'Additional Notes', 'textarea', undefined, false),
    ],
    columns: [
      'code',
      'name',
      'category',
      'departmentName',
      'includedDays',
      'status',
      'pricingStatus',
      'updatedAt',
    ],
    labels: [
      'Package Code',
      'Package Name',
      'Category',
      'Department',
      'Duration (days)',
      'Configuration Status',
      'Pricing Readiness',
      'Updated At',
    ],
    preserve: [
      'bedCategory',
      'accommodationNotes',
      'additionalChargesNotes',
      'roomCategory',
      'coverageStartRule',
    ],
  },
};
export function catalogSchema(kind) {
  return z.object(
    Object.fromEntries(
      catalogs[kind].fields.map((field) => {
        let value =
          field.type === 'integer'
            ? z.coerce
                .number()
                .int()
                .min(field.name === 'floor' ? -100 : 1)
                .max(field.name === 'capacity' ? 50 : 100000)
            : field.type === 'number'
              ? z.coerce.number().min(0)
              : field.type === 'equipment'
                ? z.array(z.string())
                : field.type === 'services'
                  ? z
                      .array(
                        z.object({
                          serviceType: z.enum(['LAB', 'RADIOLOGY']),
                          serviceId: z.string().uuid(),
                          quantity: z.coerce.number().int().positive(),
                          coverageNotes: z.string().max(1000).optional(),
                        })
                      )
                      .min(1)
                      .refine(
                        (rows) =>
                          new Set(rows.map((row) => `${row.serviceType}:${row.serviceId}`)).size ===
                          rows.length,
                        'Remove duplicate services.'
                      )
                  : ['labCategory', 'sample', 'modality', 'ward', 'room', 'department'].includes(
                        field.type
                      )
                  ? z.string().uuid()
                    : field.options
                      ? z.enum(field.options)
                      : z
                          .string()
                          .trim()
                          .min(1)
                          .max(field.type === 'textarea' ? 2000 : field.name === 'code' ? 50 : 200);
        if (!field.required || ['readonly', 'unsupported', 'branch'].includes(field.type))
          value = z.union([value, z.literal('')]).optional();
        return [field.name, value];
      })
    )
  );
}
export function catalogPayload(kind, values, existing = {}) {
  existing ??= {};
  const parsed = catalogSchema(kind).parse(values);
  const config = catalogs[kind];
  const result = Object.fromEntries(
    (config.preserve || [])
      .filter((key) => existing[key] !== undefined)
      .map((key) => [key, existing[key]])
  );
  for (const field of config.fields)
    if (!['branch', 'unsupported', 'readonly'].includes(field.type))
      result[field.name] = parsed[field.name] === '' ? null : parsed[field.name];
  if (kind === 'rooms' || kind === 'beds') result.expectedUpdatedAt = existing.updatedAt ?? null;
  if (kind === 'beds') {
    result.active = existing.active ?? true;
    result.status = existing.status ?? parsed.status;
    result.wardId = existing.wardId ?? null;
    result.eligibility = existing.eligibility ?? 'ANY';
  }
  if (kind === 'ipd-packages') result.status = existing.status ?? 'DRAFT';
  return result;
}
