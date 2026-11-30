import { it, expect, describe } from 'vitest';

import { toUiAppointment, buildDoctorOptions } from './appointmentMappers';

describe('appointment mappers', () => {
  it('maps doctor duration from the current doctor record', () => {
    expect(
      buildDoctorOptions([{ id: 'doctor-1', consultationDurationMinutes: 45 }])[0]
    ).toMatchObject({
      id: 'doctor-1',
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
});
