import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import RegistrationPage from '../roles/receptionist/patients/RegistrationPage';
import RegistrationConfirmationPage from '../roles/receptionist/patients/RegistrationConfirmationPage';
import { patientService } from '../api/patient.api';
import { masterService } from '../api/master.api';

const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
vi.mock('../api/patient.api', () => ({ patientService: { list: vi.fn(), registerReceptionPatient: vi.fn(), uploadRegistrationDocument: vi.fn() } }));
vi.mock('../api/master.api', () => ({ masterService: { genders: vi.fn() } }));

const mockGenders = [{ id: 'gender-1', name: 'Male', code: 'MALE' }, { id: 'gender-2', name: 'Female', code: 'FEMALE' }];
const input = (name) => document.querySelector(`[name="${name}"]`);

beforeEach(() => {
  vi.clearAllMocks();
  queryClient.clear();
  masterService.genders.mockResolvedValue({ content: mockGenders });
  patientService.list.mockResolvedValue({ content: [] });
  patientService.registerReceptionPatient.mockResolvedValue({ patientId: 'patient-123', patientName: 'John Doe', uhid: 'UHID000001', registeredAt: '2026-01-15T10:30:00Z', branchId: 'branch-1', familyLinkStatus: 'NOT_REQUESTED', duplicateCandidates: [], duplicateCheckPerformed: true });
  patientService.uploadRegistrationDocument.mockResolvedValue({});
});
afterEach(() => vi.restoreAllMocks());

const renderPage = () => render(<MemoryRouter initialEntries={['/receptionist/registration/new-patient']}><QueryClientProvider client={queryClient}><Routes><Route path="/receptionist/registration/new-patient" element={<RegistrationPage/>}/><Route path="/receptionist/registration/registration-success" element={<RegistrationConfirmationPage/>}/></Routes></QueryClientProvider></MemoryRouter>);

describe('RegistrationPage', () => {
  it('presents a three-step flow and starts with patient details', () => {
    renderPage();
    expect(screen.getByRole('list', { name: 'Registration steps' }).children).toHaveLength(3);
    expect(screen.getByText('Basic patient details')).toBeInTheDocument();
    expect(input('alternateMobile')).not.toBeInTheDocument();
    expect(screen.queryByText('Existing Patient Lookup')).not.toBeInTheDocument();
    expect(screen.queryByText('Identity & Documents')).not.toBeInTheDocument();
  });

  it('validates patient details before proceeding', async () => {
    renderPage();
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));
    await waitFor(() => expect(screen.getByText(/first name is required/i)).toBeInTheDocument());
    expect(input('alternateMobile')).not.toBeInTheDocument();
  });

  it('shows a final preview and creates the record only after confirmation', async () => {
    renderPage();
    await screen.findByRole('option', { name: 'Male' });
    fireEvent.change(input('firstName'), { target: { value: 'John' } });
    fireEvent.change(input('lastName'), { target: { value: 'Doe' } });
    fireEvent.change(input('dateOfBirth'), { target: { value: '1990-02-03' } });
    fireEvent.change(input('genderId'), { target: { value: 'gender-1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Continue' }));

    await screen.findByLabelText('Email address');
    fireEvent.change(input('city'), { target: { value: 'Aurangabad' } });
    fireEvent.click(screen.getByRole('button', { name: 'Preview registration' }));

    expect(await screen.findByText('Preview patient registration')).toBeInTheDocument();
    expect(screen.getByText('John')).toBeInTheDocument();
    expect(screen.getByText('Aurangabad')).toBeInTheDocument();
    expect(patientService.registerReceptionPatient).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Register Patient' }));
    await waitFor(() => expect(patientService.registerReceptionPatient).toHaveBeenCalledTimes(1));
    expect(await screen.findByText('Registration saved')).toBeInTheDocument();
    expect(screen.getByText('UHID: UHID000001')).toBeInTheDocument();
  });
});
