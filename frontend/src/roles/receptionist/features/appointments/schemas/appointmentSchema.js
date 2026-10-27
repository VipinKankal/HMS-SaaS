import { z } from 'zod'

export const appointmentSchema = z.object({
  patientId: z.string().min(1, 'Choose a patient.'),
  doctorId: z.string().min(1, 'Choose a doctor.'),
  date: z.string().min(1, 'Choose an appointment date.'),
  time: z.string().min(1, 'Choose an available time.'),
  appointmentType: z.string().min(1, 'Select an appointment type.'),
  reason: z.string().max(240, 'Keep the reason under 240 characters.').optional().default(''),
}).superRefine((values, context) => {
  if (values.date) {
    const today = new Date()
    today.setHours(0, 0, 0, 0)
    const selectedDate = new Date(`${values.date}T00:00:00`)
    if (Number.isNaN(selectedDate.getTime()) || selectedDate < today) {
      context.addIssue({ code: 'custom', path: ['date'], message: 'Choose today or a future date.' })
    }
  }
})
