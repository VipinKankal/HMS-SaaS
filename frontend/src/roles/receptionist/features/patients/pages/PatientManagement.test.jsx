import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { PatientManagement } from './PatientManagement';
import { fetchPatientProfile, fetchPatientDirectory } from '../services/patientApi';

vi.mock('../services/patientApi', () => ({
  fetchPatientDirectory: vi.fn(),
  fetchPatientProfile: vi.fn(),
}));

describe('PatientManagement', () => {
  afterEach(() => {
    cleanup();
  });

  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('searches the backend with a trimmed query and restores the directory when cleared', async () => {
    fetchPatientDirectory
      .mockResolvedValueOnce({
        content: [
          {
            id: 'patient-1',
            uhid: 'UHID000002',
            firstName: 'Aniket',
            lastName: 'Kankal',
            status: 'ACTIVE',
          },
        ],
        totalElements: 101,
      })
      .mockResolvedValueOnce({
        content: [
          {
            id: 'patient-2',
            uhid: 'UHID000013',
            firstName: 'Search',
            lastName: 'Result',
            status: 'ACTIVE',
          },
        ],
        totalElements: 1,
      })
      .mockResolvedValueOnce({
        content: [
          {
            id: 'patient-1',
            uhid: 'UHID000002',
            firstName: 'Aniket',
            lastName: 'Kankal',
            status: 'ACTIVE',
          },
        ],
        totalElements: 101,
      });

    render(<PatientManagement />);

    await screen.findByText('Aniket Kankal');
    const search = screen.getByRole('textbox', { name: 'Search patient records' });
    fireEvent.change(search, { target: { value: '  uhid000013  ' } });
    await screen.findByText('Search Result');

    expect(fetchPatientDirectory).toHaveBeenNthCalledWith(2, {
      query: 'uhid000013',
      page: 0,
      size: 10,
      signal: expect.any(AbortSignal),
    });
    expect(screen.queryByText('Aniket Kankal')).toBeNull();

    fireEvent.change(search, { target: { value: '' } });
    await screen.findByText('Aniket Kankal');

    expect(fetchPatientDirectory).toHaveBeenNthCalledWith(3, {
      query: '',
      page: 0,
      size: 10,
      signal: expect.any(AbortSignal),
    });
    expect(fetchPatientDirectory).toHaveBeenCalledTimes(3);
  });

  it('notifies the route owner when a patient profile is opened', async () => {
    fetchPatientDirectory.mockResolvedValue({
      content: [{
        id: 'patient-1',
        uhid: 'UHID000002',
        firstName: 'Aniket',
        lastName: 'Kankal',
        status: 'ACTIVE',
      }],
      totalElements: 1,
    });
    fetchPatientProfile.mockResolvedValue({ id: 'patient-1' });
    const onProfileOpened = vi.fn();

    render(<PatientManagement onProfileOpened={onProfileOpened} />);
    fireEvent.click(await screen.findByRole('button', { name: 'View Aniket Kankal profile' }));

    expect(onProfileOpened).toHaveBeenCalledWith('patient-1');
  });

  it('resets to the first server page after searching', async () => {
    fetchPatientDirectory
      .mockResolvedValueOnce({
        content: [
          {
            id: 'patient-1',
            uhid: 'UHID000002',
            firstName: 'Aniket',
            lastName: 'Kankal',
            status: 'ACTIVE',
          },
        ],
        totalElements: 21,
        totalPages: 2,
      })
      .mockResolvedValueOnce({
        content: [
          {
            id: 'patient-2',
            uhid: 'UHID000013',
            firstName: 'Demo',
            lastName: 'Patient',
            status: 'ACTIVE',
          },
        ],
        totalElements: 21,
        totalPages: 2,
      })
      .mockResolvedValueOnce({
        content: [
          {
            id: 'patient-3',
            uhid: 'UHID000014',
            firstName: 'Search',
            lastName: 'Result',
            status: 'ACTIVE',
          },
        ],
        totalElements: 1,
        totalPages: 1,
      });

    render(<PatientManagement />);
    await screen.findByText('Aniket Kankal');

    expect(screen.getByRole('button', { name: 'Page 1' }).getAttribute('aria-current')).toBe('page');
    fireEvent.click(await screen.findByRole('button', { name: 'Page 2' }));
    await screen.findByText('Demo Patient');
    expect(fetchPatientDirectory).toHaveBeenNthCalledWith(2, {
      query: '',
      page: 1,
      size: 10,
      signal: expect.any(AbortSignal),
    });
    expect(screen.getByRole('button', { name: 'Page 2' }).getAttribute('aria-current')).toBe('page');

    fireEvent.change(screen.getByRole('textbox', { name: 'Search patient records' }), {
      target: { value: 'UHID000014' },
    });
    await screen.findByText('Search Result');

    expect(fetchPatientDirectory).toHaveBeenNthCalledWith(3, {
      query: 'UHID000014',
      page: 0,
      size: 10,
      signal: expect.any(AbortSignal),
    });
    expect(screen.queryByRole('navigation', { name: 'Patient records pagination' })).toBeNull();
  });

  it('clears stale rows when a backend search fails', async () => {
    fetchPatientDirectory
      .mockResolvedValueOnce({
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
      })
      .mockRejectedValueOnce(new Error('Patient search failed.'));

    render(<PatientManagement />);

    await screen.findByText('Aniket Kankal');
    fireEvent.change(screen.getByRole('textbox', { name: 'Search patient records' }), {
      target: { value: 'missing-patient' },
    });

    await screen.findByText('Patient search failed.');
    expect(screen.queryByText('Aniket Kankal')).toBeNull();
  });

  it('opens the profile with the retrieved patient and linked registration details', async () => {
    fetchPatientDirectory.mockResolvedValue({ content: [], totalElements: 0 });
    fetchPatientProfile.mockResolvedValue({
      patient: {
        firstName: 'Demo',
        middleName: 'Test',
        lastName: 'Patient',
        uhid: 'UHID-DEMO-1',
        dateOfBirth: '1990-04-12',
        genderId: 'gender-1',
        bloodGroupId: 'blood-1',
        maritalStatus: 'Single',
      },
      contacts: [{ id: 'contact-1', contactType: 'MOBILE', contactValue: '07700900100' }],
      identifiers: [{ id: 'identifier-1', identifierType: 'Other Government ID', identifierValue: 'DEMO-REG-0001' }],
      genders: [{ id: 'gender-1', name: 'Female' }],
      bloodGroups: [{ id: 'blood-1', name: 'O+' }],
    });

    render(<PatientManagement initialProfilePatientId="patient-1" />);

    expect(await screen.findByRole('dialog', { name: 'Patient profile' })).toBeTruthy();
    expect(await screen.findByText('Demo Test Patient')).toBeTruthy();
    expect(await screen.findByText('UHID-DEMO-1')).toBeTruthy();
    expect(await screen.findByText('07700900100')).toBeTruthy();
    expect(await screen.findByText('DEMO-REG-0001')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Close patient profile' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
  });
});
