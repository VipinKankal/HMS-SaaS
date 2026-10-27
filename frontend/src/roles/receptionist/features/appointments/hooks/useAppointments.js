import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as appointmentService from '../services/appointmentService.js'

export const appointmentKeys = {
  all: ['appointments'],
  detail: (appointmentId) => ['appointments', 'detail', appointmentId],
}

export function useAppointments() {
  return useQuery({
    queryKey: appointmentKeys.all,
    queryFn: ({ signal }) => appointmentService.getAppointments({ signal }),
  })
}

export function useAppointment(appointmentId) {
  return useQuery({
    queryKey: appointmentKeys.detail(appointmentId),
    queryFn: ({ signal }) => appointmentService.getAppointment(appointmentId, { signal }),
    enabled: Boolean(appointmentId),
  })
}

export function useAppointmentActions() {
  const queryClient = useQueryClient()
  const refreshAppointments = () => queryClient.invalidateQueries({ queryKey: appointmentKeys.all })

  const create = useMutation({
    mutationFn: appointmentService.createAppointment,
    onSuccess: refreshAppointments,
  })
  const cancel = useMutation({
    mutationFn: ({ appointmentId, reason }) => appointmentService.cancelAppointment(appointmentId, reason),
    onSuccess: refreshAppointments,
  })
  const reschedule = useMutation({
    mutationFn: ({ appointmentId, schedule }) => appointmentService.rescheduleAppointment(appointmentId, schedule),
    onSuccess: refreshAppointments,
  })
  const checkIn = useMutation({
    mutationFn: ({ appointmentId, payload }) => appointmentService.requestCheckIn(appointmentId, payload),
    onSuccess: refreshAppointments,
  })
  const noShow = useMutation({
    mutationFn: ({ appointmentId }) => appointmentService.requestNoShow(appointmentId),
    onSuccess: refreshAppointments,
  })
  const availableSlots = useMutation({
    mutationFn: appointmentService.getAvailableSlots,
  })
  const consultationFee = useMutation({
    mutationFn: appointmentService.getConsultationFee,
  })
  const appointmentTypes = useQuery({
    queryKey: ['appointment-types'],
    queryFn: ({ signal }) => appointmentService.getAppointmentTypes({ signal }),
  })

  return { create, cancel, reschedule, checkIn, noShow, availableSlots, consultationFee, appointmentTypes }
}
