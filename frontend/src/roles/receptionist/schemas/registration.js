import { z } from 'zod';

import { today } from '../mock/seed.js';
import { validDate } from '../utils/validation.js';

export const registrationSchema = z
  .object({
    name: z.string().trim().min(3, 'Enter full patient name'),
    gender: z.string().min(1, 'Select gender'),
    dob: z.string(),
    unknownDob: z.boolean(),
    age: z.string(),
    bloodGroup: z.string(),
    mobile: z.string().regex(/^[6-9]\d{9}$/, 'Enter a valid 10-digit Indian mobile'),
    alternateMobile: z
      .string()
      .refine((s) => !s || /^[6-9]\d{9}$/.test(s), 'Invalid alternate mobile'),
    email: z
      .string()
      .refine((s) => !s || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(s), 'Invalid email address'),
    address: z.string().trim().min(5, 'Address required'),
    aadhaar: z.string().refine((s) => !s || /^\d{12}$/.test(s), 'Aadhaar must be 12 digits'),
    emergencyName: z.string().min(3, 'Emergency contact name required'),
    emergencyMobile: z.string().regex(/^[6-9]\d{9}$/, 'Valid emergency contact mobile required'),
    relationship: z.string().min(1, 'Select relationship'),
  })
  .superRefine((data, ctx) => {
    if (
      data.unknownDob
        ? data.age === '' ||
          !Number.isInteger(Number(data.age)) ||
          Number(data.age) < 0 ||
          Number(data.age) > 120
        : !validDate(data.dob) || data.dob > today() || data.dob < '1906-01-01'
    )
      ctx.addIssue({
        code: 'custom',
        path: [data.unknownDob ? 'age' : 'dob'],
        message: 'Enter valid DOB or estimated age (0–120)',
      });
  });
