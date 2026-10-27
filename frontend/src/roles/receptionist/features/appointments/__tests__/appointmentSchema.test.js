import { describe, expect, it } from 'vitest'
import { appointmentSchema } from '../schemas/appointmentSchema.js'

const appointment = {
  patientId: 'patient-1',
  doctorId: 'doctor-1',
  date: '2099-01-01',
  time: '10:00',
  reason: '',
}

describe('appointment validation', () => {
  it('accepts an active backend-defined appointment type', () => {
    expect(appointmentSchema.safeParse({ ...appointment, appointmentType: 'Specialist consultation' }).success).toBe(true)
  })

  it('requires an appointment type before a slot can be booked', () => {
    expect(appointmentSchema.safeParse({ ...appointment, appointmentType: '' }).success).toBe(false)
  })
})
