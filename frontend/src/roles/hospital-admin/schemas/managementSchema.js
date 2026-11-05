import { z } from 'zod';

const field = (name, label, type = 'text', options, required = true) => ({
  name,
  label,
  type,
  options,
  required,
});
const optional = (schema) => z.union([schema, z.literal('')]).optional();
export const managementForms = {
  editStaff: {
    title: 'Edit Staff',
    permission: 'USER_UPDATE',
    fields: [
      field('firstName', 'First Name'),
      field('middleName', 'Middle Name', 'text', undefined, false),
      field('lastName', 'Last Name'),
      field('email', 'Email', 'email'),
      field('phone', 'Mobile', 'tel', undefined, false),
      field('employeeCode', 'Staff Code', 'readonly', undefined, false),
      field('departmentId', 'Department', 'department', undefined, false),
    ],
  },
  access: {
    title: 'Manage Login Access',
    permission: null,
    fields: [
      field('currentStatus', 'Current Status', 'readonly', undefined, false),
      field('status', 'Requested Action', 'accessStatus'),
      field('reason', 'Reason', 'textarea'),
      field('confirmed', 'Confirm Access Change', 'checkbox'),
    ],
  },
  role: {
    title: 'Change Staff Role',
    permission: 'USER_UPDATE',
    fields: [field('roleCode', 'New Role', 'role')],
  },
  assignShift: {
    title: 'Assign Shift',
    permission: 'USER_UPDATE',
    fields: [
      field('userId', 'Staff', 'staff'),
      field('shiftDate', 'Duty Date', 'date'),
      field('shiftDefinitionId', 'Shift', 'shift'),
      field('startTime', 'Start Time', 'readonly', undefined, false),
      field('endTime', 'End Time', 'readonly', undefined, false),
      field('workUnit', 'Work Unit', 'workUnit', undefined, false),
      field('notes', 'Notes', 'textarea', undefined, false),
    ],
  },
  editShift: {
    title: 'Edit Shift',
    permission: 'USER_UPDATE',
    fields: [
      field('shiftDate', 'Duty Date', 'date'),
      field('shiftDefinitionId', 'Shift', 'shift'),
      field('startTime', 'Start Time', 'readonly', undefined, false),
      field('endTime', 'End Time', 'readonly', undefined, false),
      field('notes', 'Notes', 'textarea', undefined, false),
    ],
  },
  uploadDocument: {
    title: 'Upload Staff Document',
    permission: 'DOCUMENT_UPLOAD',
    fields: [
      field('staffId', 'Staff', 'staff'),
      field('category', 'Document Type'),
      field('title', 'Document Name'),
      field('file', 'File', 'file'),
      field('issueDate', 'Issue Date', 'date', undefined, false),
      field('expiry', 'Expiry Date', 'date', undefined, false),
      field('remarks', 'Remarks', 'textarea', undefined, false),
    ],
  },
  verifyDocument: {
    title: 'Review Staff Document',
    permission: 'USER_UPDATE',
    fields: [
      field('currentStatus', 'Current Status', 'readonly', undefined, false),
      field('verificationStatus', 'Decision', 'select', ['UNVERIFIED', 'VERIFIED', 'REJECTED']),
      field('expiresAt', 'Expiry Date', 'date', undefined, false),
      field('remarks', 'Remarks', 'textarea', undefined, false),
    ],
  },
  checklist: {
    title: 'Update Onboarding Checklist',
    permission: 'USER_UPDATE',
    fields: [
      field('task', 'Checklist Item', 'select', ['ORIENTATION']),
      field('completed', 'Completed', 'checkbox'),
      field('completedAt', 'Completion Date', 'date', undefined, false),
      field('remarks', 'Remarks', 'textarea', undefined, false),
    ],
  },
  password: {
    title: 'Change Password',
    fields: [
      field('currentPassword', 'Current Password', 'password'),
      field('newPassword', 'New Password', 'password'),
      field('confirmPassword', 'Confirm New Password', 'password'),
    ],
  },
  shiftDefinition: {
    title: 'Create Shift Definition',
    permission: 'USER_UPDATE',
    fields: [
      field('code', 'Shift Code'),
      field('name', 'Shift Name'),
      field('startTime', 'Start Time', 'time'),
      field('endTime', 'End Time', 'time'),
      field('crossesMidnight', 'Crosses Midnight', 'checkbox'),
    ],
  },
};
export function managementSchema(mode) {
  const fields = managementForms[mode].fields;
  let schema = z.object(
    Object.fromEntries(
      fields.map((f) => {
        let value =
          f.type === 'checkbox'
            ? z.boolean()
            : f.type === 'file'
              ? z
                  .any()
                  .refine(
                    (file) =>
                      file &&
                      file.size > 0 &&
                      file.size <= 5 * 1024 * 1024 &&
                      ['application/pdf', 'image/png', 'image/jpeg'].includes(file.type),
                    'Choose a PDF, PNG or JPEG, up to 5 MB.'
                  )
              : f.type === 'email'
                ? z.email().max(255)
                : ['staff', 'shift', 'department'].includes(f.type)
                  ? z.uuid()
                  : f.type === 'date'
                    ? z.string().regex(/^\d{4}-\d{2}-\d{2}$/)
                    : f.type === 'password'
                      ? z
                          .string()
                          .min(f.name === 'currentPassword' ? 1 : 8)
                          .max(200)
                      : f.options
                        ? z.enum(f.options)
                        : z
                            .string()
                            .trim()
                            .min(1)
                            .max(f.type === 'textarea' ? 1000 : 300);
        if (!f.required || ['readonly', 'unsupported'].includes(f.type)) value = optional(value);
        return [f.name, value];
      })
    )
  );
  if (mode === 'password')
    schema = schema.refine((v) => v.newPassword === v.confirmPassword, {
      path: ['confirmPassword'],
      message: 'Passwords must match.',
    });
  if (mode === 'access')
    schema = schema.refine((v) => v.confirmed, {
      path: ['confirmed'],
      message: 'Confirm this access change.',
    });
  if (mode === 'shiftDefinition')
    schema = schema.refine(
      (v) => v.startTime !== v.endTime && (v.crossesMidnight || v.endTime > v.startTime),
      { path: ['endTime'], message: 'Choose a valid shift time range.' }
    );
  return schema;
}
export function managementPayload(mode, value) {
  switch (mode) {
    case 'editStaff':
      return Object.fromEntries(
        ['firstName', 'middleName', 'lastName', 'email', 'phone', 'departmentId'].map((key) => [
          key,
          value[key] || null,
        ])
      );
    case 'access':
      return { status: value.status, reason: value.reason };
    case 'role':
      return { roleCode: value.roleCode };
    case 'assignShift':
      return {
        userId: value.userId,
        shiftDefinitionId: value.shiftDefinitionId,
        shiftDate: value.shiftDate,
        notes: value.notes || null,
        workUnit: value.workUnit || null,
      };
    case 'editShift':
      return {
        shiftDefinitionId: value.shiftDefinitionId,
        shiftDate: value.shiftDate,
        notes: value.notes || null,
      };
    case 'verifyDocument':
      return {
        verificationStatus: value.verificationStatus,
        remarks: value.remarks || '',
        expiresAt: value.expiresAt ? new Date(`${value.expiresAt}T23:59:59`).toISOString() : null,
      };
    case 'checklist':
      return {
        task: value.task,
        completed: value.completed,
        completedAt: value.completedAt || null,
        remarks: value.remarks || '',
      };
    case 'password':
      return { currentPassword: value.currentPassword, newPassword: value.newPassword };
    case 'shiftDefinition':
      return {
        code: value.code,
        name: value.name,
        startTime: value.startTime,
        endTime: value.endTime,
        crossesMidnight: value.crossesMidnight,
      };
    default:
      throw new Error('Unsupported form.');
  }
}
