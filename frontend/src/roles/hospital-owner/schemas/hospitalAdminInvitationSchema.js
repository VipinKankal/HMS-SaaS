import { z } from 'zod';

export const hospitalAdminInvitationSchema = z.object({
  branchId: z.string().min(1, 'Assigned branch is required.'),
  fullName: z
    .string()
    .trim()
    .min(1, 'Admin full name is required.')
    .max(200, 'Use at most 200 characters.')
    .refine(
      (value) =>
        Array.from(value).every(
          (character) => character.charCodeAt(0) >= 32 && character.charCodeAt(0) !== 127
        ),
      'Enter a valid administrator name.'
    ),
  email: z
    .string()
    .trim()
    .toLowerCase()
    .max(255, 'Use at most 255 characters.')
    .pipe(z.string().email('Enter a valid admin email.')),
});
