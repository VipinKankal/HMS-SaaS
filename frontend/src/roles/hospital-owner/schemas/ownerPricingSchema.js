import { z } from 'zod';

const f = (name, label, type = 'text', options) => ({ name, label, type, options });
const branch = f('branchId', 'Branch Name', 'branch');
const date = f('effectiveFrom', 'Effective From', 'date');
const reason = f('reason', 'Change Reason', 'textarea');
const current = (label) => f('currentPrice', label, 'readonly');
const price = (label) => f('newPrice', label, 'money');
export const pricingModules = {
  doctor: {
    title: 'Doctor Consultation Fees',
    path: 'doctor-fees',
    kind: 'DOCTOR_FEE',
    eventType: 'DOCTOR_FEE_CHANGED',
    fields: [
      branch,
      f('serviceId', 'Doctor Name', 'service'),
      f('consultationType', 'Consultation Type', 'select', ['New consultation']),
      current('Current Consultation Fee'),
      price('New Consultation Fee'),
      f('followUpFee', 'Follow-up Fee', 'money'),
      f('followUpValidity', 'Follow-up Validity (Days)', 'unsupported'),
      date,
      reason,
    ],
  },
  laboratory: {
    title: 'Laboratory Test Pricing',
    path: 'laboratory-pricing',
    kind: 'LAB_TEST',
    eventType: 'LABORATORY_PRICING_CHANGED',
    fields: [
      branch,
      f('serviceId', 'Laboratory Test', 'service'),
      f('code', 'Test Code', 'readonly'),
      f('category', 'Test Category', 'readonly'),
      current('Current Test Price'),
      price('New Test Price'),
      date,
      reason,
    ],
  },
  radiology: {
    title: 'Radiology Service Pricing',
    path: 'radiology-pricing',
    kind: 'RADIOLOGY_PROCEDURE',
    eventType: 'RADIOLOGY_PRICING_CHANGED',
    fields: [
      branch,
      f('serviceId', 'Radiology Service', 'service'),
      f('code', 'Service Code', 'readonly'),
      f('modality', 'Modality', 'readonly'),
      current('Current Service Price'),
      price('New Service Price'),
      date,
      reason,
    ],
  },
  bed: {
    title: 'Bed & IPD Pricing',
    path: 'bed-ipd-pricing',
    kind: 'IPD_BED',
    eventType: 'IPD_PRICING_CHANGED',
    fields: [
      branch,
      f('wardCategory', 'Ward / Room Category', 'select', ['General Ward', 'Private Room']),
      f('bedType', 'Bed Type', 'select', ['General', 'Private']),
      current('Current Daily Rate'),
      price('New Daily Rate'),
      f('nursingCharge', 'Nursing Charge', 'money'),
      f('serviceCharge', 'Service Charge', 'money'),
      f('admissionDeposit', 'Admission Deposit', 'money'),
      date,
      reason,
    ],
  },
  package: {
    title: 'IPD Package Pricing',
    path: 'package-pricing',
    kind: 'IPD_PACKAGE',
    eventType: 'IPD_PRICING_CHANGED',
    fields: [
      branch,
      f('serviceId', 'IPD Package Name', 'service'),
      f('code', 'Package Code', 'readonly'),
      current('Current Package Price'),
      price('New Package Price'),
      f('coverage', 'Coverage / Inclusions', 'unsupported'),
      f('duration', 'Package Duration', 'unsupported'),
      date,
      reason,
    ],
  },
};
export const today = () => new Date().toLocaleDateString('en-CA');
const money = z
  .string()
  .regex(/^\d{1,9}(\.\d{1,2})?$/, 'Enter a non-negative amount with at most 2 decimal places.');
export function pricingSchema(module) {
  const config = pricingModules[module];
  if (!config) throw new Error('Unknown pricing module.');
  return z.object(
    Object.fromEntries(
      config.fields.map((field) => [
        field.name,
        field.type === 'money'
          ? money
          : field.name === 'effectiveFrom'
            ? z
                .string()
                .refine(
                  (value) =>
                    /^\d{4}-\d{2}-\d{2}$/.test(value) &&
                    Number.isFinite(Date.parse(value)) &&
                    new Date(`${value}T12:00:00`).toLocaleDateString('en-CA') === value &&
                    value >= today(),
                  'Choose today or a future date.'
                )
            : field.name === 'reason'
              ? z
                  .string()
                  .trim()
                  .min(1, 'Change reason is required.')
                  .max(500, 'Use at most 500 characters.')
              : field.type === 'unsupported' || field.type === 'readonly'
                ? z.string()
                : field.options
                  ? z.enum(field.options)
                  : z.string().trim().min(1, 'This field is required.'),
      ])
    )
  );
}
export const toCents = (amount) => {
  if (!money.safeParse(String(amount)).success) throw new Error('Invalid currency amount.');
  const [whole, fraction = ''] = String(amount).split('.');
  return Number(whole) * 100 + Number(fraction.padEnd(2, '0'));
};
export const currency = (cents) =>
  new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(cents / 100);
