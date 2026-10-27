import { useQuery } from '@tanstack/react-query'
import * as dashboardService from '../services/dashboardService.js'

export const dashboardKeys = { all: ['receptionist-dashboard'], profile: ['receptionist-profile'] }

export function useDashboard() {
  return useQuery({
    queryKey: dashboardKeys.all,
    queryFn: ({ signal }) => dashboardService.getDashboard({ signal }),
  })
}

export function useProfile() {
  return useQuery({
    queryKey: dashboardKeys.profile,
    queryFn: ({ signal }) => dashboardService.getProfile({ signal }),
  })
}
