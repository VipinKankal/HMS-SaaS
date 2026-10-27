import { describe, expect, it } from 'vitest'
import { patientEditSchema, patientRegistrationSchema } from '../schemas/patientSchema.js'

const validRegistration = {
  name: 'Asha Mehta',
  dob: '1990-05-14',
  genderId: '11111111-1111-4111-8111-111111111111',
  mobile: '9876543210',
  email: '',
  abhaMode: 'number',
  abhaNumber: '12345678901234',
  abhaExceptionReason: '',
  abhaExceptionNote: '',
  duplicateReviewAcknowledged: false,
  familyPatientId: '',
  familyRelation: '',
  familyAuthorizationConfirmed: false,
  reuseFamilyAddress: false,
  addressLine1: '',
  city: '',
  emergencyName: '',
  emergencyMobile: '',
  documentSelections: [],
  confirmationAccepted: true,
}

describe('patient registration validation', () => {
  it('accepts a valid patient record with a 14-digit ABHA value', () => {
    expect(patientRegistrationSchema.safeParse(validRegistration).success).toBe(true)
  })

  it('rejects an invalid ABHA length', () => {
    const result = patientRegistrationSchema.safeParse({ ...validRegistration, abhaNumber: '1234567890123' })

    expect(result.success).toBe(false)
    expect(result.error.issues.some((issue) => issue.path[0] === 'abhaNumber')).toBe(true)
  })

  it('requires an exception reason and leaves approval to the authorized service', () => {
    const result = patientRegistrationSchema.safeParse({
      ...validRegistration,
      abhaMode: 'exception',
      abhaNumber: '',
      abhaExceptionReason: '',
    })

    expect(result.success).toBe(false)
    expect(result.error.issues.some((issue) => issue.path[0] === 'abhaExceptionReason')).toBe(true)
  })

  it('requires explicit authorization before family linking', () => {
    const result = patientRegistrationSchema.safeParse({
      ...validRegistration,
      familyPatientId: 'DEMO-MRN-1002',
      familyRelation: 'Sibling',
      familyAuthorizationConfirmed: false,
    })

    expect(result.success).toBe(false)
    expect(result.error.issues.some((issue) => issue.path[0] === 'familyAuthorizationConfirmed')).toBe(true)
  })

  it('accepts a valid emergency contact mobile during profile editing', () => {
    const result = patientEditSchema.safeParse({
      name: 'Asha Mehta',
      mobile: '9876543210',
      email: '',
      addressLine1: '',
      city: '',
      emergencyName: 'Nikhil Mehta',
      emergencyMobile: '9123456780',
    })

    expect(result.success).toBe(true)
  })
})
