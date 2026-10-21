import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import RegistrationPage from '../roles/receptionist/patients/RegistrationPage';
import { patientService } from '../api/patient.api';
import { masterService } from '../api/master.api';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: { retry: false },
    mutations: { retry: false },
  },
});

vi.mock('../api/patient.api', () => ({
  patientService: {
    list: vi.fn(),
    registerReceptionPatient: vi.fn(),
    uploadRegistrationDocument: vi.fn(),
  },
}));
vi.mock('../api/master.api', () => ({
  masterService: {
    genders: vi.fn(),
  },
}));

const mockGenders = [
  { id: 'gender-1', name: 'Male', code: 'MALE' },
  { id: 'gender-2', name: 'Female', code: 'FEMALE' },
];

const input = (name) => document.querySelector(`[name="${name}"]`);

beforeEach(() => {
  vi.clearAllMocks();
  queryClient.clear();
  masterService.genders.mockResolvedValue({ content: mockGenders });
  patientService.list.mockResolvedValue({ content: [] });
  patientService.registerReceptionPatient.mockResolvedValue({
    patientId: 'patient-123',
    patientName: 'John Doe',
    uhid: 'UHID000001',
    registeredAt: '2026-01-15T10:30:00Z',
    branchId: 'branch-1',
    familyLinkStatus: 'NOT_REQUESTED',
    duplicateCandidates: [],
    duplicateCheckPerformed: true,
  });
  patientService.uploadRegistrationDocument.mockResolvedValue({});
});

afterEach(() => {
  vi.restoreAllMocks();
});

const renderWithProviders = (component) =>
  render(
    <QueryClientProvider client={queryClient}>{component}</QueryClientProvider>
  );

describe('RegistrationPage', () => {
  it('renders all four form sections', () => {
    renderWithProviders(<RegistrationPage />);
    expect(screen.getByText('Basic patient details')).toBeInTheDocument();
    expect(screen.getByText('Contact & address')).toBeInTheDocument();
    expect(screen.getByText('Identity & health ID')).toBeInTheDocument();
    expect(screen.getByText('Emergency & guardian')).toBeInTheDocument();
  });

  it('shows basic details section expanded by default', () => {
    renderWithProviders(<RegistrationPage />);
    expect(input('firstName')).toBeInTheDocument();
  });

  it('shows other sections collapsed by default', () => {
    renderWithProviders(<RegistrationPage />);
    expect(document.querySelector('[name="alternateMobile"]')).not.toBeInTheDocument();
    expect(document.querySelector('[name="abhaNumber"]')).not.toBeInTheDocument();
    expect(document.querySelector('[name="emergencyContactName"]')).not.toBeInTheDocument();
  });

  it('expands contact section when toggled', () => {
    renderWithProviders(<RegistrationPage />);
    fireEvent.click(screen.getByText('Contact & address'));
    expect(document.querySelector('[name="alternateMobile"]')).toBeInTheDocument();
  });

  it('validates first name is required', async () => {
    renderWithProviders(<RegistrationPage />);
    fireEvent.click(screen.getByText('Register Patient'));
    await waitFor(() => {
      expect(screen.getByText(/first name is required/i)).toBeInTheDocument();
    });
  });

  it('validates gender is required', async () => {
    renderWithProviders(<RegistrationPage />);
    fireEvent.change(input('firstName'), { target: { value: 'John' } });
    fireEvent.click(screen.getByText('Register Patient'));
    await waitFor(() => {
      expect(screen.getByText(/gender is required/i)).toBeInTheDocument();
    });
  });

  it('requires date of birth or estimated age', async () => {
    renderWithProviders(<RegistrationPage />);
    fireEvent.change(input('firstName'), { target: { value: 'John' } });
    fireEvent.change(input('genderId'), { target: { value: 'gender-1' } });
    fireEvent.click(screen.getByText('Register Patient'));
    await waitFor(() => {
      expect(screen.getAllByText(/provide date of birth or estimated age/i).length).toBeGreaterThan(0);
    });
  });
});
