import { useQuery } from '@tanstack/react-query'
import * as ipdService from '../services/ipdService.js'

export const admissionKeys = { all: ['ipd-admissions'], beds: ['ipd-beds'] }

export function useAdmissions() {
  return useQuery({
    queryKey: admissionKeys.all,
    queryFn: ({ signal }) => ipdService.getAdmissions({ signal }),
  })
}

export function useBeds() {
  return useQuery({
    queryKey: admissionKeys.beds,
    queryFn: ({ signal }) => ipdService.getBeds({ signal }),
  })
}
