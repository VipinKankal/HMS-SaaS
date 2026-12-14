import { MemoryRouter } from 'react-router-dom';
import { it, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup } from '@testing-library/react';

import {
  HOSPITAL_SESSION_RECOVERY_PATHS,
  HospitalSessionRecoveryNavigationLink,
} from './HospitalSessionRecoveryNavigationLink';

afterEach(cleanup);

describe('Browser Recovery navigation', () => {
  it.each([
    ['HOSPITAL_OWNER', '/hospital-owner/session-recovery'],
    ['HOSPITAL_ADMIN', '/hospital-admin/session-recovery'],
    ['RECEPTIONIST', '/receptionist/session-recovery'],
    ['DOCTOR', '/doctor/session-recovery'],
    ['LABORATORY_STAFF', '/laboratory/session-recovery'],
    ['RADIOLOGY_STAFF', '/radiology/session-recovery'],
  ])('links %s to its existing enrollment route', (role, path) => {
    render(
      <MemoryRouter>
        <HospitalSessionRecoveryNavigationLink role={role} />
      </MemoryRouter>,
    );

    expect(screen.getByRole('link', { name: 'Browser Recovery' }).getAttribute('href')).toBe(path);
    expect(HOSPITAL_SESSION_RECOVERY_PATHS[role]).toBe(path);
  });

  it('does not expose a recovery route for SUPER_ADMIN', () => {
    expect(HOSPITAL_SESSION_RECOVERY_PATHS).not.toHaveProperty('SUPER_ADMIN');
  });
});
