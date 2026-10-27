import { describe, expect, it } from 'vitest'
import { filterPatients, findPatientMatches, getPatientStats } from '../utils/patientUtils.js'

const patient = {
  id: 'DEMO-MRN-1001',
  mrn: 'DEMO-MRN-1001',
  name: 'Asha Mehta',
  dob: '1990-05-14',
  mobile: '9876543210',
  abhaStatus: 'Provided · unverified',
  documentsStatus: 'Pending review',
  status: 'Active',
  createdAt: '2026-10-20',
}

const secondPatient = {
  ...patient,
  id: 'DEMO-MRN-1002',
  mrn: 'DEMO-MRN-1002',
  name: 'Nikhil Mehta',
  dob: '1988-02-08',
  abhaStatus: 'Exception pending',
  documentsStatus: 'Not submitted',
  createdAt: '2026-10-22',
}

describe('patient matching and filtering', () => {
  it('detects a strong duplicate using name, date of birth, and mobile together', () => {
    const matches = findPatientMatches([patient], patient)

    expect(matches.exact).toHaveLength(1)
    expect(matches.possible).toHaveLength(0)
  })

  it('treats a shared mobile as a review hint, not an automatic duplicate', () => {
    const matches = findPatientMatches([patient], {
      name: 'Nikhil Mehta',
      dob: '1988-02-08',
      mobile: '9876543210',
    })

    expect(matches.exact).toHaveLength(0)
    expect(matches.possible).toHaveLength(0)
    expect(matches.sharedMobile).toHaveLength(1)
  })

  it('filters unverified ABHA records and sorts newest first', () => {
    const results = filterPatients([patient, secondPatient], {
      search: 'demo-mrn',
      abhaStatus: 'follow-up',
      documentsStatus: 'all',
      status: 'all',
      sort: 'recent',
    })

    expect(results.map((item) => item.id)).toEqual(['DEMO-MRN-1002', 'DEMO-MRN-1001'])
    expect(getPatientStats([patient, secondPatient])).toEqual({
      total: 2,
      active: 2,
      abhaFollowUp: 2,
      documentsPending: 1,
    })
  })
})
