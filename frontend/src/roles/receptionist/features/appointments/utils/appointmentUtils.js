const terminalStatuses = new Set(['Cancelled', 'Completed', 'No show'])

export function filterAppointments(appointments, filters = {}) {
  const query = (filters.search || '').trim().toLowerCase()

  return appointments
    .filter((appointment) => {
      const matchesQuery = !query || [appointment.patientName, appointment.mrn, appointment.doctorName, appointment.department]
        .some((value) => String(value || '').toLowerCase().includes(query))
      const matchesStatus = !filters.status || filters.status === 'all' || appointment.status === filters.status
      const matchesDoctor = !filters.doctorId || filters.doctorId === 'all' || appointment.doctorId === filters.doctorId
      const matchesDate = !filters.date || filters.date === 'all' || appointment.date === filters.date
      return matchesQuery && matchesStatus && matchesDoctor && matchesDate
    })
    .sort((first, second) => `${first.date}T${first.time}`.localeCompare(`${second.date}T${second.time}`))
}

export function canRequestNoShow(appointment, now = new Date(), graceMinutes = 15) {
  if (!appointment || terminalStatuses.has(appointment.status)) return false
  const appointmentStart = new Date(`${appointment.date}T${appointment.time}:00`)
  if (Number.isNaN(appointmentStart.getTime())) return false
  return now.getTime() >= appointmentStart.getTime() + graceMinutes * 60_000
}

export function isAppointmentActive(appointment) {
  return Boolean(appointment && !terminalStatuses.has(appointment.status))
}
