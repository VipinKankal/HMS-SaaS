import { z } from 'zod';

export const patientRegistrationSchema = z.object({
  firstName: z.string().min(1, 'First name is required').max(100),
  middleName: z.string().max(100).optional(),
  lastName: z.string().min(1, 'Last name is required').max(100),
  dateOfBirth: z.string().refine(
    (date) => !date || !isNaN(new Date(date).getTime()),
    'Invalid date of birth'
  ),
  gender: z.enum(['MALE', 'FEMALE', 'OTHER'], {
    required_error: 'Gender is required',
  }),
  bloodGroup: z.string().max(10).optional(),
  mobile: z.string().min(10, 'Mobile number must be at least 10 digits').max(15),
  email: z.string().email('Invalid email address').optional(),
  address: z.string().max(500).optional(),
  city: z.string().max(100).optional(),
  state: z.string().max(100).optional(),
  postalCode: z.string().max(20).optional(),
  governmentId: z.string().max(100).optional(),
  consentGiven: z.boolean().refine((val) => val === true, {
    message: 'Consent is required to proceed',
  }),
});