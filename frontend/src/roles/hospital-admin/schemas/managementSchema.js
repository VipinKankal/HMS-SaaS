import { z } from 'zod';

const field = (name, label, type = 'text', required = true) => ({ name, label, type, required });
export const managementForms = {
  editStaff: {
    title: 'Edit Profile',
    permission: 'USER_UPDATE',
    fields: [
      field('firstName', 'First Name'),
      field('middleName', 'Middle Name', 'text', false),
      field('lastName', 'Last Name'),
      field('email', 'Email', 'email'),
      field('phone', 'Mobile', 'tel', false),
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
};

export function managementSchema(mode) {
  const fields = managementForms[mode].fields;
  let schema = z.object(Object.fromEntries(fields.map((item) => {
    let value = item.type === 'email'
      ? z.string().email().max(255)
      : item.type === 'password'
        ? z.string().min(item.name === 'currentPassword' ? 1 : 8).max(200)
        : z.string().trim().min(1).max(300);
    if (!item.required) value = z.union([value, z.literal('')]).optional();
    return [item.name, value];
  })));
  if (mode === 'password') schema = schema.refine(
    (value) => value.newPassword === value.confirmPassword,
    { path: ['confirmPassword'], message: 'Passwords must match.' }
  );
  return schema;
}

export function managementPayload(mode, value) {
  if (mode === 'editStaff')
    return Object.fromEntries(['firstName', 'middleName', 'lastName', 'email', 'phone'].map((key) => [key, value[key] || null]));
  if (mode === 'password') return { currentPassword: value.currentPassword, newPassword: value.newPassword };
  throw new Error('Unsupported form.');
}
