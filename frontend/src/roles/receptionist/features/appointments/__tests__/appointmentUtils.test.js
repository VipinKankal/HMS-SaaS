import { describe, expect, it } from 'vitest'
import { canRequestNoShow, filterAppointments } from '../utils/appointmentUtils.js'

const appointments = [
  {
    id: 'DEMO-APT-1',
    patientName: 'Asha Mehta',
    mrn: 'DEMO-MRN-1001',
    doctorName: 'Dr. Sen',
    department: 'General Medicine',
    status: 'Booked',
    doctorId: 'doctor-sen',
    date: '2026-10-27',
    time: '09:30',
  },
  {
    id: 'DEMO-APT-2',
    patientName: 'Nikhil Mehta',
    mrn: 'DEMO-MRN-1002',
    doctorName: 'Dr. Rao',
    department: 'Pediatrics',
    status: 'Cancelled',
    doctorId: 'doctor-rao',
    date: '2026-10-27',
    time: '10:00',
  },
]

describe('appointment helpers', () => {
  it('filters by doctor, status, and patient search', () => {
    const result = filterAppointments(appointments, {
      search: 'asha',
      doctorId: 'doctor-sen',
      status: 'Booked',
      date: 'all',
    })

    expect(result.map((item) => item.id)).toEqual(['DEMO-APT-1'])
  })

  it('enforces the no-show grace period', () => {
    const appointment = appointments[0]

    expect(canRequestNoShow(appointment, new Date('2026-10-27T09:44:00'))).toBe(false)
    expect(canRequestNoShow(appointment, new Date('2026-10-27T09:45:00'))).toBe(true)
  })

  it('never offers a no-show transition for a cancelled appointment', () => {
    expect(canRequestNoShow(appointments[1], new Date('2026-10-27T14:00:00'))).toBe(false)
  })
})
