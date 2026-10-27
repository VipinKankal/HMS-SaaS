import { z } from 'zod'

const mobilePattern = /^[6-9]\d{9}$/

export const patientEditSchema = z.object({
  name: z.string().trim().min(2, 'Enter the patient name.').max(100),
  mobile: z.string().regex(mobilePattern, 'Enter a valid 10-digit Indian mobile number.'),
  email: z.string().trim().email('Enter a valid email address.').or(z.literal('')).optional().default(''),
  addressLine1: z.string().trim().max(160).optional().default(''),
  city: z.string().trim().max(80).optional().default(''),
  emergencyName: z.string().trim().max(100).optional().default(''),
  emergencyMobile: z.string().regex(/^$|^[6-9]\d{9}$/, 'Enter a valid 10-digit mobile number.').optional().default(''),
})

export const patientRegistrationSchema = z
  .object({
    name: z.string().trim().min(2, 'Enter the patient’s full name.').max(100, 'Name is too long.'),
    dob: z.string().min(1, 'Date of birth is required.'),
    genderId: z.string().uuid('Select a gender.'),
    mobile: z.string().regex(mobilePattern, 'Enter a valid 10-digit Indian mobile number.'),
    email: z.string().trim().email('Enter a valid email address.').or(z.literal('')).optional().default(''),
    abhaMode: z.enum(['number', 'exception']),
    abhaNumber: z.string().optional().default(''),
    abhaExceptionReason: z.string().optional().default(''),
    abhaExceptionNote: z.string().optional().default(''),
    duplicateReviewAcknowledged: z.boolean().default(false),
    familyPatientId: z.string().optional().default(''),
    familyRelation: z.string().optional().default(''),
    familyAuthorizationConfirmed: z.boolean().default(false),
    reuseFamilyAddress: z.boolean().default(false),
    addressLine1: z.string().optional().default(''),
    city: z.string().optional().default(''),
    emergencyName: z.string().optional().default(''),
    emergencyMobile: z.string().optional().default(''),
    documentSelections: z.array(z.string()).default([]),
    confirmationAccepted: z.boolean().default(false),
  })
  .superRefine((values, context) => {
    if (values.dob) {
      const enteredDate = new Date(`${values.dob}T00:00:00`)
      const today = new Date()
      today.setHours(0, 0, 0, 0)
      if (Number.isNaN(enteredDate.getTime()) || enteredDate > today) {
        context.addIssue({ code: 'custom', path: ['dob'], message: 'Date of birth cannot be in the future.' })
      }
    }

    if (values.abhaMode === 'number' && !/^\d{14}$/.test(values.abhaNumber || '')) {
      context.addIssue({ code: 'custom', path: ['abhaNumber'], message: 'Enter a 14-digit ABHA number.' })
    }

    if (values.abhaMode === 'exception' && !values.abhaExceptionReason.trim()) {
      context.addIssue({ code: 'custom', path: ['abhaExceptionReason'], message: 'Choose a reason for the exception request.' })
    }

    if (values.abhaMode === 'exception' && values.abhaExceptionReason === 'Other' && !values.abhaExceptionNote.trim()) {
      context.addIssue({ code: 'custom', path: ['abhaExceptionNote'], message: 'Add a brief reason for this exception request.' })
    }

    if (values.familyPatientId && !values.familyRelation) {
      context.addIssue({ code: 'custom', path: ['familyRelation'], message: 'Select the patient’s relationship to the family member.' })
    }

    if (values.familyPatientId && !values.familyAuthorizationConfirmed) {
      context.addIssue({ code: 'custom', path: ['familyAuthorizationConfirmed'], message: 'Confirm patient authorization before linking a family member.' })
    }

    if (values.emergencyMobile && !mobilePattern.test(values.emergencyMobile)) {
      context.addIssue({ code: 'custom', path: ['emergencyMobile'], message: 'Enter a valid 10-digit mobile number.' })
    }

    if (!values.confirmationAccepted) {
      context.addIssue({ code: 'custom', path: ['confirmationAccepted'], message: 'Confirm that the registration details are accurate.' })
    }
  })

export const patientQuickStepFields = [
  'name',
  'dob',
  'genderId',
  'mobile',
  'abhaMode',
  'abhaNumber',
  'abhaExceptionReason',
  'abhaExceptionNote',
]

export const patientFamilyStepFields = [
  'familyPatientId',
  'familyRelation',
  'familyAuthorizationConfirmed',
  'reuseFamilyAddress',
  'addressLine1',
  'city',
]

export const patientEmergencyStepFields = ['emergencyName', 'emergencyMobile', 'documentSelections']

export function isAbhaNumberFormatValid(value) {
  return /^\d{14}$/.test(String(value || ''))
}
