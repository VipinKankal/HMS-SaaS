import { useQuery } from '@tanstack/react-query'
import * as doctorService from '../services/doctorService.js'

export const doctorKeys = {
  all: ['doctors'],
}

export function useDoctors() {
  return useQuery({
    queryKey: doctorKeys.all,
    queryFn: ({ signal }) => doctorService.getDoctors({ signal }),
  })
}
