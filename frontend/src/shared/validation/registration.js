import { z } from 'zod';

export const registrationSchema = z.object({
  firstName: z.string().min(1, 'First name is required').max(100),
  lastName: z.string().max(100).optional(),
  dateOfBirth: z.string().optional(),
  estimatedAgeYears: z.string().optional(),
  genderId: z.string().min(1, 'Gender is required'),
  mobileNumber: z.string().max(30).optional(),
  alternateMobile: z.string().max(30).optional(),
  emailAddress: z.union([z.literal(''), z.string().max(255).email('Invalid email address')]).optional(),
  addressLine: z.string().max(300).optional(),
  city: z.string().max(120).optional(),
  state: z.string().max(120).optional(),
  pinCode: z.string().max(20).optional(),
  identityDocumentType: z.string().max(100).optional(),
  identityDocumentReference: z.string().max(255).optional(),
  abhaNumber: z.string().max(14).optional(),
  emergencyContactName: z.string().max(150).optional(),
  emergencyContactNumber: z.string().max(30).optional(),
  emergencyContactRelationship: z.string().max(50).optional(),
  guardianName: z.string().max(150).optional(),
  registrationPath: z.enum(['ABHA', 'NON_ABHA']),
  relatedPatientId: z.string().optional(),
  relationshipType: z.string().optional(),
}).refine((data) => data.dateOfBirth || data.estimatedAgeYears, {
  message: 'Provide date of birth or estimated age',
  path: ['dateOfBirth'],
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
