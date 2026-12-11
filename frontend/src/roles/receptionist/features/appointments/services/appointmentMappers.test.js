import { it, expect, describe } from 'vitest';

import {
  toUiAppointment,
  todayInputValue,
  buildDoctorOptions,
  formatBookingDateTime,
  buildAppointmentPayload,
} from './appointmentMappers';

describe('appointment mappers', () => {
  it('uses the staff identity name and qualification, not specialization, as the doctor label', () => {
    expect(
      buildDoctorOptions([{
        doctorId: 'doctor-1',
        firstName: 'Aniket',
        middleName: 'Rajesh',
        lastName: 'Kankal',
        qualification: 'MBBS, MD (General Medicine)',
        specialization: 'Internal Medicine',
        consultationDurationMinutes: 45,
      }])[0]
    ).toMatchObject({
      id: 'doctor-1',
      label: 'Aniket Rajesh Kankal · MBBS, MD (General Medicine)',
      durationMinutes: '45',
    });
  });

  it('maps appointment names and avatar details without missing helpers', () => {
    expect(
      toUiAppointment({
        id: 'appointment-1',
        uhid: 'UHID-1',
        firstName: 'Aniket',
        lastName: 'Kankal',
        status: 'ACTIVE',
      })
    ).toMatchObject({
      id: 'UHID-1',
      backendId: 'appointment-1',
      name: 'Aniket Kankal',
      initials: 'AK',
      status: 'Active',
    });
  });

  it('keeps reason, consultation mode, and notes separate in the booking payload', () => {
    expect(
      buildAppointmentPayload({
        patient: { backendId: 'patient-1' },
        doctorId: 'doctor-1',
        departmentId: 'department-1',
        appointmentTypeId: 'type-1',
        appointmentDate: '2026-12-11',
        appointmentTime: '09:30',
        consultationMode: 'Hospital Visit',
        reason: 'Follow-up',
        notes: 'Bring previous reports',
        paymentChoice: 'PAY_LATER',
        paymentMethodId: null,
        amountReceived: null,
      })
    ).toEqual({
      patientId: 'patient-1',
      doctorId: 'doctor-1',
      departmentId: 'department-1',
      appointmentTypeId: 'type-1',
      appointmentDate: '2026-12-11',
      appointmentTime: '09:30',
      consultationMode: 'Hospital Visit',
      reason: 'Follow-up',
      notes: 'Bring previous reports',
      paymentChoice: 'PAY_LATER',
      paymentMethodId: null,
      amountReceived: null,
    });
  });

  it('omits blank optional appointment reason and notes', () => {
    expect(
      buildAppointmentPayload({
        patient: { backendId: 'patient-1' },
        doctorId: 'doctor-1',
        departmentId: 'department-1',
        appointmentTypeId: 'type-1',
        appointmentDate: '2026-12-11',
        appointmentTime: '09:30',
        consultationMode: 'Online Consultation',
        reason: ' ',
        notes: '',
      })
    ).toMatchObject({ reason: null, notes: null });
  });

  it('formats the server-provided booking timestamp for an appointment record', () => {
    expect(formatBookingDateTime('invalid')).toBe('—');
    expect(formatBookingDateTime(null)).toBe('—');
    expect(formatBookingDateTime('2026-12-10T12:00:00Z')).not.toBe('—');
  });

  it('formats the current date using local calendar fields', () => {
    const date = new Date(2026, 11, 10, 0, 15);
    expect(todayInputValue(date)).toBe('2026-12-10');
  });
});
