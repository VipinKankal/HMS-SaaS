import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import PatientsPage from '../roles/receptionist/patients/PatientsPage';
import { patientService } from '../api/patient.api';
import { receptionistService } from '../api/receptionist.api';
import { masterService } from '../api/master.api';

vi.mock('../api/patient.api', () => ({ patientService: { receptionistDirectory: vi.fn() } }));
vi.mock('../api/receptionist.api', () => ({ receptionistService: { dashboard: vi.fn() } }));
vi.mock('../api/master.api', () => ({ masterService: { genders: vi.fn() } }));

let queryClient;
beforeEach(() => {
  queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  patientService.receptionistDirectory.mockImplementation((params) => Promise.resolve({
    content: params.status === 'ACTIVE' ? [] : [{ id: 'internal-id', uhid: 'MRN-100', firstName: 'Asha', lastName: 'Patil', dateOfBirth: '1990-05-10', genderId: 'gender-f', phone: '9876501001', status: 'ACTIVE' }],
    totalElements: params.status === 'ACTIVE' ? 8 : 1,
    totalPages: params.status === 'ACTIVE' ? 8 : 1,
  }));
  receptionistService.dashboard.mockResolvedValue({ todayAppointments: 8, waitingPatients: 3, pendingTasks: 4 });
  masterService.genders.mockResolvedValue({ content: [{ id: 'gender-f', name: 'Female' }] });
});
afterEach(() => { cleanup(); queryClient.clear(); vi.clearAllMocks(); });

describe('PatientsPage', () => {
  it('renders the branch-scoped directory design with patient data', async () => {
    render(<MemoryRouter><QueryClientProvider client={queryClient}><PatientsPage /></QueryClientProvider></MemoryRouter>);
    expect(await screen.findByText('Patient Records')).toBeInTheDocument();
    expect(await screen.findByText('MRN-100')).toBeInTheDocument();
    expect(screen.getByText('Asha Patil')).toBeInTheDocument();
    expect(screen.getByText('Female')).toBeInTheDocument();
    expect(screen.getByText('9876501001')).toBeInTheDocument();
    expect(screen.queryByText('Appointments')).not.toBeInTheDocument();
    expect(screen.getByText('1 record · Branch scoped')).toBeInTheDocument();
  });
});
