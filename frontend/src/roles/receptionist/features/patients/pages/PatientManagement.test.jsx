import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { PatientManagement } from './PatientManagement';
import {
  fetchGenderMasters,
  fetchPatientProfile,
  fetchPatientDirectory,
} from '../registry/lib/patients/service';

vi.mock('../registry/lib/patients/service', () => ({
  fetchGenderMasters: vi.fn(),
  fetchPatientDirectory: vi.fn(),
  fetchPatientProfile: vi.fn(),
}));

describe('PatientManagement', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchGenderMasters.mockResolvedValue([{ id: 'female', name: 'Female' }]);
  });

  afterEach(cleanup);

  it('searches the backend, trims the query, and restores the patient directory', async () => {
    fetchPatientDirectory.mockImplementation(({ query = '' } = {}) =>
      Promise.resolve({
        content: query
          ? [
              {
                id: 'patient-2',
                uhid: 'UHID000013',
                firstName: 'Search',
                lastName: 'Result',
                status: 'ACTIVE',
              },
            ]
          : [
              {
                id: 'patient-1',
                uhid: 'UHID000002',
                firstName: 'Aniket',
                lastName: 'Kankal',
                genderId: 'female',
                status: 'ACTIVE',
              },
            ],
        totalElements: 1,
        totalPages: 1,
      })
    );

    render(<PatientManagement />);
    expect(await screen.findByText('Aniket Kankal')).toBeInTheDocument();
    expect(screen.getByText('Female')).toBeInTheDocument();

    const search = screen.getByRole('textbox', { name: 'Search patient records' });
    fireEvent.change(search, { target: { value: '  uhid000013  ' } });
    expect(await screen.findByText('Search Result')).toBeInTheDocument();
    await waitFor(() =>
      expect(fetchPatientDirectory).toHaveBeenLastCalledWith({
        query: 'uhid000013',
        page: 0,
        size: 8,
        signal: expect.any(AbortSignal),
      })
    );

    fireEvent.click(screen.getByRole('button', { name: 'Clear search' }));
    expect(await screen.findByText('Aniket Kankal')).toBeInTheDocument();
  });

  it('routes standard and emergency registration actions to their handlers', async () => {
    fetchPatientDirectory.mockResolvedValue({ content: [], totalElements: 0 });
    const onNewPatient = vi.fn();
    const onEmergencyRegistration = vi.fn();
    render(
      <PatientManagement
        onNewPatient={onNewPatient}
        onEmergencyRegistration={onEmergencyRegistration}
      />
    );

    fireEvent.click(screen.getByRole('button', { name: 'New patient' }));
    fireEvent.click(screen.getByRole('button', { name: 'Emergency registration' }));

    expect(onNewPatient).toHaveBeenCalledOnce();
    expect(onEmergencyRegistration).toHaveBeenCalledOnce();
  });

  it('opens a backend patient profile and notifies the route owner', async () => {
    fetchPatientDirectory.mockResolvedValue({
      content: [
        {
          id: 'patient-1',
          uhid: 'UHID000002',
          firstName: 'Aniket',
          lastName: 'Kankal',
          status: 'ACTIVE',
        },
      ],
      totalElements: 1,
    });
    fetchPatientProfile.mockResolvedValue({
      patient: {
        id: 'patient-1',
        uhid: 'UHID000002',
        firstName: 'Aniket',
        lastName: 'Kankal',
        status: 'ACTIVE',
        genderId: 'female',
      },
      genders: [{ id: 'female', name: 'Female' }],
      bloodGroups: [],
      contacts: [],
      identifiers: [],
    });
    const onProfileOpened = vi.fn();

    render(<PatientManagement onProfileOpened={onProfileOpened} />);
    fireEvent.click(await screen.findByRole('button', { name: 'View record for Aniket Kankal' }));

    expect(onProfileOpened).toHaveBeenCalledWith('patient-1');
    expect(await screen.findByRole('dialog')).toBeInTheDocument();
  });

  it('resets to the first backend page after searching', async () => {
    fetchPatientDirectory.mockImplementation(({ page = 0, query = '' } = {}) =>
      Promise.resolve({
        content: [
          {
            id: `patient-${page}`,
            uhid: `UHID00000${page}`,
            firstName: query ? 'Search' : 'Page',
            lastName: `${page}`,
            status: 'ACTIVE',
          },
        ],
        totalElements: query ? 1 : 16,
        totalPages: query ? 1 : 2,
      })
    );

    render(<PatientManagement />);
    expect(await screen.findByText('Page 0')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Page 2' }));
    expect(await screen.findByText('Page 1')).toBeInTheDocument();
    fireEvent.change(screen.getByRole('textbox', { name: 'Search patient records' }), {
      target: { value: 'UHID000013' },
    });
    expect(await screen.findByText('Search 0')).toBeInTheDocument();
    await waitFor(() =>
      expect(fetchPatientDirectory).toHaveBeenLastCalledWith({
        query: 'UHID000013',
        page: 0,
        size: 8,
        signal: expect.any(AbortSignal),
      })
    );
  });
});
