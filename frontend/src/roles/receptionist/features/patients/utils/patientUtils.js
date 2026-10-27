import { normalizeSearchValue } from '../../../utils/formatters.js'

export function normalizeMobile(value = '') {
  const digits = String(value).replace(/\D/g, '')
  return digits.length > 10 ? digits.slice(-10) : digits
}

export function findPatientMatches(patients, candidate) {
  const normalizedName = normalizeSearchValue(candidate.name)
  const mobile = normalizeMobile(candidate.mobile)
  const exact = []
  const possible = []
  const sharedMobile = []

  for (const patient of patients) {
    const sameName = normalizeSearchValue(patient.name) === normalizedName
    const sameDob = Boolean(candidate.dob) && patient.dob === candidate.dob
    const sameMobile = Boolean(mobile) && normalizeMobile(patient.mobile) === mobile

    if (sameName && sameDob && sameMobile) {
      exact.push(patient)
    } else if (sameName && (sameDob || sameMobile)) {
      possible.push(patient)
    } else if (sameMobile) {
      sharedMobile.push(patient)
    }
  }

  return { exact, possible, sharedMobile }
}

export function filterPatients(patients, filters = {}) {
  const search = normalizeSearchValue(filters.search)
  const abhaFilter = filters.abhaStatus || 'all'
  const documentFilter = filters.documentsStatus || 'all'
  const statusFilter = filters.status || 'all'

  const filtered = patients.filter((patient) => {
    const searchable = normalizeSearchValue(`${patient.mrn} ${patient.name} ${patient.mobile}`)
    if (search && !searchable.includes(search)) return false
    if (statusFilter !== 'all' && patient.status !== statusFilter) return false

    if (abhaFilter === 'follow-up' && !['Not provided', 'Exception pending'].includes(patient.abhaStatus) && !patient.abhaStatus.toLowerCase().includes('unverified')) {
      return false
    }
    if (abhaFilter === 'provided' && !patient.abhaStatus.toLowerCase().includes('provided')) return false
    if (abhaFilter === 'exception' && !patient.abhaStatus.toLowerCase().includes('exception')) return false

    if (documentFilter !== 'all' && patient.documentsStatus !== documentFilter) return false
    return true
  })

  const sort = filters.sort || 'recent'
  return [...filtered].sort((first, second) => {
    if (sort === 'name') return first.name.localeCompare(second.name)
    if (sort === 'mrn') return first.mrn.localeCompare(second.mrn)
    return second.createdAt.localeCompare(first.createdAt)
  })
}

export function getPatientStats(patients) {
  return {
    total: patients.length,
    active: patients.filter((patient) => patient.status === 'Active').length,
    abhaFollowUp: patients.filter((patient) => ['Not provided', 'Exception pending'].includes(patient.abhaStatus) || patient.abhaStatus.toLowerCase().includes('unverified')).length,
    documentsPending: patients.filter((patient) => patient.documentsStatus === 'Pending review').length,
  }
}
