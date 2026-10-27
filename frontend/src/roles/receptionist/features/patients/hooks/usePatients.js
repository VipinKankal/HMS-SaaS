import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as patientService from '../services/patientService.js'
import { linkFamilyMember } from '../services/familyService.js'

export const patientKeys = {
  all: ['patients'],
  detail: (patientId) => ['patients', 'detail', patientId],
}

export function usePatients() {
  return useQuery({
    queryKey: patientKeys.all,
    queryFn: ({ signal }) => patientService.getPatients({ signal }),
  })
}

export function useActiveGenders() {
  return useQuery({
    queryKey: ['gender-masters', 'active'],
    queryFn: ({ signal }) => patientService.getActiveGenders({ signal }),
  })
}

export function usePatient(patientId) {
  return useQuery({
    queryKey: patientKeys.detail(patientId),
    queryFn: ({ signal }) => patientService.getPatient(patientId, { signal }),
    enabled: Boolean(patientId),
  })
}

export function usePatientActions() {
  const queryClient = useQueryClient()
  const refreshPatients = async () => {
    await queryClient.invalidateQueries({ queryKey: patientKeys.all })
    await queryClient.invalidateQueries({ queryKey: ['patients', 'detail'] })
  }

  const create = useMutation({
    mutationFn: patientService.createPatient,
    onSuccess: refreshPatients,
  })
  const update = useMutation({
    mutationFn: ({ patientId, changes }) => patientService.updatePatient(patientId, changes),
    onSuccess: refreshPatients,
  })
  const linkFamily = useMutation({
    mutationFn: ({ patientId, payload }) => linkFamilyMember(patientId, payload),
    onSuccess: refreshPatients,
  })
  const addDocument = useMutation({
    mutationFn: ({ patientId, documentType }) => patientService.addDocumentSelection(patientId, documentType),
    onSuccess: refreshPatients,
  })
  const requestAbhaException = useMutation({
    mutationFn: patientService.requestAbhaException,
  })
  const checkAbhaException = useMutation({
    mutationFn: patientService.getAbhaExceptionStatus,
  })

  return { create, update, linkFamily, addDocument, requestAbhaException, checkAbhaException }
}
