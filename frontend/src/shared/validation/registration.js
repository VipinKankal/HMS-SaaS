import { z } from 'zod';

export const registrationSchema = z.object({
  firstName: z.string().min(1, 'First name is required').max(100),
  lastName: z.string().max(100).optional(),
  dateOfBirth: z.string().min(1, 'Date of birth is required').refine((value) => {
    const [year, month, day] = value.split('-').map(Number);
    const date = new Date(year, month - 1, day);
    return date.getFullYear() === year && date.getMonth() === month - 1 && date.getDate() === day && date <= new Date();
  }, 'Date of birth cannot be in the future'),
  genderId: z.string().min(1, 'Gender is required'),
  mobileNumber: z.string().regex(/^[6-9]\d{9}$/, 'Enter a valid 10-digit Indian mobile number'),
  alternateMobile: z.string().max(30).optional(),
  emailAddress: z.union([z.literal(''), z.string().max(255).email('Invalid email address')]).optional(),
  addressLine: z.string().max(300).optional(),
  city: z.string().max(120).optional(),
  state: z.string().max(120).optional(),
  pinCode: z.string().max(20).optional(),
  identityDocumentType: z.string().max(100).optional(),
  identityDocumentReference: z.string().max(255).optional(),
  abhaNumber: z.union([z.literal(''), z.string().regex(/^\d{14}$/, 'ABHA number must contain 14 digits')]),
  emergencyContactName: z.string().max(150).optional(),
  emergencyContactNumber: z.string().max(30).optional(),
  emergencyContactRelationship: z.string().max(50).optional(),
  guardianName: z.string().max(150).optional(),
  registrationPath: z.enum(['ABHA', 'NON_ABHA']),
  relatedPatientId: z.string().optional(),
  relationshipType: z.string().optional(),
}).refine((data) => data.registrationPath !== 'ABHA' || (data.abhaNumber && data.abhaNumber.length > 0), {
  message: 'ABHA number is required for ABHA registration',
  path: ['abhaNumber'],
}).refine((data) => {
  const hasRelated = data.relatedPatientId && data.relatedPatientId.length > 0;
  const hasRelationship = data.relationshipType && data.relationshipType.length > 0;
  return hasRelated === hasRelationship;
}, {
  message: 'Choose both an existing patient and relationship, or neither',
  path: ['relatedPatientId'],
});

export default registrationSchema;
